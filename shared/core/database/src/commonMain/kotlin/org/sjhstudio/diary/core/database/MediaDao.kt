package org.sjhstudio.diary.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.flow.Flow
import org.sjhstudio.diary.core.model.MediaStatus

/** 상태별 사진 수 */
data class MediaStatusCount(val status: String, val count: Int)

@Dao
interface MediaDao : LegacyMediaRows {
    @Query("SELECT * FROM media WHERE entry_id = :entryId ORDER BY sort_order")
    suspend fun forEntry(entryId: String): List<MediaEntity>

    /**
     * 상세가 봄
     * 복원이 사진을 받으면 일기 표는 그대로라 사진 줄을 따로 살핌
     */
    @Query("SELECT * FROM media WHERE entry_id = :entryId ORDER BY sort_order")
    fun observeForEntry(entryId: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE entry_id IN (:entryIds) ORDER BY entry_id, sort_order")
    suspend fun forEntries(entryIds: List<String>): List<MediaEntity>

    /**
     * 한 번에 넣음
     * 한 일기 안에서 같은 순서가 있으면 실패
     */
    @Insert
    suspend fun insertAll(media: List<MediaEntity>)

    @Query("DELETE FROM media WHERE entry_id = :entryId")
    suspend fun deleteForEntry(entryId: String)

    /** 임시 저장본이 일기로 바뀌는 사이에 사진을 놓치지 않도록 한 번에 조회 */
    @Query("SELECT file_name FROM media WHERE file_name IS NOT NULL UNION SELECT file_name FROM draft_media")
    suspend fun fileNames(): List<String>

    @Query("SELECT COUNT(*) FROM media")
    suspend fun count(): Int

    /**
     * 기다리거나 찾지 못한 사진 수
     * 이 값이 바뀌면 보이는 사진이 달라짐
     * 새 일기에 넣은 사진은 일기 표가 알리니 세지 않음
     */
    @Query("SELECT status, COUNT(*) AS count FROM media WHERE status != 'normal' GROUP BY status ORDER BY status")
    fun observeUnsettled(): Flow<List<MediaStatusCount>>

    @Update
    suspend fun update(media: MediaEntity)
}

/** 구버전에서 가져온 사진의 원본을 다시 찾을 때 쓰는 쿼리 */
interface LegacyMediaRows {
    @Query("DELETE FROM media WHERE id = :id AND status = 'missing' AND sha256 IS NULL")
    suspend fun deleteMissing(id: String)

    /** 찾을 수 없는 사진 가운데 원래 경로를 아는 줄(하루 한 번 다시 찾기) */
    @Query("SELECT * FROM media WHERE status = 'missing' AND legacy_path IS NOT NULL ORDER BY entry_id, sort_order")
    suspend fun missingWithLegacyPath(): List<MediaEntity>

    /** 백업에서 와 파일을 기다리는 사진 가운데 원래 경로를 아는 줄 */
    @Query("SELECT * FROM media WHERE status = 'pending' AND legacy_path IS NOT NULL AND sha256 IS NOT NULL")
    suspend fun pendingWithLegacyPath(): List<MediaEntity>

    /** 찾을 수 없는 사진까지, 일기에 이어진 옛 사진의 원래 경로 */
    @Query("SELECT entry_id AS entryId, legacy_path AS path FROM media WHERE legacy_path IS NOT NULL")
    suspend fun legacyPaths(): List<LegacyPathRow>

    /** 일기에 보이는 옛 사진의 원래 경로 */
    @Query("SELECT entry_id AS entryId, legacy_path AS path FROM media WHERE status = 'normal' AND legacy_path IS NOT NULL")
    suspend fun foundLegacyPaths(): List<LegacyPathRow>

    /**
     * 다시 찾은 파일만 채움. 그사이 바뀐 사진 순서는 그대로
     * 고친 줄 수. 지운 사진이면 0
     */
    @Query(
        "UPDATE media SET status = :status, file_name = :fileName, sha256 = :sha256, width = :width, height = :height, " +
            "byte_size = :byteSize WHERE id = :id AND status = 'missing'"
    )
    suspend fun found(id: String, status: String, fileName: String?, sha256: String?, width: Int?, height: Int?, byteSize: Long?): Int
}

/** 일기에 이어진 옛 사진의 원래 경로 */
data class LegacyPathRow(val entryId: String, val path: String)

/**
 * 찾을 수 없던 사진 줄에 [photo]의 파일을 채움. 그사이 지운 사진이면 false
 * 파일이 이 기기에 있으면 수정 중인 저장본에도 넣어 저장할 때 빠지지 않게 함. 받을 사진은 도착할 때 넣음
 */
suspend fun DiaryDatabase.fillLostPhoto(photo: MediaEntity): Boolean = withWriteTransaction {
    val filled = with(photo) { mediaDao().found(id, status, fileName, sha256, width, height, byteSize) } > 0
    if (filled && photo.status == MediaStatus.NORMAL.id && draftDao().get(photo.entryId)?.entryChanged == false) {
        // 찾는 동안 바뀐 순서를 따름
        draftDao().adoptMedia(mediaDao().forEntry(photo.entryId).first { it.id == photo.id })
    }
    filled
}
