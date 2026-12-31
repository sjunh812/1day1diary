package org.sjhstudio.diary.core.database

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather

// 번들 드라이버 메모리 DB로 표의 제약과 색인을 봄
// Android 호스트와 iOS 시뮬레이터에서 같은 시험 실행
class DiaryDatabaseTest {
    private lateinit var db: DiaryDatabase

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(DiaryDatabaseConstructor::initialize).configured().build()
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun entry_round_trips_through_the_table() = runTest {
        val entry = entry("e1", legacyId = 7).copy(mood = Mood.GOOD, weather = Weather.RAIN, placeName = "집")
        db.entryDao().insertAll(listOf(entry.asEntity()))

        assertEquals(entry, db.entryDao().get("e1")?.asModel())
    }

    /** 디스크까지 내리는 것은 그 트랜잭션뿐. 실패해도 평소 설정으로 돌아옴 */
    @Test
    fun a_durable_transaction_reaches_the_disk_and_restores_the_usual_mode() = runTest {
        suspend fun pragma(name: String) = db.useWriterConnection { connection ->
            connection.usePrepared("PRAGMA $name") {
                it.step()
                it.getLong(0)
            }
        }

        // 애플 기기는 fullfsync까지 켜야 전원이 끊겨도 남음
        suspend fun modes() = listOf(pragma("synchronous"), pragma("fullfsync"))
        db.useWriterConnection { it.executeSQL("PRAGMA synchronous = NORMAL") }
        val normal = modes()

        val inside =
            db.withDurableTransaction {
                db.entryDao().insertAll(listOf(entry("e1").asEntity()))
                modes()
            }
        assertFailsWith<IllegalStateException> {
            db.withDurableTransaction {
                db.entryDao().insertAll(listOf(entry("e2").asEntity()))
                error("넣다 멈춤")
            }
        }

        assertEquals(listOf(2L, 1L), inside)
        assertEquals(normal, modes())
        assertEquals(listOf("e1"), listOf("e1", "e2").filter { db.entryDao().get(it) != null })
    }

    @Test
    fun deleting_an_entry_deletes_its_media_rows() = runTest {
        db.entryDao().insertAll(listOf(entry("e1").asEntity(), entry("e2").asEntity()))
        db.mediaDao().insertAll(
            listOf(media("m1", "e1", 0), media("m2", "e1", 1), media("m3", "e2", 0)).map { it.asEntity() }
        )

        db.entryDao().deletePermanently("e1")

        assertEquals(emptyList(), db.mediaDao().forEntry("e1"))
        assertEquals(1, db.mediaDao().count())
    }

    @Test
    fun sort_order_is_unique_within_an_entry() = runTest {
        db.entryDao().insertAll(listOf(entry("e1").asEntity(), entry("e2").asEntity()))
        db.mediaDao().insertAll(listOf(media("m1", "e1", 0).asEntity(), media("m2", "e2", 0).asEntity()))

        assertFailsWith<SQLiteException> {
            db.mediaDao().insertAll(listOf(media("m3", "e1", 0).asEntity()))
        }
    }

    @Test
    fun legacy_id_is_unique_but_many_entries_can_have_none() = runTest {
        db.entryDao().insertAll(listOf(entry("e1", legacyId = 1), entry("e2"), entry("e3")).map { it.asEntity() })

        assertFailsWith<SQLiteException> {
            db.entryDao().insertAll(listOf(entry("e4", legacyId = 1).asEntity()))
        }
        assertEquals(3, db.entryDao().countAll())
    }

    @Test
    fun missing_media_keeps_its_row_without_file_columns() = runTest {
        db.entryDao().insertAll(listOf(entry("e1").asEntity()))
        val missing =
            media("m1", "e1", 0).copy(
                status = MediaStatus.MISSING,
                fileName = null,
                sha256 = null,
                width = null,
                height = null,
                byteSize = null,
                legacyPath = "/storage/emulated/0/Pictures/a.jpg"
            )
        db.mediaDao().insertAll(listOf(missing.asEntity()))

        val stored = db.mediaDao().forEntry("e1").single().asModel()
        assertEquals(MediaStatus.MISSING, stored.status)
        assertNull(stored.fileName)
        assertEquals("/storage/emulated/0/Pictures/a.jpg", stored.legacyPath)
    }

