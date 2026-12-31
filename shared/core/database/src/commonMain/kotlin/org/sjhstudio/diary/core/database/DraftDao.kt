package org.sjhstudio.diary.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.MediaStatus

/**
 * 고칠 수 있는 사진 줄
 * 찾을 수 없는 사진은 고칠 수 없어 임시 저장본에 싣지 않음
 */
val MediaEntity.isEditable: Boolean get() = status == MediaStatus.NORMAL.id && fileName != null && sha256 != null

/**
 * 수정 화면을 열어 읽은 줄
 * [resumed]면 전에 남겨 둔 임시 저장본을 이어 연 것
 */
data class EditDraftRows(val draft: DraftEntity, val media: List<DraftMediaEntity>, val resumed: Boolean) {
    override fun toString(): String = "EditDraftRows"
}

@Dao
interface DraftDao :
    DraftRows,
    DraftMediaRows,
    DraftDeletion,
    DraftRestoreRows {
    /**
     * 덮어쓰기(REPLACE)는 줄을 지워 사진 줄까지 함께 지워지므로 넣어 보고 있으면 고침
     * 복원이 남긴 표시는 화면이 모르는 값이라 자동 저장이 지우지 않게 그대로 이음
     */
    @Transaction
    suspend fun upsert(draft: DraftEntity) {
        if (insertIfAbsent(draft) == -1L) update(draft.copy(entryChange = get(draft.key)?.entryChange ?: draft.entryChange))
    }

    /**
     * 수정 화면 열기
     * 임시 저장본이 있으면 그대로 돌려주고, 없으면 일기에서 만듦
     * 일기가 없으면 null
     * 한 트랜잭션이라 사진 줄이 빠진 임시 저장본이 남지 않음
     * 그런 저장본을 저장하면 사진이 사라짐(헌법 I)
     */
    @Transaction
    suspend fun openEdit(entryId: String, now: Long, entries: EntryDao, mediaDao: MediaDao): EditDraftRows? {
        val existing = get(entryId)
        if (existing != null) {
            val rows = if (existing.entryChanged) media(entryId) else alignMedia(entryId)
            return EditDraftRows(existing, rows, resumed = true)
        }
        return entries.get(entryId)?.takeIf { it.deletedAt == null }?.let { entry ->
            val draft =
                DraftEntity(
                    key = entryId,
                    date = entry.date,
                    time = entry.time,
                    bodyHtml = entry.bodyHtml,
                    mood = entry.mood,
                    weather = entry.weather,
                    placeName = entry.placeName,
                    isFavorite = entry.isFavorite,
                    weatherAutoFilled = false,
                    updatedAt = now
                )
            upsert(draft)
            // 찾을 수 없는 사진은 저장할 때 그대로 둠
            val rows = mediaDao.forEntry(entryId).filter { it.isEditable }.map { it.asDraftMedia() }
            if (rows.isNotEmpty()) insertMedia(rows)
            EditDraftRows(draft, rows, resumed = false)
        }
    }

    /**
     * 수정하다 둔 저장본에 뒤늦게 도착한 사진을 더함
     * 저장본은 연 순간의 사진만 담아, 더하지 않으면 저장할 때 사용자가 뺀 사진으로 보고 지움
     */
    @Transaction
    suspend fun adoptArriving(sha256: String, name: String, status: String) {
        for ((key, arrivals) in arrivingMedia(sha256, name, status).groupBy { it.entryId }) {
            insertArriving(key, arrivals)
        }
    }

    /** 뒤늦게 찾은 사진은 본래 자리로, 처음 합친 사진은 맨 뒤로 */
    @Transaction
    suspend fun adoptMedia(row: MediaEntity, append: Boolean = false) {
        if (append) appendMedia(row.asDraftMedia()) else insertArriving(row.entryId, listOf(row))
    }

    /**
     * 사진 한 장을 끝에 붙임
     * 순번은 읽은 값을 믿지 않고 여기서 다시 계산
     */
    @Transaction
    suspend fun appendMedia(row: DraftMediaEntity) {
        insertMedia(listOf(row.copy(sortOrder = nextMediaOrder(row.draftKey))))
    }

    /**
     * 사진을 빼거나 순서를 바꿈
     * 순서 번호를 다시 매기므로 통째로 바꿈
     */
    @Transaction
    suspend fun replaceMedia(key: String, media: List<DraftMediaEntity>) {
        clearMedia(key)
        insertMedia(media)
    }

    /**
     * [fileName] 사진을 뺌. 자리는 바뀌어도 파일 이름은 그대로라 엉뚱한 사진을 빼지 않음
     * 같은 사진이 두 줄이면 [near] 자리에 가까운 줄. 없으면 그대로 둠
     */
    @Transaction
    suspend fun removeMedia(key: String, fileName: String, near: Int, now: Long): DraftMediaEntity? {
        val rows = media(key)
        val index = rows.indices.filter { rows[it].fileName == fileName }.minByOrNull { abs(it - near) } ?: return null
        // 수정 중에는 같은 사진도 원래 자리를 구분해야 미도착 사진 앞뒤가 바뀌지 않음
        val kept = rows.filterIndexed { i, _ -> i != index }
        replaceMedia(key, if (key.startsWith(DraftKey.New.PREFIX)) kept.mapIndexed { i, row -> row.copy(sortOrder = i) } else kept)
        edited(key, now)
        return rows[index]
    }

    /** 뺀 사진을 원래 자리에 되돌림 */
    @Transaction
    suspend fun restoreMedia(row: DraftMediaEntity, now: Long) {
        val key = row.draftKey
        edited(key, now)
        val rows = media(key)
        if (key.startsWith(DraftKey.New.PREFIX)) {
            val updated = rows.toMutableList()
            updated.add(row.sortOrder.coerceIn(0, rows.size), row)
            replaceMedia(key, updated.mapIndexed { i, media -> media.copy(sortOrder = i) })
        } else if (rows.none { it.sortOrder == row.sortOrder }) {
            insertMedia(listOf(row))
        } else {
            // 같은 자리에 새 사진을 붙였으면 그 자리부터 한 칸씩 옮김
            replaceMedia(key, rows.map { if (it.sortOrder < row.sortOrder) it else it.copy(sortOrder = it.sortOrder + 1) } + row)
        }
    }

    /** [order]가 지금 사진을 빠짐없이 나열하지 않으면 그사이 사진이 바뀐 것이라 그대로 둠 */
    @Transaction
    suspend fun reorderMedia(key: String, order: List<Int>, now: Long) {
        val rows = media(key)
        if (order.sorted() != rows.indices.toList()) return
        replaceMedia(key, order.mapIndexed { i, from -> rows[from].copy(sortOrder = rows[i].sortOrder) })
        edited(key, now)
    }

    /**
     * 저장: 일기와 사진을 쓰고 임시 저장본을 지움
     * 한 트랜잭션이라 실패하면 임시 저장본이 그대로 남음
     */
    @Transaction
    suspend fun commit(key: String, entry: EntryEntity, media: List<MediaEntity>, entries: EntryDao, mediaDao: MediaDao) {
        if (entries.update(entry) == 0) entries.insertAll(listOf(entry))
        mediaDao.deleteForEntry(entry.id)
        if (media.isNotEmpty()) mediaDao.insertAll(media)
        delete(key)
    }
}

