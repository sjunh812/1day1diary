package org.sjhstudio.diary.core.data.diary

import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.data.photo.PhotoStore
import org.sjhstudio.diary.core.data.photo.PhotoStoreException
import org.sjhstudio.diary.core.data.photo.StoredPhoto
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DraftEntity
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.MergeMarkEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.database.asModel
import org.sjhstudio.diary.core.database.isEditable
import org.sjhstudio.diary.core.database.withDurableTransaction
import org.sjhstudio.diary.core.model.AddPhotosResult
import org.sjhstudio.diary.core.model.Draft
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.DraftPhoto
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.PhotoLimit
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.model.richtext.RichTextSanitizer
import org.sjhstudio.diary.core.model.richtext.hasWords
import org.sjhstudio.diary.core.model.richtext.toPlainText

/**
 * 저장 조건: 글, 사진, 기분 가운데 하나는 있어야 함
 * [hasText]는 본문을 아직 HTML로 꺼내지 않았을 때 넘김
 */
fun Draft.canSave(hasText: Boolean = hasWords(toPlainText(bodyHtml))): Boolean = hasText || photos.isNotEmpty() || mood != null

class DefaultDraftRepository(
    private val db: DiaryDatabase,
    private val photos: PhotoStore,
    private val clock: Clock = Clock.System,
    /**
     * 한 편에 새로 붙일 수 있는 사진 수
     * 지금 요금제를 따름
     * 재설치 직후처럼 요금제를 아직 모르면 알 때까지 잠깐 기다림
     */
    private val photoLimit: suspend () -> Int = { PhotoLimit.FREE }
) : DraftRepository,
    DraftReader by RoomDraftReader(db, clock) {
    private val drafts get() = db.draftDao()
    private val edits = DraftEntries(db, clock)
    private val media get() = db.mediaDao()

    /** 임시 저장본 바꾸기. 짧게 끝나는 일만 넣어 글 자동 저장이 밀리지 않게 함 */
    private val changing = KeyedLock()

    /** 사진 더하기끼리의 차례. 요금제를 기다리고 그림을 읽는 긴 일은 여기서 함 */
    private val adding = KeyedLock()

    override suspend fun matchesEntry(key: DraftKey.Edit): Boolean = changing.inOrder(key) { edits.matchesEntry(key) }

    // 저장과 지우기 사이에 끼어 저장한 일기의 임시 저장본이 되살아나지 않게 같은 줄에 세움
    override suspend fun save(draft: Draft) = changing.inOrder(draft.key) { drafts.upsert(draft.asEntity()) }

    override suspend fun addPhotos(key: DraftKey, picked: List<PickedImage>): AddPhotosResult = adding.inOrder(key) {
        val limit = photoLimit()
        // 화면이 더하는 사이 저장이나 버리기로 임시 저장본이 지워졌으면 붙일 곳이 없음
        // 자리는 시작할 때만 셈. 더하는 사이 뺀 사진의 자리까지 채우면 되돌릴 자리가 없음
        val room = changing.inOrder(key) { roomLeft(key, limit) } ?: return@inOrder AddPhotosResult.Added(0, failed = picked.size)
        var added = 0
        var failed = 0
        var notStored = false
        for (image in picked) {
            if (added == room) break
            // 읽거나 쓰지 못한 그림은 자리를 쓰지 않아 나머지를 계속 더함. 공간이 없으면 뒤 그림도 쓰지 못해 멈춤
            val stored =
                try {
                    photos.store(image)
                } catch (error: PhotoStoreException) {
                    if (error.noSpace) return@inOrder AddPhotosResult.NoSpace(added)
                    notStored = true
                    null
                }
            // 읽는 사이 되돌린 사진이 마지막 자리를 채웠으면 이 그림은 못 더함
            when (stored?.let { photo -> changing.inOrder(key) { append(key, photo, limit) } }) {
                null -> failed++
                0 -> Unit
                else -> added++
            }
        }
        when {
            notStored -> AddPhotosResult.NotStored(added)
            added + failed < picked.size -> AddPhotosResult.LimitReached(limit, canUpgrade = limit < PhotoLimit.PLUS, added = added)
            else -> AddPhotosResult.Added(added, failed)
        }
    }

    /** 자리가 있으면 끝에 붙임. 돌려주는 것은 붙이기 전에 남아 있던 [roomLeft] */
    private suspend fun append(key: DraftKey, photo: StoredPhoto, limit: Int): Int? {
        val room = roomLeft(key, limit)
        if (room != null && room > 0) {
            drafts.appendMedia(DraftMediaEntity(key.value, photo.fileName, photo.sha256, photo.width, photo.height, photo.byteSize, 0))
        }
        return room
    }

    /** 더 붙일 수 있는 사진 수. 임시 저장본이 없으면 null */
    private suspend fun roomLeft(key: DraftKey, limit: Int): Int? =
        if (drafts.get(key.value) == null) null else (limit - photoCount(key)).coerceAtLeast(0)

    override suspend fun removePhoto(key: DraftKey, fileName: String, near: Int): RemovedPhoto? = changing.inOrder(key) {
        val before = photoCount(key)
        drafts.removeMedia(key.value, fileName, near, clock.nowMillis())?.let {
            RemovedPhoto(DraftPhoto(it.fileName, it.sha256, it.width, it.height, it.byteSize), it.sortOrder, before)
        }
    }

    override suspend fun restorePhoto(key: DraftKey, removed: RemovedPhoto): Boolean {
        val limit = maxOf(photoLimit(), removed.countBefore)
        return changing.inOrder(key) {
            if ((roomLeft(key, limit) ?: 0) == 0) return@inOrder false
            val photo = removed.photo
            val row = DraftMediaEntity(key.value, photo.fileName, photo.sha256, photo.width, photo.height, photo.byteSize, removed.index)
            drafts.restoreMedia(row, clock.nowMillis())
            true
        }
    }

    /** 한도로 세는 사진 수. 원래 일기에 저장할 글이면 임시 저장본에 없는 찾을 수 없는 옛 사진까지 */
    private suspend fun photoCount(key: DraftKey): Int {
        val fixed = edits.savedOver(key)?.let { old -> media.forEntry(old.id).count { it.status != MediaStatus.NORMAL.id } } ?: 0
        return drafts.media(key.value).size + fixed
    }

    override suspend fun reorderPhotos(key: DraftKey, order: List<Int>) =
        changing.inOrder(key) { drafts.reorderMedia(key.value, order, clock.nowMillis()) }

    override suspend fun commit(key: DraftKey): String = changing.inOrder(key) { edits.commit(key) }

    // 닫은 직후 전원이 끊겨도 지운 임시글이 다시 나타나지 않게 함
    override suspend fun discard(key: DraftKey) = changing.inOrder(key) {
        db.withDurableTransaction { drafts.delete(key.value) }
    }
}

