package org.sjhstudio.diary.core.backup

import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import okio.Path
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity

/**
 * 받은 스냅샷을 읽기 전용으로 열어 일기와 사진 줄을 읽음
 * 버전이 달라도 읽는 열은 여기 한곳에서 맞춤
 */
object SnapshotReader {
    fun read(path: Path): List<MergeEntry> {
        val connection = BundledSQLiteDriver().open(path.toString(), READ_ONLY)
        try {
            val media =
                connection
                    .prepare(MEDIA_COLUMNS)
                    .use { statement -> buildList { while (statement.step()) add(statement.media()) } }
                    .groupBy { it.entryId }
            return connection.prepare(ENTRY_COLUMNS).use { statement ->
                buildList {
                    while (statement.step()) {
                        val entry = statement.entry()
                        add(MergeEntry(entry, media[entry.id].orEmpty()))
                    }
                }
            }
        } finally {
            connection.close()
        }
    }

    private fun SQLiteStatement.text(index: Int) = if (isNull(index)) null else getText(index)

    private fun SQLiteStatement.int(index: Int) = if (isNull(index)) null else getInt(index)

    private fun SQLiteStatement.long(index: Int) = if (isNull(index)) null else getLong(index)

    private fun SQLiteStatement.media() = MediaEntity(
        getText(MediaColumn.ID.ordinal),
        getText(MediaColumn.ENTRY_ID.ordinal),
        getInt(MediaColumn.SORT_ORDER.ordinal),
        getText(MediaColumn.STATUS.ordinal),
        text(MediaColumn.FILE_NAME.ordinal),
        text(MediaColumn.SHA256.ordinal),
        int(MediaColumn.WIDTH.ordinal),
        int(MediaColumn.HEIGHT.ordinal),
        long(MediaColumn.BYTE_SIZE.ordinal),
        text(MediaColumn.LEGACY_PATH.ordinal),
        getLong(MediaColumn.CREATED_AT.ordinal)
    )

    private fun SQLiteStatement.entry() = EntryEntity(
        id = getText(EntryColumn.ID.ordinal),
        date = getText(EntryColumn.DATE.ordinal),
        time = getText(EntryColumn.TIME.ordinal),
        bodyHtml = getText(EntryColumn.BODY_HTML.ordinal),
        plainText = getText(EntryColumn.PLAIN_TEXT.ordinal),
        mood = text(EntryColumn.MOOD.ordinal),
        weather = text(EntryColumn.WEATHER.ordinal),
        placeName = text(EntryColumn.PLACE_NAME.ordinal),
        isFavorite = getInt(EntryColumn.IS_FAVORITE.ordinal) != 0,
        createdAt = getLong(EntryColumn.CREATED_AT.ordinal),
        updatedAt = getLong(EntryColumn.UPDATED_AT.ordinal),
        deletedAt = long(EntryColumn.DELETED_AT.ordinal),
        legacyId = int(EntryColumn.LEGACY_ID.ordinal),
        legacyCreateDate = text(EntryColumn.LEGACY_CREATE_DATE.ordinal),
        legacyLocation = text(EntryColumn.LEGACY_LOCATION.ordinal)
    )

    private enum class MediaColumn(val sql: String) {
        ID("id"),
        ENTRY_ID("entry_id"),
        SORT_ORDER("sort_order"),
        STATUS("status"),
        FILE_NAME("file_name"),
        SHA256("sha256"),
        WIDTH("width"),
        HEIGHT("height"),
        BYTE_SIZE("byte_size"),
        LEGACY_PATH("legacy_path"),
        CREATED_AT("created_at")
    }

    private val MEDIA_COLUMNS = "SELECT ${MediaColumn.entries.joinToString { it.sql }} FROM media"

    private enum class EntryColumn(val sql: String) {
        ID("id"),
        DATE("date"),
        TIME("time"),
        BODY_HTML("body_html"),
        PLAIN_TEXT("plain_text"),
        MOOD("mood"),
        WEATHER("weather"),
        PLACE_NAME("place_name"),
        IS_FAVORITE("is_favorite"),
        CREATED_AT("created_at"),
        UPDATED_AT("updated_at"),
        DELETED_AT("deleted_at"),
        LEGACY_ID("legacy_id"),
        LEGACY_CREATE_DATE("legacy_create_date"),
        LEGACY_LOCATION("legacy_location")
    }

    private val ENTRY_COLUMNS = "SELECT ${EntryColumn.entries.joinToString { it.sql }} FROM entry"

    // SQLITE_OPEN_READONLY
    private const val READ_ONLY = 0x00000001
}
