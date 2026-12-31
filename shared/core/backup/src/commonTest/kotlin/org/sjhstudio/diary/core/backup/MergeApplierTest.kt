package org.sjhstudio.diary.core.backup

import androidx.room3.Room
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DiaryDatabaseConstructor
import org.sjhstudio.diary.core.database.DraftEntity
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.SyncBaseEntity
import org.sjhstudio.diary.core.database.configured

class MergeApplierTest {
    private lateinit var db: DiaryDatabase
    private val fs = FakeFileSystem()
    private val mediaDir = "/media".toPath()
    private val now = Instant.parse("2026-11-05T00:00:00Z")
    private var ids = 0

    @BeforeTest
    fun open() {
        db = Room.inMemoryDatabaseBuilder(DiaryDatabaseConstructor::initialize).configured().build()
    }

    @AfterTest
    fun close() = db.close()

    /** 이 기기 사진 폴더에 파일을 둠 */
    private fun keep(name: String) {
        fs.createDirectories(mediaDir)
        fs.write(mediaDir / name) { writeUtf8(name) }
    }

    private fun applier() = MergeApplier(
        db,
        fs,
        mediaDir,
        object : Clock {
            override fun now() = this@MergeApplierTest.now
        }
    ) { "new-${ids++}" }

    private fun entry(id: String, updated: Long, body: String = id, deletedAt: Long? = null) =
        EntryEntity(id, "2026-10-31", "21:40", "<p>$body</p>", body, null, null, null, false, 1, updated, deletedAt, null, null, null)

    private fun media(id: String, entry: String, status: String = "normal") = MediaEntity(
        id, entry, 0, status,
        if (status ==
            "missing"
        ) {
            null
        } else {
            "$id.jpg"
        },
        if (status == "missing") null else id, 1, 1, 5, null, 1
    )

    private suspend fun merge(vararg backup: MergeEntry) = applier().let { it.apply(it.plan(backup.toList()), "drive") }

    /** 글과 분까지 같아도 초가 다르면 다른 일기. 다른 일기의 사진을 채우지 않음 */
    @Test
    fun a_different_entry_is_not_a_kept_copy() = runTest {
        val a = entry("a", 9, "같은 글").copy(legacyCreateDate = "2026-10-31 21:40:01")
        val b = a.copy(id = "b", legacyCreateDate = "2026-10-31 21:40:02")
        db.entryDao().insertAll(listOf(a, b))
        db.mediaDao().insertAll(listOf(lost("p", "a"), lost("q", "b")))

        merge(MergeEntry(a, listOf(found("p", "a"))))

        assertNull(db.mediaDao().forEntry("b").single().sha256)
    }

    /** 둘 다 남긴 뒤 원래 기기에서 옛 사진을 찾음 */
    @Test
    fun a_photo_found_later_fills_the_copy_that_was_kept() = runTest {
        db.entryDao().insertAll(listOf(entry("e", 8)))
        db.backupDao().setBase(listOf(SyncBaseEntity("e", 5)))
        val incoming = entry("e", 9, "B")
        assertEquals(1, merge(MergeEntry(incoming, listOf(lost("p", "e")))).keptBoth)
        val copy = db.backupDao().allMedia().single().entryId

        repeat(2) { merge(MergeEntry(incoming, listOf(found("p", "e")))) }

        assertEquals(2, db.entryDao().countAll())
        val photo = db.mediaDao().forEntry(copy).single()
        assertEquals("p", photo.sha256)
        assertEquals("pending", photo.status)
    }

    /** 둘 다 남긴 뒤 이 기기에서 백업하면 기준값이 오름. 그 뒤에 찾은 사진도 사본에 채움 */
    @Test
    fun a_photo_found_after_a_backup_fills_the_copy_too() = runTest {
        db.entryDao().insertAll(listOf(entry("e", 10)))
        db.backupDao().setBase(listOf(SyncBaseEntity("e", 5)))
        val incoming = entry("e", 9, "B")
        assertEquals(1, merge(MergeEntry(incoming, listOf(lost("p", "e")))).keptBoth)
        val copy = db.backupDao().allMedia().single().entryId
        db.backupDao().setBase(listOf(SyncBaseEntity("e", 10)))

        merge(MergeEntry(incoming, listOf(found("p", "e"))))

        assertEquals("p", db.mediaDao().forEntry(copy).single().sha256)
    }

