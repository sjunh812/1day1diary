package org.sjhstudio.diary.core.migration

import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.model.MediaStatus

/**
 * 같은 일기에 빠진 사진만 기존 순서 뒤에 추가. 일기 합치기 트랜잭션 안에서 호출
 * 파일이 없는 옛 사진은 경로로 대조하고, 사본을 찾으면 원래 자리에 복구
 */
class LegacyPhotoMerge(private val db: DiaryDatabase, private val now: Long, private val fileSystem: FileSystem, workDir: Path) {
    private val aliases = workDir / "legacy-photo-aliases"

    /** 경로 원문을 남기지 않고, 같은 일기에서 파일 내용을 대조한 적이 있는 경로만 기록 */
    private fun alias(entryId: String, path: String) = aliases / "$entryId\u0000$path".encodeUtf8().sha256().hex()

    private fun knownHash(entryId: String, path: String): String? {
        val file = alias(entryId, path)
        return if (fileSystem.exists(file)) fileSystem.read(file) { readUtf8() } else null
    }

    private fun remember(entryId: String, path: String, hash: String) {
        if (knownHash(entryId, path) == hash) return
        fileSystem.createDirectories(aliases)
        val target = alias(entryId, path)
        val temp = aliases / "${target.name}.tmp"
        fileSystem.write(temp) { writeUtf8(hash) }
        fileSystem.atomicMove(temp, target)
    }

    suspend fun merge(entryId: String, incoming: List<MediaEntity>): List<MediaEntity> {
        if (incoming.isEmpty()) return emptyList()
        val rows = db.mediaDao().forEntry(entryId).toMutableList()
        val editing = db.draftDao().get(entryId)?.entryChanged == false
        val added = mutableListOf<MediaEntity>()
        var changed = false
        for (photo in incoming) {
            val same = photo.sha256?.let { hash -> rows.firstOrNull { it.sha256 == hash } }
            if (same != null && mergeAlias(entryId, rows, photo.legacyPath, same)) changed = true
            val old = same ?: findByPath(entryId, rows, photo)
            if (old == null || canRestore(old, photo)) {
                val row = store(entryId, rows, old, photo)
                if (editing && row.status == MediaStatus.NORMAL.id) appendToDraft(row)
                added += photo
            }
        }
        if (added.isNotEmpty() || changed) db.entryDao().markPhotosMerged(entryId, now)
        return added
    }

    private suspend fun mergeAlias(entryId: String, rows: MutableList<MediaEntity>, path: String?, same: MediaEntity): Boolean {
        if (path == null || same.legacyPath == path) return false
        remember(entryId, path, requireNotNull(same.sha256))
        return removeMissing(rows, path)
    }

    /** 경로가 같더라도 두 파일의 내용이 다르면 각각 보존 */
    private fun findByPath(entryId: String, rows: List<MediaEntity>, photo: MediaEntity): MediaEntity? {
        val path = photo.legacyPath ?: return null
        val existing = rows.firstOrNull { it.legacyPath == path && (it.sha256 == null || photo.sha256 == null) }
        return if (existing != null || photo.sha256 != null) {
            existing
        } else {
            knownHash(entryId, path)?.let { known ->
                rows.firstOrNull { it.sha256 == known && it.status == MediaStatus.NORMAL.id }
            }
        }
    }

    private fun canRestore(old: MediaEntity, photo: MediaEntity): Boolean =
        old.status != MediaStatus.NORMAL.id && photo.status == MediaStatus.NORMAL.id

    private suspend fun removeMissing(rows: MutableList<MediaEntity>, path: String): Boolean {
        val missing = rows.filter { it.legacyPath == path && it.sha256 == null && it.status == MediaStatus.MISSING.id }
        for (row in missing) db.mediaDao().deleteMissing(row.id)
        return rows.removeAll(missing)
    }

    private suspend fun store(entryId: String, rows: MutableList<MediaEntity>, old: MediaEntity?, photo: MediaEntity): MediaEntity {
        val row = photo.copy(
            id = old?.id ?: photo.id,
            entryId = entryId,
            sortOrder = old?.sortOrder ?: ((rows.lastOrNull()?.sortOrder ?: -1) + 1)
        )
        if (old == null) {
            db.mediaDao().insertAll(listOf(row))
            rows += row
        } else {
            db.mediaDao().update(row)
            rows[rows.indexOf(old)] = row
        }
        return row
    }

    private suspend fun appendToDraft(photo: MediaEntity) {
        db.draftDao().appendMedia(
            DraftMediaEntity(
                photo.entryId,
                requireNotNull(photo.fileName),
                requireNotNull(photo.sha256),
                photo.width,
                photo.height,
                photo.byteSize,
                0
            )
        )
    }
}