    @Test
    fun list_query_uses_the_list_index_without_sorting() = runTest {
        val plan =
            db.useReaderConnection { connection ->
                connection.usePrepared("EXPLAIN QUERY PLAN ${EntryDao.VISIBLE_ENTRIES}") { statement ->
                    buildList { while (statement.step()) add(statement.getText(3)) }
                }
            }.joinToString("\n")

        assertTrue("index_entry_list" in plan, plan)
        assertFalse("TEMP B-TREE" in plan, plan)
    }

    @Test
    fun export_span_is_first_and_last_visible_date() = runTest {
        val dao = db.entryDao()
        assertEquals(DateSpanRow(null, null), dao.spanBetween("2026-01-01", "2026-12-31"))
        dao.insertAll(
            listOf(
                entry("a", date = LocalDate(2026, 3, 1)).asEntity(),
                entry("b", date = LocalDate(2026, 5, 9)).asEntity(),
                entry("c", date = LocalDate(2026, 12, 1)).asEntity().copy(deletedAt = 3_000)
            )
        )
        assertEquals(DateSpanRow("2026-03-01", "2026-05-09"), dao.spanBetween("2026-01-01", "2026-12-31"))
    }

    @Test
    fun export_range_reads_visible_entries_oldest_first_in_pages() = runTest {
        val entries = listOf(
            entry("late", date = LocalDate(2026, 11, 30), time = LocalTime(9, 0)),
            entry("early", date = LocalDate(2026, 11, 1), time = LocalTime(22, 0)),
            entry("morning", date = LocalDate(2026, 11, 1), time = LocalTime(8, 0)),
            entry("trashed", date = LocalDate(2026, 11, 15)).copy(deletedAt = Instant.fromEpochMilliseconds(3_000)),
            entry("outside", date = LocalDate(2026, 12, 1))
        )
        db.entryDao().insertAll(entries.map { it.asEntity() })
        val dao = db.entryDao()

        assertEquals(3, dao.countBetween("2026-11-01", "2026-11-30").first())
        val first = dao.entriesAfter("2026-11-01", "2026-11-30", "", "", Long.MIN_VALUE, "", limit = 2)
        val last = first.last()
        val second = dao.entriesAfter("2026-11-01", "2026-11-30", last.date, last.time, last.createdAt, last.id, limit = 2)
        assertEquals(listOf(listOf("morning", "early"), listOf("late")), listOf(first, second).map { page -> page.map { it.id } })
    }

    @Test
    fun badge_rows_mark_highlights_legacy_and_photos_without_trash() = runTest {
        val highlighted = entry("e1", legacyId = 3).copy(bodyHtml = "<p><span style=\"background-color:#FFE58A\">밑줄</span></p>")
        val trashed = entry("e3")
        db.entryDao().insertAll(listOf(highlighted.asEntity(), entry("e2").asEntity(), trashed.asEntity()))
        db.mediaDao().insertAll(listOf(media("m1", "e1", 0), media("m2", "e1", 1)).map { it.asEntity() })
        db.entryDao().setDeletedAt("e3", deletedAt = 3_000, now = 3_000)

        val rows = db.entryDao().badgeRows().first().sortedBy { it.legacy }

        assertEquals(2, rows.size)
        assertEquals(listOf(false, true), rows.map { it.highlighted })
        assertEquals(listOf(false, true), rows.map { it.legacy })
        assertEquals(mapOf("e1" to 2), db.entryDao().photoCounts().first().associate { it.entryId to it.count })
    }

    private fun entry(id: String, legacyId: Int? = null, date: LocalDate = LocalDate(2026, 11, 1), time: LocalTime = LocalTime(21, 30)) =
        Entry(
            id = id,
            date = date,
            time = time,
            bodyHtml = "<p>오늘</p>",
            plainText = "오늘",
            mood = null,
            weather = null,
            placeName = null,
            isFavorite = false,
            createdAt = Instant.fromEpochMilliseconds(1_000),
            updatedAt = Instant.fromEpochMilliseconds(2_000),
            legacyId = legacyId
        )

    private fun media(id: String, entryId: String, sortOrder: Int) = Media(
        id = id,
        entryId = entryId,
        sortOrder = sortOrder,
        status = MediaStatus.NORMAL,
        fileName = "$id.jpg",
        sha256 = id,
        width = 100,
        height = 100,
        byteSize = 10,
        createdAt = Instant.fromEpochMilliseconds(1_000)
    )
}
