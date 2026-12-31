package org.sjhstudio.diary.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * 임시 저장본(data-model.md Draft)
 * 새 글마다 `new-<UUID>`를 키로 씀. 예전 새 글은 `new`, 수정 중인 글은 일기 ID를 씀
 * 백업에 싣지 않음(`docs/backup.md`)
 */
@Entity(tableName = "draft")
data class DraftEntity(
    @PrimaryKey val key: String,
    val date: String,
    val time: String,
    @ColumnInfo(name = "body_html") val bodyHtml: String,
    val mood: String?,
    val weather: String?,
    @ColumnInfo(name = "place_name") val placeName: String?,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "weather_auto_filled") val weatherAutoFilled: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /**
     * 이 저장본을 남겨 둔 뒤 일기에 생긴 일
     * 0은 그대로, 1은 복원이나 체크로 바뀜, 2는 바뀐 일기를 사용자가 휴지통에 넣음
     */
    @ColumnInfo(name = "entry_changed", defaultValue = "0") val entryChange: Int = 0
) {
    /** 저장할 때 덮어쓰지 않고 둘 다 남김(헌법 I) */
    val entryChanged: Boolean get() = entryChange != 0

    /** 일기가 휴지통에 있다면 사용자가 아니라 복원이 넣은 것 */
    val isLeftByRestore: Boolean get() = entryChange == 1
}

/**
 * 임시 저장본의 사진
 * 저장하면 `media`로 옮기고 지움
 * 옮겨 온 일기처럼 같은 사진이 두 줄일 수 있어 순서를 키로 씀
 */
@Entity(
    tableName = "draft_media",
    primaryKeys = ["draft_key", "sort_order"],
    foreignKeys = [
        ForeignKey(
            entity = DraftEntity::class,
            parentColumns = ["key"],
            childColumns = ["draft_key"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["file_name"], name = "index_draft_media_file_name")]
)
data class DraftMediaEntity(
    @ColumnInfo(name = "draft_key") val draftKey: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    val sha256: String,
    val width: Int?,
    val height: Int?,
    @ColumnInfo(name = "byte_size") val byteSize: Long?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int
)