private fun Clock.nowMillis(): Long = now().toEpochMilliseconds()

/** 임시 저장본마다 일을 한 줄로 세움. 기다리는 일이 없는 줄은 없앰 */
private class KeyedLock {
    private class Line {
        val turn = Mutex()
        var users = 0
    }

    private val lines = mutableMapOf<String, Line>()
    private val guard = Mutex()

    suspend fun <T> inOrder(key: DraftKey, block: suspend () -> T): T {
        val line = guard.withLock { lines.getOrPut(key.value) { Line() }.also { it.users++ } }
        try {
            return line.turn.withLock { block() }
        } finally {
            withContext(NonCancellable) { guard.withLock { if (--line.users == 0) lines.remove(key.value) } }
        }
    }
}

private class RoomDraftReader(private val db: DiaryDatabase, private val clock: Clock) : DraftReader {
    private val drafts get() = db.draftDao()
    private val entries get() = db.entryDao()
    private val media get() = db.mediaDao()
    private val edits = DraftEntries(db, clock)

    override fun draft(key: DraftKey): Flow<Draft?> =
        combine(drafts.observe(key.value), drafts.observeMedia(key.value)) { draft, rows -> draft?.asModel(rows) }.rejoiningAfterFirst()

    override suspend fun recentPlaces(): List<String> = db.entryDao().recentPlaces(RECENT_PLACES)

