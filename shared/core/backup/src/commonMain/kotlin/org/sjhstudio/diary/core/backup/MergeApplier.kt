package org.sjhstudio.diary.core.backup

import androidx.room3.withWriteTransaction
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.MergeMarkEntity
import org.sjhstudio.diary.core.database.SyncBaseEntity
import org.sjhstudio.diary.core.database.fillLostPhoto
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.TRASH_KEEP_DAYS
import org.sjhstudio.diary.core.platform.isIntact

/**
 * 합치기 계획
 * 미리보기 숫자는 이 값이고, 확인하면 같은 값대로 씀
 * 숫자는 홈에 보이는 변화만 셈. 휴지통으로만 들어가는 일기는 빼서 백업 목록의 편수와 같음
 * 수정은 들어오는 쪽이나 이 기기 쪽 하나라도 휴지통 밖이면 홈이 바뀌어 셈
 */
data class MergePlan(
    val items: List<Pair<MergeEntry, MergeAction>>,
    val local: Map<String, MergeEntry>,
    /** 전에 둘 다 남긴 일기의 ID와 그때 만든 사본의 ID */
    private val copies: Map<String, String> = emptyMap()
) {
    fun count(action: MergeAction): Int = items.count { (item, planned) -> planned == action && changesHome(item, planned) }

    /** 휴지통 안에서만 더해지거나 바뀌는 일기. 홈 숫자에는 없지만 합치면 달라짐 */
    fun toTrash(): Int = items.count { (item, planned) -> planned != MergeAction.KEEP && !changesHome(item, planned) }

    /** 그대로 둘 일기에서 찾을 수 없던 사진 중 [item]이 가진 것 */
    internal fun lostHere(item: MergeEntry): List<MediaEntity> =
        photosHere(item).filter { it.sha256 == null }.map { it.foundIn(item.media) }

    /** 이 기기에서 [item]에 해당하는 일기의 사진. 둘 다 남긴 사본의 사진까지 */
    internal fun photosHere(item: MergeEntry): List<MediaEntity> =
        listOfNotNull(item.entry.id, copies[item.entry.id]).flatMap { local[it]?.media.orEmpty() }

    private fun changesHome(item: MergeEntry, action: MergeAction): Boolean {
        val incomingShown = item.entry.deletedAt == null
        return if (action == MergeAction.REPLACE) incomingShown || local[item.entry.id]?.entry?.deletedAt == null else incomingShown
    }
}

/** 합친 결과 숫자 */
data class MergeCounts(val added: Int, val updated: Int, val keptBoth: Int, val toTrash: Int = 0)

/**
 * 합치기를 계획하고 한 트랜잭션으로 씀
 * 중간에 실패하면 아무것도 바뀌지 않음(contracts/merge-rules.md)
 */