    @Test
    fun local_entries_are_never_deleted_and_new_ones_arrive() = runTest {
        db.entryDao().insertAll(listOf(entry("mine", 1)))

        val counts = merge(MergeEntry(entry("theirs", 2), listOf(media("p", "theirs"))))

        assertEquals(1, counts.added)
        assertEquals(setOf("mine", "theirs"), db.backupDao().allEntries().map { it.id }.toSet())
        assertEquals(2, db.backupDao().bases().single().baseUpdatedAt)
    }

    @Test
    fun photos_wait_unless_the_file_is_here() = runTest {
        keep("here.jpg")

        merge(
            MergeEntry(entry("a", 2), listOf(media("here", "a"))),
            MergeEntry(entry("b", 2), listOf(media("away", "b"))),
            MergeEntry(entry("c", 2), listOf(media("gone", "c", "missing")))
        )

        val status = db.backupDao().allMedia().associate { it.id to it.status }
        assertEquals(mapOf("here" to "normal", "away" to "pending", "gone" to "missing"), status)
    }

    @Test
    fun both_changed_keeps_both_and_marks_them() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))

        val counts = merge(MergeEntry(entry("a", 9, "백업"), listOf(media("p", "a"))))

        assertEquals(1, counts.keptBoth)
        val all = db.backupDao().allEntries().associateBy { it.plainText }
        assertEquals("a", all.getValue("기기").id)
        assertEquals(all.getValue("백업").id, db.backupDao().allMedia().single().entryId)
        assertEquals(5, db.backupDao().bases().first { it.entryId == "a" }.baseUpdatedAt)
    }

    @Test
    fun replace_swaps_photo_rows() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 5)))
        db.mediaDao().insertAll(listOf(media("old", "a")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))

        merge(MergeEntry(entry("a", 9, "새 글"), listOf(media("new", "a"))))

        assertEquals("새 글", assertNotNull(db.entryDao().get("a")).plainText)
        assertEquals(listOf("new"), db.backupDao().allMedia().map { it.id })
    }

    /** 이전 때 찾을 수 없어 옛 경로만 남은 사진 */
    private fun lost(id: String, entry: String) = media(id, entry, "missing").copy(legacyPath = "/old/a.jpg")

    private fun found(id: String, entry: String) = media(id, entry).copy(legacyPath = "/old/a.jpg")

    @Test
    fun a_lost_photo_is_filled_from_the_backup() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 5)))
        db.mediaDao().insertAll(listOf(lost("here", "a")))

        merge(MergeEntry(entry("a", 5), listOf(found("theirs", "a"))))

        assertEquals("a", db.backupDao().allEntries().single().id)
        val photo = db.backupDao().allMedia().single()
        assertEquals(listOf("here", "pending", "theirs.jpg", "theirs"), listOf(photo.id, photo.status, photo.fileName, photo.sha256))
    }

    @Test
    fun a_photo_found_after_the_backup_stays() = runTest {
        keep("here.jpg")
        db.entryDao().insertAll(listOf(entry("a", 5)))
        db.mediaDao().insertAll(listOf(found("here", "a")))

        merge(MergeEntry(entry("a", 5), listOf(lost("theirs", "a"))))
        assertEquals("normal", db.backupDao().allMedia().single().status)

        // 백업의 일기가 더 새것이어도 찾은 사진은 그대로
        merge(MergeEntry(entry("a", 9, "새 글"), listOf(lost("theirs", "a"))))
        assertEquals("새 글", db.backupDao().allEntries().single().plainText)
        val photo = db.backupDao().allMedia().single()
        assertEquals(listOf("normal", "here.jpg", "here"), listOf(photo.status, photo.fileName, photo.sha256))
    }

    @Test
    fun an_open_draft_gets_the_filled_photo_too() = runTest {
        keep("theirs.jpg")
        db.entryDao().insertAll(listOf(entry("a", 5)))
        db.mediaDao().insertAll(listOf(lost("here", "a")))
        db.draftDao().upsert(DraftEntity("a", "2026-10-31", "21:40", "<p>a</p>", null, null, null, false, false, 1))

        merge(MergeEntry(entry("a", 5), listOf(found("theirs", "a"))))

        assertEquals("theirs.jpg", db.draftDao().media("a").single().fileName)
    }

    @Test
    fun a_merge_that_changes_an_entry_marks_its_left_draft() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 5), entry("b", 5)))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5), SyncBaseEntity("b", 5)))
        val at = now.toEpochMilliseconds()
        listOf("a", "b").forEach {
            db.draftDao().upsert(DraftEntity(it, "2026-11-01", "21:00", "<p>$it</p>", null, null, null, false, false, at))
        }

        merge(MergeEntry(entry("a", 9, "새 글"), emptyList()), MergeEntry(entry("b", 5), emptyList()))

        assertTrue(assertNotNull(db.draftDao().get("a")).entryChanged)
        assertFalse(assertNotNull(db.draftDao().get("b")).entryChanged)
    }

    @Test
    fun nearly_expired_trash_gets_seven_days() = runTest {
        val almost = now.toEpochMilliseconds() - 29L * 24 * 3600 * 1000 - 3600 * 1000

        merge(MergeEntry(entry("a", 2, deletedAt = almost), emptyList()))

        val left = assertNotNull(db.entryDao().get("a")?.deletedAt) + 30L * 24 * 3600 * 1000 - now.toEpochMilliseconds()
        assertEquals(7L * 24 * 3600 * 1000, left)
    }

    @Test
    fun keeping_both_twice_leaves_one_copy() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))
        val backup = MergeEntry(entry("a", 9, "백업"), listOf(media("p", "a")))

        merge(backup)
        val second = merge(backup)
        val third = merge(backup)

        assertEquals(0, second.keptBoth + third.keptBoth)
        assertEquals(2, db.backupDao().allEntries().size)
        assertEquals(1, db.backupDao().allMedia().size)
    }

    @Test
    fun the_same_time_with_different_text_twice_leaves_one_copy() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        val backup = MergeEntry(entry("a", 8, "백업"), emptyList())

        assertEquals(1, merge(backup).keptBoth)
        assertEquals(0, merge(backup).keptBoth)

        assertEquals(setOf("기기", "백업"), db.backupDao().allEntries().map { it.plainText }.toSet())
    }

    @Test
    fun a_copy_edited_after_keeping_both_is_not_mistaken_for_the_backup() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))
        val backup = MergeEntry(entry("a", 9, "백업"), emptyList())
        merge(backup)
        val copy = db.backupDao().allEntries().first { it.id != "a" }
        db.entryDao().update(copy.copy(updatedAt = 12, bodyHtml = "<p>고친 사본</p>", plainText = "고친 사본"))

        merge(backup)

        assertEquals(setOf("기기", "고친 사본", "백업"), db.backupDao().allEntries().map { it.plainText }.toSet())
    }

    @Test
    fun an_identical_text_in_another_entry_with_another_time_is_not_a_copy() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기"), entry("other", 3, "백업")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))

        assertEquals(1, merge(MergeEntry(entry("a", 9, "백업"), emptyList())).keptBoth)
    }

    @Test
    fun an_old_trashed_entry_restored_twice_stays_one_entry() = runTest {
        val backup = MergeEntry(entry("a", 2, deletedAt = 1), emptyList())

        merge(backup)
        val first = assertNotNull(db.entryDao().get("a")?.deletedAt)
        val second = merge(backup)

        assertEquals(0, second.keptBoth)
        assertEquals(1, db.backupDao().allEntries().size)
        assertEquals(first, db.entryDao().get("a")?.deletedAt)
    }

    @Test
    fun trash_with_exactly_one_day_left_keeps_its_date() = runTest {
        val deleted = now.toEpochMilliseconds() - 29L * DAY

        merge(MergeEntry(entry("a", 2, deletedAt = deleted), emptyList()))

        assertEquals(deleted, db.entryDao().get("a")?.deletedAt)
    }

    @Test
    fun trash_a_moment_short_of_one_day_gets_seven_days() = runTest {
        val deleted = now.toEpochMilliseconds() - 29L * DAY - 1

        merge(MergeEntry(entry("a", 2, deletedAt = deleted), emptyList()))

        assertEquals(now.toEpochMilliseconds() - 23L * DAY, db.entryDao().get("a")?.deletedAt)
    }

    @Test
    fun a_kept_copy_in_the_trash_gets_the_same_grace() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))

        merge(MergeEntry(entry("a", 9, "백업", deletedAt = 1), emptyList()))

        val copy = db.backupDao().allEntries().first { it.id != "a" }
        assertEquals(now.toEpochMilliseconds() - 23L * DAY, copy.deletedAt)
    }

    @Test
    fun the_kept_copy_points_at_the_same_photo_file_with_its_own_row() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 8, "기기")))
        db.mediaDao().insertAll(listOf(media("p", "a")))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))
        keep("p.jpg")

        merge(MergeEntry(entry("a", 9, "백업"), listOf(media("p", "a"))))

        val rows = db.backupDao().allMedia()
        assertEquals(2, rows.size)
        assertEquals(setOf("p.jpg"), rows.map { it.fileName }.toSet())
        assertEquals(setOf("normal"), rows.map { it.status }.toSet())
    }

    @Test
    fun a_replace_drops_the_old_rows_when_the_backup_has_no_photos() = runTest {
        db.entryDao().insertAll(listOf(entry("a", 5)))
        db.mediaDao().insertAll(listOf(media("old", "a"), media("old2", "a").copy(sortOrder = 1)))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 5)))

        merge(MergeEntry(entry("a", 9), emptyList()))

        assertEquals(emptyList(), db.backupDao().allMedia())
    }

    private companion object {
        const val DAY = 24L * 3600 * 1000
    }

    // 미리보기 숫자는 홈에 보이는 변화만. 홈의 일기가 휴지통으로 가는 수정은 세고, 휴지통끼리는 세지 않음
    @Test
    fun counts_show_only_changes_on_home() {
        val shown = MergeEntry(entry("a", 5), emptyList())
        val trashed = MergeEntry(entry("a", 9, deletedAt = 9), emptyList())
        val trashedOld = MergeEntry(entry("a", 5, deletedAt = 5), emptyList())
        fun replaces(incoming: MergeEntry, local: MergeEntry) =
            MergePlan(listOf(incoming to MergeAction.REPLACE), mapOf("a" to local)).count(MergeAction.REPLACE)

        assertEquals(1, replaces(trashed, shown))
        assertEquals(1, replaces(shown, trashedOld))
        assertEquals(0, replaces(trashed, trashedOld))
        assertEquals(0, MergePlan(listOf(trashed to MergeAction.ADD), emptyMap()).count(MergeAction.ADD))
    }

    /** 휴지통 안에서만 달라지는 일기도 합치면 바뀌는 것으로 셈. 홈 숫자와는 따로 */
    @Test
    fun trash_only_changes_count_on_their_own() {
        val trashed = MergeEntry(entry("a", 9, deletedAt = 9), emptyList())
        val trashedOld = MergeEntry(entry("a", 5, deletedAt = 5), emptyList())
        val shown = MergeEntry(entry("a", 5), emptyList())

        assertEquals(1, MergePlan(listOf(trashed to MergeAction.ADD), emptyMap()).toTrash())
        assertEquals(1, MergePlan(listOf(trashed to MergeAction.REPLACE), mapOf("a" to trashedOld)).toTrash())
        assertEquals(0, MergePlan(listOf(trashed to MergeAction.REPLACE), mapOf("a" to shown)).toTrash())
        assertEquals(0, MergePlan(listOf(trashed to MergeAction.KEEP), mapOf("a" to trashed)).toTrash())
    }
}
