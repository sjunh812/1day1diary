package org.sjhstudio.diary.core.backup

import androidx.room3.useWriterConnection
import androidx.room3.withWriteTransaction
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LOCAL_PHOTOS
import org.sjhstudio.diary.core.database.LOST_FILES
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.database.PENDING_FILES
import org.sjhstudio.diary.core.database.SyncBaseEntity
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.platform.isIntact

/** 같은 사진의 파일이 여럿이면 내용이 맞는 이름을 우선하고, 모두 손상돼도 목록에는 한 장만 남김 */
internal suspend fun List<LocalPhotoRow>.onePerPhoto(fileSystem: FileSystem, mediaDir: Path): List<LocalPhotoRow> =
    groupBy { it.sha256 }.values.map { copies ->
        if (copies.size == 1) {
            copies.first()
        } else {
            copies.firstOrNull { row ->
                currentCoroutineContext().ensureActive()
                row.fileName?.let { fileSystem.isIntact(mediaDir / it, row.sha256) } == true
            } ?: copies.firstOrNull { it.fileName != null } ?: copies.first()
        }
    }

/**
 * 뜬 스냅샷
 * 숫자와 확인값은 목록 파일에 들어감
 */
data class Snapshot(
    val path: Path,
    val hashes: FileHashes,
    val entries: Int,
    val entriesInTrash: Int,
    val mediaRows: Int,
    val mediaMissing: Int,
    val mediaPending: Int,
    /** 1.7.4에 없던 기분이 든 일기 수(휴지통 포함). 형식 번호를 정함 */
    val newMoods: Int = 0,
    /** 스냅샷 속 일기가 가리키는 사진. 올릴 사진과 목록 파일은 이 값만 봄 */
    val photos: List<LocalPhotoRow>,
    /** 스냅샷 속 아직 받지 못한 사진 */
    val pendingFiles: List<LocalPhotoRow>,
    /** 스냅샷 속 파일을 잃은 사진 */
    val lostFiles: List<LocalPhotoRow>
)

/**
 * 일기 DB를 한 시점 그대로 한 파일로 뜸(contracts/backup-format.md "스냅샷")
 * 쓰는 중이어도 `VACUUM INTO`는 한 시점만 담고, 다음 백업이 그 뒤의 일기를 담음
 */
class SnapshotWriter(private val db: DiaryDatabase, private val fileSystem: FileSystem) {
    /**
     * 기기 것인 표까지 그대로 둔 사본
     * 되돌리기용
     */
    suspend fun copyInto(target: Path) {
        target.parent?.let(fileSystem::createDirectories)
        fileSystem.delete(target, mustExist = false)
        db.useWriterConnection { transactor ->
            transactor.usePrepared("VACUUM INTO ?") { statement ->
                statement.bindText(1, target.toString())
                statement.step()
            }
        }
    }

    suspend fun write(target: Path): Snapshot {
        copyInto(target)
        val connection = BundledSQLiteDriver().open(target.toString())
        val counted = try {
            // 기기 것인 표는 비움
            // 기준값과 임시 저장본은 다른 기기로 가면 안 됨
            DEVICE_TABLES.forEach { connection.execSQL("DELETE FROM $it") }
            connection.execSQL("VACUUM")
            fun count(sql: String): Int = connection.prepare(sql).use { statement ->
                statement.step()
                statement.getInt(0)
            }
            fun photos(sql: String): List<LocalPhotoRow> = connection.prepare(sql).use { statement ->
                buildList {
                    while (statement.step()) {
                        val fileName = if (statement.isNull(1)) null else statement.getText(1)
                        val byteSize = if (statement.isNull(2)) null else statement.getLong(2)
                        add(LocalPhotoRow(statement.getText(0), fileName, byteSize))
                    }
                }
            }
            Snapshot(
                path = target,
                hashes = FileHashes("", "", 0),
                entries = count("SELECT COUNT(*) FROM entry WHERE deleted_at IS NULL"),
                entriesInTrash = count("SELECT COUNT(*) FROM entry WHERE deleted_at IS NOT NULL"),
                mediaRows = count("SELECT COUNT(*) FROM media"),
                mediaMissing = count("SELECT COUNT(*) FROM media WHERE status = '${MediaStatus.MISSING.id}'"),
                mediaPending = count("SELECT COUNT(*) FROM media WHERE status = '${MediaStatus.PENDING.id}'"),
                newMoods = count("SELECT COUNT(*) FROM entry WHERE mood IS NOT NULL AND mood NOT IN ($LEGACY_MOODS)"),
                photos = photos(LOCAL_PHOTOS),
                pendingFiles = photos(PENDING_FILES),
                lostFiles = photos(LOST_FILES)
            )
        } finally {
            connection.close()
        }
        return counted.copy(hashes = fileSystem.hashes(target))
    }

    companion object {
        /** 사본에서 세어 담긴 내용과 형식 번호가 늘 맞음 */
        private val LEGACY_MOODS = Mood.entries.filter { it.legacyCode != null }.joinToString { "'${it.id}'" }

        val DEVICE_TABLES = listOf("backup_media", "sync_base", "merge_mark", "draft", "draft_media")
    }
}

/**
 * [snapshot]에 담은 일기마다 "이 값까지 밖에 내보냈다"고 적음
 * 다음 합치기가 양쪽에서 고쳤는지, 한쪽만 고쳤는지를 이 값으로 구분
 * 스냅샷을 뜬 뒤에 영구 삭제했거나, 복원이 더 앞선 글로 바꾸거나 새 글을 들인 일기는 뺌
 * 기준값이 지금 글과 어긋나면 다음 합치기가 백업의 글을 이미 본 것으로 여겨 버림
 */
internal suspend fun DiaryDatabase.rememberBases(snapshot: Path) {
    val connection = BundledSQLiteDriver().open(snapshot.toString())
    val bases =
        try {
            connection.prepare("SELECT id, updated_at FROM entry").use { statement ->
                buildList {
                    while (statement.step()) add(SyncBaseEntity(statement.getText(0), statement.getLong(1)))
                }
            }
        } finally {
            connection.close()
        }
    withWriteTransaction {
        val dao = backupDao()
        val here = dao.entryTimes().associate { it.id to it.updatedAt }
        val known = dao.bases().associate { it.entryId to it.baseUpdatedAt }
        dao.setBase(
            bases.filter {
                val now = here[it.entryId] ?: return@filter false
                // 시계가 뒤로 간 기기는 앞선 기준값이 지금 글보다 늦을 수 있음
                val before = known[it.entryId]?.takeIf { base -> base <= now } ?: Long.MIN_VALUE
                it.baseUpdatedAt in before..now
            }
        )
    }
}