@OptIn(ExperimentalUuidApi::class)
class MergeApplier(
    private val db: DiaryDatabase,
    private val fileSystem: FileSystem,
    private val mediaDir: Path,
    private val clock: Clock = Clock.System,
    private val newId: () -> String = { Uuid.random().toString() }
) {
    /** 이 기기에 내용까지 맞는 파일이 있어 받을 필요가 없는 사진 */
    internal fun available(photo: MediaEntity): Boolean = photo.status == MediaStatus.NORMAL.id && intact(photo)

    private fun intact(photo: MediaEntity): Boolean {
        val name = photo.fileName
        val hash = photo.sha256
        return name != null && hash != null && intact(name, hash)
    }

    private fun intact(name: String, sha256: String): Boolean = fileSystem.isIntact(mediaDir / name, sha256)

    suspend fun plan(backup: List<MergeEntry>, fromOtherDevice: Boolean = false): MergePlan {
        val dao = db.backupDao()
        val media = dao.allMedia().groupBy { it.entryId }
        val local = dao.allEntries().associate { it.id to MergeEntry(it, media[it.id].orEmpty()) }
        val bases = dao.bases().associate { it.entryId to it.baseUpdatedAt }
        val sameTime = local.values.groupBy { it.entry.updatedAt }
        val copies = HashMap<String, String>()
        return MergePlan(
            backup.map { item ->
                val action = MergeRules.decide(item, local[item.entry.id], bases[item.entry.id], fromOtherDevice)
                // 둘 다 남긴 일기는 기준값을 그대로 두어 같은 백업을 또 합치면 또 둘 다로 나옴
                // 백업과 같은 사본이 이미 있으면 그 일은 끝난 것
                // 그 뒤 이 기기에서 백업해 기준값이 올랐어도, 뒤늦게 찾은 사진은 사본에도 채움
                val copy =
                    sameTime[item.entry.updatedAt].orEmpty().takeIf { action == MergeAction.KEEP_BOTH || action == MergeAction.KEEP }
                        ?.firstOrNull { MergeRules.isKeptCopy(it, of = item) }
                if (copy != null) copies[item.entry.id] = copy.entry.id
                item to if (copy != null) MergeAction.KEEP else action
            },
            local,
            copies
        )
    }

    suspend fun apply(plan: MergePlan, source: String): MergeCounts {
        val dao = db.backupDao()
        val entries = db.entryDao()
        val media = db.mediaDao()
        val now = clock.now().toEpochMilliseconds()
        // 다른 기기에서 이전한 일기면 같은 옛 번호가 다른 일기
        // 번호는 표시에 쓰지 않아 겹치면 비움
        val taken = plan.local.values.mapNotNull { row -> row.entry.legacyId?.let { it to row.entry.id } }.toMap(HashMap())
        db.withWriteTransaction {
            val following = db.draftDao().followingTrash()
            for ((item, action) in plan.items) {
                val legacyId = item.entry.legacyId?.takeIf { taken[it] == null || taken[it] == item.entry.id }
                val incoming = item.entry.copy(deletedAt = keepInTrash(item.entry.deletedAt, now), legacyId = legacyId)
                val here = plan.photosHere(item)
                when (action) {
                    MergeAction.KEEP -> fillLost(here, item.media)

                    MergeAction.ADD -> {
                        val photos = item.media.map { it.settled() }
                        entries.insertAll(listOf(incoming))
                        media.insertAll(photos)
                        dao.setBase(listOf(SyncBaseEntity(incoming.id, incoming.updatedAt)))
                    }

                    MergeAction.REPLACE -> {
                        val photos = item.media.map { it.foundIn(here).settled() }
                        dao.updateEntry(incoming)
                        media.deleteForEntry(incoming.id)
                        media.insertAll(photos)
                        dao.setBase(listOf(SyncBaseEntity(incoming.id, incoming.updatedAt)))
                        // 수정하다 남겨 둔 글이 합쳐 온 일기를 덮어쓰지 않게 함
                        db.draftDao().markEntryChanged(incoming.id)
                    }

                    MergeAction.KEEP_BOTH -> {
                        val id = newId()
                        val photos = item.media.map { it.foundIn(here).settled() }
                        entries.insertAll(listOf(incoming.copy(id = id, legacyId = null)))
                        media.insertAll(photos.map { it.copy(id = newId(), entryId = id) })
                        fillLost(here, item.media)
                        dao.setBase(listOf(SyncBaseEntity(id, incoming.updatedAt)))
                        dao.mark(
                            listOf(
                                MergeMarkEntity(incoming.id, "kept_both", id, source, now),
                                MergeMarkEntity(id, "kept_both", incoming.id, source, now)
                            )
                        )
                    }
                }
            }
            db.draftDao().keepFollowing(following)
        }
        return MergeCounts(plan.count(MergeAction.ADD), plan.count(MergeAction.REPLACE), plan.count(MergeAction.KEEP_BOTH), plan.toTrash())
    }

    /** 이 기기에서 찾을 수 없던 옛 사진을 백업에 든 것으로 채움 */
    private suspend fun fillLost(here: List<MediaEntity>, incoming: List<MediaEntity>) {
        for (lost in here) {
            val found = lost.foundIn(incoming)
            if (found != lost) db.fillLostPhoto(found.settled())
        }
    }

    /**
     * 이번 백업에 든 사진이면 찾을 수 없다고 적어 둔 줄도 다시 받음
     * 복원이 끊기거나 깨진 파일을 읽었을 때 적힌 표시가 영영 남지 않게 함
     */
    suspend fun revive(inBackup: Set<String>) {
        val dao = db.backupDao()
        for (photo in dao.missingFiles().filter { it.sha256 in inBackup }) {
            val name = photo.fileName ?: continue
            val here = intact(name, photo.sha256)
            db.withWriteTransaction {
                if (here) db.draftDao().adoptArriving(photo.sha256, name, MediaStatus.MISSING.id)
                dao.reviveMissing(photo.sha256, name, (if (here) MediaStatus.NORMAL else MediaStatus.PENDING).id)
            }
        }
    }

    /**
     * 이번 백업에 든 사진인데 이 기기 파일이 없거나 내용이 다른 사진
     * 줄은 그대로 두고, 확인된 사본이 올 때만 파일을 바꿈([PhotoFetcher])
     */
    suspend fun damaged(inBackup: Set<String>): List<LocalPhotoRow> = db.backupDao().localPhotoFiles().filter { photo ->
        val name = photo.fileName
        photo.sha256 in inBackup && name != null && !intact(name, photo.sha256)
    }

    /**
     * 사진 파일이 이 기기에 있으면 바로 쓰고, 없으면 받을 때까지 대기
     * 찾을 수 없던 줄은 그대로 둠
     */
    private fun MediaEntity.settled(): MediaEntity {
        if (status == MediaStatus.MISSING.id) return this
        val here = fileName?.let { fileSystem.exists(mediaDir / it) } == true
        return copy(status = (if (here) MediaStatus.NORMAL else MediaStatus.PENDING).id)
    }

    /** 사본을 뜰 때 없던 사진도 그 뒤에 받아 이 기기에 있으면 바로 씀 */
    internal fun received(photo: MediaEntity): MediaEntity =
        if (photo.status != MediaStatus.NORMAL.id && intact(photo)) photo.copy(status = MediaStatus.NORMAL.id) else photo

    /** 복원 직후 자동 비움으로 다시 잃지 않게 휴지통 남은 날이 하루보다 적으면 7일을 줌 */
    private fun keepInTrash(deletedAt: Long?, now: Long): Long? {
        if (deletedAt == null) return null
        val left = deletedAt + TRASH_KEEP_DAYS.days.inWholeMilliseconds - now
        return if (left < 1.days.inWholeMilliseconds) now - (TRASH_KEEP_DAYS - GRACE_DAYS).days.inWholeMilliseconds else deletedAt
    }

    private companion object {
        const val GRACE_DAYS = 7
    }
}