private suspend fun DraftDao.insertArriving(key: String, arrivals: List<MediaEntity>) {
    alignMedia(key, arrivals.mapTo(HashSet()) { it.sortOrder })
    insertMedia(arrivals.map { it.asDraftMedia() })
}

private suspend fun DraftDao.alignMedia(key: String, arriving: Set<Int> = emptySet()): List<DraftMediaEntity> {
    val rows = media(key)
    if (rows.isEmpty()) return rows
    val aligned = rows.withOriginalSlots(originalMedia(key), arriving)
    if (aligned !== rows) replaceMedia(key, aligned)
    return aligned
}

private fun MediaEntity.asDraftMedia(): DraftMediaEntity =
    DraftMediaEntity(entryId, requireNotNull(fileName), requireNotNull(sha256), width, height, byteSize, sortOrder)

/** 이전 버전이 빈 순번을 없앤 임시글은 남아 있는 원본 사진 자리에 맞춤 */
private fun List<DraftMediaEntity>.withOriginalSlots(original: List<MediaEntity>, arriving: Set<Int>): List<DraftMediaEntity> {
    // 예전 사진을 다시 찾았을 때는 원본 행이 이미 정상으로 바뀌어 있음
    val (editable, fixed) = original.partition { it.isEditable && it.sortOrder !in arriving }
    val occupied = mapTo(HashSet()) { it.sortOrder }
    if (fixed.none { it.sortOrder in occupied }) return this

    val counts = groupingBy { it.sha256 }.eachCount().toMutableMap()
    val slots = editable.mapNotNull { photo ->
        val hash = requireNotNull(photo.sha256)
        val count = counts[hash] ?: return@mapNotNull null
        if (count == 1) counts.remove(hash) else counts[hash] = count - 1
        photo.sortOrder
    }
    val next = (original.lastOrNull()?.sortOrder ?: -1) + 1
    return mapIndexed { i, row -> row.copy(sortOrder = slots.getOrNull(i) ?: (next + i - slots.size)) }
}

interface DraftRows {
    @Query("SELECT EXISTS(SELECT 1 FROM draft)")
    suspend fun hasDrafts(): Boolean

    @Query("SELECT * FROM draft WHERE `key` = :key")
    fun observe(key: String): Flow<DraftEntity?>

    @Query("SELECT * FROM draft WHERE `key` = :key")
    suspend fun get(key: String): DraftEntity?