    override suspend fun latestNew(): Draft? =
        drafts.newDrafts().firstNotNullOfOrNull { row -> row.asModel(drafts.media(row.key)).takeIf { it.canSave() && !it.isUntouched() } }

    /** 휴지통 일기와 같은 저장본은 이어 쓸 것이 없음 */
    private suspend fun Draft.isUntouched(): Boolean = (key as? DraftKey.Edit)?.let { edits.matchesEntry(it) } ?: false

    override suspend fun openEdit(entryId: String): OpenedEdit? =
        drafts.openEdit(entryId, clock.nowMillis(), entries, media)?.let { opened ->
            // 열어만 두고 앱이 꺼지면 일기와 같은 저장본이 남음. 이어 여는 글로 보지 않음
            val resumed = opened.resumed && !edits.matchesEntry(DraftKey.Edit(entryId))
            OpenedEdit(opened.draft.asModel(opened.media), resumed, opened.draft.entryChanged)
        }
}

internal class DraftEntries(private val db: DiaryDatabase, private val clock: Clock) {
    private val drafts get() = db.draftDao()
    private val entries get() = db.entryDao()
    private val media get() = db.mediaDao()

    suspend fun matchesEntry(key: DraftKey.Edit): Boolean {
        val draft = drafts.get(key.value) ?: return true
        return entries.get(key.entryId)?.let { old ->
            val photosChanged = photosChanged(key, media.forEntry(old.id))
            !photosChanged && draft.toEntry(old.id, old, clock.nowMillis(), photosChanged = false) == old
        } ?: false
    }

    /** 저장하면 고쳐질 원래 일기. 복원이 바꿨거나 휴지통에 있으면 새 일기로 남겨 null */
    suspend fun savedOver(key: DraftKey): EntryEntity? {
        val old = (key as? DraftKey.Edit)?.let { entries.get(it.entryId) } ?: return null
        return old.takeIf { it.deletedAt == null && drafts.get(key.value)?.entryChanged == false }
    }

    private suspend fun photosChanged(key: DraftKey, oldMedia: List<MediaEntity>): Boolean =
        drafts.media(key.value).map { it.sha256 } != oldMedia.filter { it.isEditable }.map { it.sha256 }

    // 복원과 저장이 섞이지 않게 읽기부터 쓰기까지 한 트랜잭션으로 묶음
    // 저장 완료를 알리기 전에 일기와 임시글 삭제를 함께 디스크에 기록함
    @OptIn(ExperimentalUuidApi::class)
    suspend fun commit(key: DraftKey): String = db.withDurableTransaction {
        val draft = requireNotNull(drafts.get(key.value)) { "임시 저장본이 없다" }
        val rows = drafts.media(key.value)
        val now = clock.nowMillis()
        // 복원으로 일기가 사라졌어도 쓴 글은 새 일기로 남김
        val old = (key as? DraftKey.Edit)?.let { entries.get(it.entryId) }
        val oldMedia = old?.let { media.forEntry(it.id) }.orEmpty()
        val photosChanged = photosChanged(key, oldMedia)
        val id = old?.id ?: Uuid.random().toString()
        val entry = draft.toEntry(id, old, now, photosChanged)
        when {
            // 고친 것이 없으면 복원이나 사진 받기가 그사이 바꾼 일기를 그대로 둠
            entry == old && !photosChanged && old.deletedAt == null -> {
                drafts.delete(key.value)
                id
            }

            // 휴지통 일기를 고치면 쓴 글이 휴지통에 묻힘
            old != null && savedOver(key) == null -> keepBoth(key, draft, rows, old, now)

            else -> {
                drafts.commit(key.value, entry, mediaRows(id, rows, oldMedia, now), entries, media)
                id
            }
        }
    }

    /**
     * 복원이 바꾼 일기를 남겨 둔 글로 덮어쓰지 않음
     * 합치기의 둘 다 남기기처럼 표시해 사용자가 상세에서 고르게 함
     * [commit]의 트랜잭션 안에서 불림
     */
    @OptIn(ExperimentalUuidApi::class)
    private suspend fun keepBoth(key: DraftKey, draft: DraftEntity, rows: List<DraftMediaEntity>, old: EntryEntity, now: Long): String {
        val id = Uuid.random().toString()
        val copy = draft.toEntry(id, null, now, photosChanged = true)
        drafts.commit(key.value, copy, mediaRows(id, rows, emptyList(), now), entries, media)
        db.backupDao().mark(
            listOf(
                MergeMarkEntity(old.id, KEPT_BOTH, id, SOURCE_DRAFT, now),
                MergeMarkEntity(id, KEPT_BOTH, old.id, SOURCE_DRAFT, now)
            )
        )
        return id
    }

    private fun DraftEntity.toEntry(id: String, old: EntryEntity?, now: Long, photosChanged: Boolean): EntryEntity {
        // 고치지 않은 본문은 그대로 둠
        // 레거시 원문과 서식 없는 글이 바뀌지 않게
        val kept = old != null && bodyHtml == old.bodyHtml
        // 쓴 글이 없는 본문은 빈 본문(기분만 남긴 일기)
        val body = if (kept) bodyHtml else RichTextSanitizer.sanitize(bodyHtml).takeIf { hasWords(toPlainText(it)) }.orEmpty()
        val plain = if (kept) old.plainText else toPlainText(body)
        val entry =
            EntryEntity(
                id = id,
                date = date,
                time = time,
                bodyHtml = body,
                plainText = plain,
                mood = mood,
                weather = weather,
                placeName = placeName?.trim()?.takeIf { it.isNotEmpty() },
                // 즐겨찾기는 수정 화면에서 바꾸지 않음
                // 남겨 둔 글을 저장해도 그사이 누른 별이 되돌아가지 않게
                isFavorite = old?.isFavorite ?: isFavorite,
                createdAt = old?.createdAt ?: now,
                updatedAt = old?.updatedAt ?: now,
                deletedAt = old?.deletedAt,
                legacyId = old?.legacyId,
                legacyCreateDate = old?.legacyCreateDate,
                legacyLocation = old?.legacyLocation
            )
        // 보이는 값이 바뀔 때만 고친 시각을 올림(합치기가 씀)
        // 사진의 더하기, 빼기, 순서도 보이는 값
        return if (old == null || (entry == old && !photosChanged)) entry else entry.copy(updatedAt = now)
    }

    /**
     * 같은 사진은 원래 줄(ID, 만든 시각, 옛 경로)을 잇고 순서만 바꿈
     * 편집할 수 없는 사진은 원래 자리에 두고 나머지만 교체
     */
    @OptIn(ExperimentalUuidApi::class)
    private fun mediaRows(entryId: String, rows: List<DraftMediaEntity>, old: List<MediaEntity>, now: Long): List<MediaEntity> {
        val reusable = old.filter { it.isEditable }.groupBy { it.sha256 }.mapValues { it.value.toMutableList() }
        val kept =
            rows.map { row ->
                reusable[row.sha256]?.takeIf { it.isNotEmpty() }?.let { copies ->
                    val same = copies.indexOfFirst { it.sortOrder == row.sortOrder }
                    copies.removeAt(same.coerceAtLeast(0)).copy(sortOrder = row.sortOrder)
                }
                    ?: MediaEntity(
                        id = Uuid.random().toString(),
                        entryId = entryId,
                        sortOrder = row.sortOrder,
                        status = MediaStatus.NORMAL.id,
                        fileName = row.fileName,
                        sha256 = row.sha256,
                        width = row.width,
                        height = row.height,
                        byteSize = row.byteSize,
                        legacyPath = null,
                        createdAt = now
                    )
            }
        // 임시글에서 옮긴 자리와 아직 받지 못한 사진의 자리를 합친 뒤 순번을 매김
        val fixed = old.filterNot { it.isEditable }
        val ordered = if (fixed.isEmpty()) kept else (kept + fixed).sortedBy { it.sortOrder }
        return ordered.mapIndexed { index, row -> if (row.sortOrder == index) row else row.copy(sortOrder = index) }
    }
}

private const val RECENT_PLACES = 6
private const val KEPT_BOTH = "kept_both"
private const val SOURCE_DRAFT = "draft"