    /**
     * 새 일기로 이어 쓸 저장본. 최근에 고친 것부터
     * 사용자가 버리지 않았는데 일기가 보이지 않으면 복원이 없애거나 휴지통에 넣은 것. 고치던 글을 잃지 않게 함께 넣음
     */
    @Query(
        "SELECT * FROM draft WHERE `key` LIKE 'new%' " +
            "OR (entry_changed = 1 AND NOT EXISTS (SELECT 1 FROM entry WHERE id = draft.`key` AND deleted_at IS NULL)) " +
            "ORDER BY updated_at DESC"
    )
    suspend fun newDrafts(): List<DraftEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(draft: DraftEntity): Long

    @Update
    suspend fun update(draft: DraftEntity)

    /** 사진만 바꿔도 마지막에 고친 글로 이어 쓰게 함 */
    @Query("UPDATE draft SET updated_at = :now WHERE `key` = :key")
    suspend fun edited(key: String, now: Long)
}

interface DraftMediaRows {
    @Query("SELECT * FROM draft_media WHERE draft_key = :key ORDER BY sort_order")
    fun observeMedia(key: String): Flow<List<DraftMediaEntity>>

    @Query("SELECT * FROM draft_media WHERE draft_key = :key ORDER BY sort_order")
    suspend fun media(key: String): List<DraftMediaEntity>

    @Insert
    suspend fun insertMedia(media: List<DraftMediaEntity>)

    /** 이번에 도착하는 줄만 포함. 이미 편집 중에 뺀 사진은 다시 넣지 않음 */
    @Query(
        "SELECT m.* FROM media m JOIN draft d ON d.`key` = m.entry_id " +
            "WHERE d.entry_changed = 0 AND m.sha256 = :sha256 AND m.file_name = :name AND m.status = :status " +
            "ORDER BY m.entry_id, m.sort_order"
    )
    suspend fun arrivingMedia(sha256: String, name: String, status: String): List<MediaEntity>

    @Query("SELECT * FROM media WHERE entry_id = :key ORDER BY sort_order")
    suspend fun originalMedia(key: String): List<MediaEntity>

    // 새 사진이 아직 오지 않은 사진의 자리를 차지하지 않게 함
    @Query(
        "SELECT MAX(COALESCE((SELECT MAX(sort_order) FROM draft_media WHERE draft_key = :key), -1), " +
            "COALESCE((SELECT MAX(sort_order) FROM media WHERE entry_id = :key), -1)) + 1"
    )
    suspend fun nextMediaOrder(key: String): Int

    @Query("DELETE FROM draft_media WHERE draft_key = :key")
    suspend fun clearMedia(key: String)
}

interface DraftDeletion {
    @Query("DELETE FROM draft WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM draft WHERE `key` IN (:keys)")
    suspend fun deleteAll(keys: List<String>)
}

/** 복원이나 휴지통이 일기를 바꾼 저장본. 열쇠는 그대로 두어 열려 있던 쓰기 화면도 같은 저장본에 이어 씀 */
interface DraftRestoreRows {
    /** 이 일기가 바뀌었다고 적음 */
    @Query("UPDATE draft SET entry_changed = 1 WHERE `key` = :entryId")
    suspend fun markEntryChanged(entryId: String)

    /** 사용자가 직접 휴지통에 넣음. 고치던 글도 일기를 따라감 */
    @Query("UPDATE draft SET entry_changed = 2 WHERE `key` = :entryId AND entry_changed = 1")
    suspend fun followToTrash(entryId: String)

    /** 바꾸기가 일기를 통째로 바꿈. 고치던 저장본은 모두 옛 일기를 보고 있음 */
    @Query("UPDATE draft SET entry_changed = 1 WHERE `key` NOT LIKE 'new%'")
    suspend fun markAllEntriesChanged()

    /** 사용자가 휴지통에 넣은 일기를 따라가는 저장본 */
    @Query("SELECT `key` FROM draft WHERE entry_changed != 1 AND `key` IN (SELECT id FROM entry WHERE deleted_at IS NOT NULL)")
    suspend fun followingTrash(): List<String>

    /** 복원하기 전의 [following]([followingTrash])은 일기가 여전히 휴지통에 있으면 계속 따라감 */
    @Transaction
    suspend fun keepFollowing(following: List<String>) = following.chunked(SQL_ARGS).forEach { followAgain(it) }

    @Query(
        "UPDATE draft SET entry_changed = 2 WHERE entry_changed = 1 AND " +
            "`key` IN (SELECT id FROM entry WHERE deleted_at IS NOT NULL AND id IN (:keys))"
    )
    suspend fun followAgain(keys: List<String>)

    /** [before] 전에 휴지통에 들어간 일기의 저장본 */
    @Query("SELECT * FROM draft WHERE `key` IN (SELECT id FROM entry WHERE deleted_at < :before)")
    suspend fun ofTrash(before: Long): List<DraftEntity>
}

/** SQLite 질의 하나에 넣는 값의 수 */
private const val SQL_ARGS = 500
