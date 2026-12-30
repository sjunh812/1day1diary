package org.sjhstudio.diary.core.data.diary

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.database.DraftEntity
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.database.asModel
import org.sjhstudio.diary.core.model.AddPhotosResult
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.DraftPhoto
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.PhotoLimit
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.testing.TestClock

// 임시 저장과 사진
// 일기를 잃지 않는지 봄(헌법 I)
class DraftRepositoryTest {
    private val db = memoryDatabase()
    private val files = FakeFileSystem()
    private val clock = TestClock(T0)
    private var limit = PhotoLimit.FREE
    private val repository = DefaultDraftRepository(db, photoStore(files), clock) { limit }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun image(text: String) = bytesImage { text.encodeToByteArray() }

    /** 하루 지난 사진을 다시 고르면 고친 시각이 새로워져, 쓰지 않는 사진 정리가 방금 고른 사진을 지우지 않음 */
    @Test
    fun picking_an_old_photo_again_refreshes_its_time() = runTest {
        var now = Instant.parse("2026-11-01T00:00:00Z")
        val fs = FakeFileSystem(
            clock = object : Clock {
                override fun now(): Instant = now
            }
        )
        val store = photoStore(fs)
        val first = store.store(bytesImage { byteArrayOf(1, 2, 3) })!!

        now += 2.days
        val again = store.store(bytesImage { byteArrayOf(1, 2, 3) })!!

        assertEquals(first.fileName, again.fileName)
        assertEquals(now.toEpochMilliseconds(), fs.metadata(MEDIA_DIR / again.fileName).lastModifiedAtMillis)
    }

    @Test
    fun a_saved_draft_comes_back_after_reopening() = runTest {
        repository.save(newDraft("<p>쓰던 글</p>", Mood.GOOD))

        val reopened = DefaultDraftRepository(db, photoStore(files), clock)

        assertEquals("<p>쓰던 글</p>", reopened.draft(DraftKey.New()).first()?.bodyHtml)
    }

    @Test
    fun commit_writes_entry_and_photos_and_removes_the_draft() = runTest {
        repository.save(newDraft("<p><strong>굵게</strong> 글</p>"))
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b")))

        val id = repository.commit(DraftKey.New())

        val entry = assertNotNull(db.entryDao().get(id))
        assertEquals("<p><b>굵게</b> 글</p>", entry.bodyHtml)
        assertEquals("굵게 글", entry.plainText)
        assertEquals(listOf(0, 1), db.mediaDao().forEntry(id).map { it.sortOrder })
        assertNull(repository.draft(DraftKey.New()).first())
    }

    @Test
    fun a_body_of_only_spaces_and_blank_lines_is_saved_empty() = runTest {
        repository.save(newDraft("<p>&#32;&#32;<br><br></p>", Mood.GOOD))

        val entry = assertNotNull(db.entryDao().get(repository.commit(DraftKey.New())))

        assertEquals("", entry.bodyHtml)
        assertEquals("", entry.plainText)
    }

    @Test
    fun a_mood_with_only_list_marks_has_no_text() = runTest {
        repository.save(newDraft("<ul><li></li><li></li></ul>", Mood.GOOD))

        val entry = assertNotNull(db.entryDao().get(repository.commit(DraftKey.New())))

        assertEquals("", entry.bodyHtml)
        assertEquals("", entry.plainText)
    }

    @Test
    fun failed_commit_keeps_the_draft_and_writes_nothing() = runTest {
        repository.save(newDraft())
        val draft = assertNotNull(db.draftDao().get(DraftKey.New().value))
        val row = entry("e1").asEntity()
        // 같은 순서 번호 두 줄로 사진 쓰기를 실패시킴
        val photos = listOf(photo("p1", "e1", 0).asEntity(), photo("p2", "e1", 0).asEntity())

        assertFailsWith<SQLiteException> { db.draftDao().commit(draft.key, row, photos, db.entryDao(), db.mediaDao()) }

        assertNull(db.entryDao().get("e1"))
        assertEquals(draft, db.draftDao().get(DraftKey.New().value))
    }

    @Test
    fun commit_without_a_draft_fails_and_writes_nothing() = runTest {
        assertFailsWith<IllegalArgumentException> { repository.commit(DraftKey.New()) }
        assertEquals(0, db.entryDao().countAll())
    }

    @Test
    fun editing_keeps_missing_photos_and_legacy_fields() = runTest {
        db.seed(entry("e1").copy(legacyId = 7, legacyCreateDate = "2020-01-01"))
        db.seedPhotos(
            photo("p1", "e1", 0, legacyPath = "/old/p1.jpg"),
            photo("gone", "e1", 1, MediaStatus.MISSING, legacyPath = "/old/gone.jpg")
        )
        val draft = assertNotNull(repository.openEdit("e1")).draft
        assertEquals(1, draft.photos.size)

        clock.advance(1.hours)
        repository.save(draft.copy(bodyHtml = "<p>고침</p>"))
        repository.commit(DraftKey.Edit("e1"))

        val saved = assertNotNull(db.entryDao().get("e1")).asModel()
        assertEquals(7, saved.legacyId)
        assertEquals(T0, saved.createdAt)
        assertEquals(T0 + 1.hours, saved.updatedAt)
        val rows = db.mediaDao().forEntry("e1")
        assertEquals(listOf("p1", "gone"), rows.map { it.id })
        assertEquals("/old/p1.jpg", rows[0].legacyPath)
        assertEquals(MediaStatus.MISSING.id, rows[1].status)
    }

    // 저장본은 연 순간의 사진만 담음. 뒤에 도착한 사진을 뺀 사진으로 보면 일기에서 사라짐
    @Test
    fun a_photo_that_arrives_while_editing_stays_on_the_entry() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(
            photo("p1", "e1", 0),
            photo("late", "e1", 1).copy(status = MediaStatus.PENDING)
        )
        val draft = assertNotNull(repository.openEdit("e1")).draft
        assertEquals(1, draft.photos.size)

        db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
        db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        repository.save(draft.copy(bodyHtml = "<p>고침</p>"))
        repository.commit(DraftKey.Edit("e1"))

        val rows = db.mediaDao().forEntry("e1")
        assertEquals(listOf("p1", "late"), rows.map { it.id })
        assertTrue(rows.all { it.status == MediaStatus.NORMAL.id })
    }

    /** 고치던 글을 남겨 둔 사이에 복원이 일기를 바꾼 상황을 만듦 */
    private suspend fun leftDraftThenRestore(id: String, merged: String = "합쳐 온 글"): org.sjhstudio.diary.core.model.Draft {
        val draft = assertNotNull(repository.openEdit(id)).draft
        db.entryDao().update(entry(id, text = merged).asEntity())
        db.draftDao().markEntryChanged(id)
        return draft
    }

    @Test
    fun saving_a_left_draft_after_restore_keeps_both_versions() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("p1", "e1", 0))
        val draft = leftDraftThenRestore("e1")
        repository.save(draft.copy(bodyHtml = "<p>남겨 둔 글</p>"))

        clock.advance(1.hours)
        val saved = repository.commit(DraftKey.Edit("e1"))

        assertTrue(saved != "e1")
        assertEquals("합쳐 온 글", assertNotNull(db.entryDao().get("e1")).plainText)
        assertEquals("남겨 둔 글", assertNotNull(db.entryDao().get(saved)).plainText)
        assertEquals(listOf("p1"), db.mediaDao().forEntry("e1").map { it.id })
        assertEquals(1, db.mediaDao().forEntry(saved).size)
        assertEquals(setOf("e1", saved), db.backupDao().allMarks().map { it.entryId }.toSet())
        assertNull(db.draftDao().get("e1"))
    }

    @Test
    fun a_left_draft_that_matches_the_restored_entry_adds_no_copy() = runTest {
        db.seed(entry("e1"))
        val draft = leftDraftThenRestore("e1")
        repository.save(draft.copy(bodyHtml = "<p>합쳐 온 글</p>"))

        assertEquals("e1", repository.commit(DraftKey.Edit("e1")))

        assertEquals(1, db.entryDao().countAll())
    }

    @Test
    fun autosave_does_not_forget_the_restore_mark() = runTest {
        db.seed(entry("e1"))
        val draft = leftDraftThenRestore("e1")

        repository.save(draft.copy(bodyHtml = "<p>이어 쓴 글</p>"))

        assertTrue(assertNotNull(repository.openEdit("e1")).entryChanged)
    }

    @Test
    fun a_draft_whose_entry_is_gone_is_saved_as_a_new_entry() = runTest {
        db.seed(entry("e1"))
        val draft = assertNotNull(repository.openEdit("e1")).draft
        repository.save(draft.copy(bodyHtml = "<p>남겨 둔 글</p>"))
        db.backupDao().clearEntries()
        db.draftDao().markAllEntriesChanged()

        val recovered = assertNotNull(repository.latestNew())
        assertEquals(DraftKey.Edit("e1"), recovered.key)
        val saved = repository.commit(recovered.key)

        assertEquals("남겨 둔 글", assertNotNull(db.entryDao().get(saved)).plainText)
    }

    @Test
    fun a_star_given_while_a_draft_waits_stays_after_saving() = runTest {
        db.seed(entry("e1"))
        val draft = assertNotNull(repository.openEdit("e1")).draft
        repository.save(draft.copy(bodyHtml = "<p>남겨 둔 글</p>"))
        db.entryDao().toggleFavorite("e1", T0.toEpochMilliseconds())

        repository.commit(DraftKey.Edit("e1"))

        assertTrue(assertNotNull(db.entryDao().get("e1")).isFavorite)
    }

    @Test
    fun a_check_ticked_while_a_draft_waits_is_not_lost() = runTest {
        db.seed(entry("e1").copy(bodyHtml = "<p>${Checklist.OPEN} 우유</p>"))
        val entries = DefaultEntryRepository(db, MEDIA_DIR, clock)
        val draft = assertNotNull(repository.openEdit("e1")).draft
        repository.save(draft.copy(bodyHtml = "<p>${Checklist.OPEN} 우유 사기</p>"))

        entries.toggleCheck("e1", 0)

        assertTrue(assertNotNull(repository.openEdit("e1")).entryChanged)
        assertTrue(repository.commit(DraftKey.Edit("e1")) != "e1")
    }

    @Test
    fun a_draft_only_matches_an_unchanged_entry() = runTest {
        db.seed(entry("e1"))
        val draft = assertNotNull(repository.openEdit("e1")).draft
        assertTrue(repository.matchesEntry(DraftKey.Edit("e1")))

        repository.save(draft.copy(bodyHtml = "<p>고침</p>"))

        assertFalse(repository.matchesEntry(DraftKey.Edit("e1")))
    }

    @Test
    fun saving_without_changes_keeps_updated_time_and_legacy_text() = runTest {
        // 레거시 본문처럼 태그와 글이 어긋나도 고치지 않으면 그대로 둠
        db.seed(entry("e1").copy(plainText = "원문  두 칸"))
        repository.openEdit("e1")

        clock.advance(1.hours)
        repository.commit(DraftKey.Edit("e1"))

        val saved = assertNotNull(db.entryDao().get("e1")).asModel()
        assertEquals(T0, saved.updatedAt)
        assertEquals("원문  두 칸", saved.plainText)
    }

    @Test
    fun opening_an_edit_says_whether_a_draft_was_left() = runTest {
        db.seed(entry("e1"))
        val draft = assertNotNull(repository.openEdit("e1")).also { assertFalse(it.resumed) }.draft

        repository.save(draft.copy(bodyHtml = "<p>고치던 글</p>"))

        assertTrue(assertNotNull(repository.openEdit("e1")).resumed)
    }

    /** 수정 화면을 열어만 두고 앱이 꺼지면 손대지 않은 저장본이 남음 */
    @Test
    fun an_untouched_draft_is_not_a_resumed_edit() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("p1", "e1", 0))
        repository.openEdit("e1")

        assertFalse(assertNotNull(repository.openEdit("e1")).resumed)
    }

    @Test
    fun new_and_edit_drafts_are_kept_apart() = runTest {
        db.seed(entry("e1"))
        repository.save(newDraft("<p>새 글</p>"))
        repository.openEdit("e1")

        assertEquals("<p>새 글</p>", repository.draft(DraftKey.New()).first()?.bodyHtml)
        assertEquals("<p>글 e1</p>", repository.draft(DraftKey.Edit("e1")).first()?.bodyHtml)
    }

    @Test
    fun a_second_new_draft_keeps_the_first_until_it_is_discarded() = runTest {
        repository.save(newDraft("<p>쓰던 글</p>"))
        clock.advance(1.hours)
        val second = DraftKey.New("new-2")
        repository.save(newDraft("<p>새 글</p>").copy(key = second, updatedAt = clock.now()))

        assertEquals(second, repository.latestNew()?.key)
        repository.commit(second)

        assertEquals("<p>쓰던 글</p>", repository.latestNew()?.bodyHtml)
    }

    /** 글을 다 지운 채 앱이 꺼지거나 목록 버튼만 누르면 내용 없는 저장본이 남을 수 있음 */
    @Test
    fun an_empty_draft_does_not_hide_the_one_being_written() = runTest {
        repository.save(newDraft("<p>쓰던 글</p>"))
        listOf("<ul><li></li></ul>", "").forEachIndexed { index, body ->
            clock.advance(1.hours)
            repository.save(newDraft(body).copy(key = DraftKey.New("new-$index"), updatedAt = clock.now()))
        }

        assertEquals("<p>쓰던 글</p>", repository.latestNew()?.bodyHtml)
        repository.discard(DraftKey.New())

        assertNull(repository.latestNew())
    }

    @Test
    fun a_blank_draft_does_not_hide_a_photo_or_mood_without_text() = runTest {
        repository.save(newDraft("", Mood.GOOD))
        clock.advance(1.hours)
        val photo = DraftKey.New("new-photo")
        repository.save(newDraft("").copy(key = photo, updatedAt = clock.now()))
        repository.addPhotos(photo, listOf(image("a")))
        clock.advance(1.hours)
        val blank = DraftKey.New("new-blank")
        repository.save(newDraft("").copy(key = blank, updatedAt = clock.now()))

        val resumed = assertNotNull(repository.latestNew())
        assertEquals(photo, resumed.key)
        assertEquals(repository.draft(photo).first()?.photos?.single(), resumed.photos.single())

        repository.discard(photo)
        assertEquals(Mood.GOOD, repository.latestNew()?.mood)
        assertNotNull(repository.draft(blank).first())
    }

    @Test
    fun saving_twice_keeps_the_photos() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a")))

        repository.save(newDraft("<p>더 씀</p>"))

        assertEquals(1, repository.draft(DraftKey.New()).first()?.photos?.size)
    }

    @Test
    fun trashed_entry_cannot_be_opened_for_editing() = runTest {
        db.seed(entry("e1", deletedAt = T0))

        assertNull(repository.openEdit("e1"))
    }

    @Test
    fun photos_can_be_reordered_and_removed() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c")))
        val before = assertNotNull(repository.draft(DraftKey.New()).first()).photos

        repository.reorderPhotos(DraftKey.New(), listOf(2, 0, 1))
        repository.removeAt(DraftKey.New(), 1)

        assertEquals(listOf(before[2], before[1]), repository.draft(DraftKey.New()).first()?.photos)
    }

    /** 뺀 사진은 되돌리면 원래 자리로 돌아오고, 파일은 그대로라 다시 쓸 수 있음 */
    @Test
    fun a_removed_photo_comes_back_in_place() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c")))
        val before = assertNotNull(repository.draft(DraftKey.New()).first()).photos

        val removed = assertNotNull(repository.removeAt(DraftKey.New(), 1))
        assertEquals(before[1], removed.photo)
        assertEquals(true, repository.restorePhoto(DraftKey.New(), removed))

        assertEquals(before, repository.draft(DraftKey.New()).first()?.photos)
        assertEquals(listOf(0, 1, 2), db.draftDao().media(DraftKey.New().value).map { it.sortOrder })
    }

    /**
     * 옛 앱에서 무료 한도보다 많이 넣은 일기도 뺀 사진을 되돌림
     * 되돌리기는 새 사진이 아니라 방금 뺀 사진이라 한도를 보지 않음
     */
    @Test
    fun a_removed_photo_comes_back_even_over_the_limit() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(*Array(PhotoLimit.FREE + 2) { photo("p$it", "e1", it, legacyPath = "/old/p$it.jpg") })
        repository.openEdit("e1")
        val key = DraftKey.Edit("e1")
        val before = assertNotNull(repository.draft(key).first()).photos

        val removed = assertNotNull(repository.removeAt(key, 3))
        assertEquals(true, repository.restorePhoto(key, removed))

        assertEquals(before, repository.draft(key).first()?.photos)
    }

    /** 이미 빠진 사진을 빼면 아무것도 돌려주지 않음 */
    @Test
    fun removing_a_missing_photo_returns_nothing() = runTest {
        repository.save(newDraft())
        assertEquals(null, repository.removePhoto(DraftKey.New(), "none.jpg", 3))
    }

    /** 화면이 앞 사진 빼기를 알기 전에 다음 사진을 빼도 고른 두 장이 빠짐 */
    @Test
    fun removing_two_photos_quickly_removes_the_two_chosen() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c")))
        val seen = assertNotNull(repository.draft(DraftKey.New()).first()).photos

        repository.removePhoto(DraftKey.New(), seen[0].fileName, 0)
        repository.removePhoto(DraftKey.New(), seen[1].fileName, 1)

        assertEquals(listOf(seen[2]), repository.draft(DraftKey.New()).first()?.photos)
    }

    /** 같은 사진이 두 줄이면 누른 자리에 가까운 줄을 뺌 */
    @Test
    fun removing_a_repeated_photo_takes_the_nearest_row() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("a")))
        val seen = assertNotNull(repository.draft(DraftKey.New()).first()).photos
        assertEquals(seen[0].fileName, seen[2].fileName)

        repository.removePhoto(DraftKey.New(), seen[2].fileName, 2)

        assertEquals(seen.take(2), repository.draft(DraftKey.New()).first()?.photos)
    }

    /** 앞선 더하기가 그림을 읽는 동안 다른 더하기가 끼어들어도 같은 순번을 쓰지 않음 */
    @Test
    fun adding_photos_at_the_same_time_keeps_every_photo() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a")))
        val reading = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slow = bytesImage {
            reading.complete(Unit)
            release.await()
            "slow".encodeToByteArray()
        }

        withContext(Dispatchers.Default) {
            val first = async { repository.addPhotos(DraftKey.New(), listOf(slow)) }
            reading.await()
            val second = async { repository.addPhotos(DraftKey.New(), listOf(image("b"))) }
            // 뒤의 더하기는 앞의 더하기가 끝날 때까지 기다려야 함
            withTimeoutOrNull(WAIT_MILLIS) { second.join() }
            release.complete(Unit)
            awaitAll(first, second)
        }

        assertEquals(listOf(0, 1, 2), db.draftDao().media(DraftKey.New().value).map { it.sortOrder })
    }

    /** 사진을 넣는 동안 앱이 꺼져도 그사이 쓴 글이 남음 */
    @Test
    fun text_is_saved_while_photos_are_being_added() = runTest {
        repository.save(newDraft("<p>앞</p>"))

        duringSlowAdd {
            repository.save(newDraft("<p>앞 뒤</p>"))
            assertEquals("<p>앞 뒤</p>", db.draftDao().get(DraftKey.New().value)?.bodyHtml)
        }

        val draft = assertNotNull(repository.draft(DraftKey.New()).first())
        assertEquals("<p>앞 뒤</p>", draft.bodyHtml)
        assertEquals(1, draft.photos.size)
    }

    /** 사진을 넣는 동안 앞 사진을 빼도 새 사진이 끝에 붙음 */
    @Test
    fun a_photo_can_be_removed_while_others_are_being_added() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b")))
        val (_, b) = assertNotNull(repository.draft(DraftKey.New()).first()).photos

        duringSlowAdd { repository.removeAt(DraftKey.New(), 0) }

        val media = db.draftDao().media(DraftKey.New().value)
        assertEquals(b.fileName, media.first().fileName)
        assertEquals(2, media.size)
    }

    /** 넣는 동안 되돌린 사진이 마지막 자리를 채우면 한도 안내로 끝남 */
    @Test
    fun undoing_a_removal_while_adding_stays_within_the_limit() = runTest {
        limit = 1
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a")))
        val removed = assertNotNull(repository.removeAt(DraftKey.New(), 0))

        val result = duringSlowAdd { assertTrue(repository.restorePhoto(DraftKey.New(), removed)) }

        assertEquals(AddPhotosResult.LimitReached(1, canUpgrade = true, added = 0), result)
        assertEquals(listOf(removed.photo.fileName), db.draftDao().media(DraftKey.New().value).map { it.fileName })
    }

    /** 넣는 동안 임시 저장본이 지워지면 줄을 남기지 않음 */
    @Test
    fun a_draft_discarded_while_adding_gets_no_photo() = runTest {
        repository.save(newDraft())

        val result = duringSlowAdd { repository.discard(DraftKey.New()) }

        assertEquals(AddPhotosResult.Added(0, failed = 1), result)
        assertEquals(emptyList(), db.draftDao().media(DraftKey.New().value))
    }

    /** 사진 한 장을 읽는 사이에 [block]을 함. [block]이 사진을 기다리면 실패 */
    private suspend fun duringSlowAdd(block: suspend () -> Unit): AddPhotosResult = withContext(Dispatchers.Default) {
        val reading = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slow = bytesImage {
            reading.complete(Unit)
            release.await()
            "slow".encodeToByteArray()
        }
        val adding = async { repository.addPhotos(DraftKey.New(), listOf(slow)) }
        reading.await()
        val done = withTimeoutOrNull(BLOCKED_MILLIS) { block() }
        release.complete(Unit)
        val result = adding.await()
        assertNotNull(done, "사진을 읽는 동안 막힘")
        result
    }

    /**
     * 사진을 지우는 사이에 만든 순서는 사진 수가 맞지 않음
     * 앱이 죽지 않고 그대로 둠
     */
    @Test
    fun a_stale_order_leaves_the_photos_as_they_are() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c")))
        val order = listOf(2, 0, 1)

        repository.removeAt(DraftKey.New(), 0)
        repository.reorderPhotos(DraftKey.New(), order)

        assertEquals(listOf(0, 1), db.draftDao().media(DraftKey.New().value).map { it.sortOrder })
    }

    /** 임시 저장본이 지워진 뒤 도착한 사진은 앱을 죽이지 않고 못 더한 것으로 처리 */
    @Test
    fun photos_for_a_discarded_draft_are_counted_as_failed() = runTest {
        repository.save(newDraft())
        repository.discard(DraftKey.New())

        assertEquals(AddPhotosResult.Added(0, failed = 1), repository.addPhotos(DraftKey.New(), listOf(image("a"))))
    }

    @Test
    fun two_commits_at_once_make_one_entry() = runTest {
        repeat(ROUNDS) { round ->
            repository.save(newDraft())
            withContext(Dispatchers.Default) {
                List(2) { async { runCatching { repository.commit(DraftKey.New()) } } }.awaitAll()
            }
            assertEquals(round + 1, db.entryDao().countAll())
        }
    }

    /**
     * 사진 줄이 빠진 임시 저장본이 남으면 저장할 때 사진이 사라짐
     * 줄을 넣다 실패하면 임시 저장본도 남기지 않음
     */
    @Test
    fun opening_an_edit_writes_the_draft_and_its_photos_together() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("p1", "e1", 0))
        db.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TEMP TRIGGER no_photos BEFORE INSERT ON draft_media BEGIN SELECT RAISE(ABORT, '시험'); END"
            ) { it.step() }
        }

        assertFailsWith<SQLiteException> { repository.openEdit("e1") }

        assertNull(db.draftDao().get("e1"))
    }

    @Test
    fun removing_a_photo_raises_the_edit_time() = runTest {
        val saved = commitAfter { repository.removeAt(DraftKey.Edit("e1"), 0) }

        assertEquals(T0 + 1.hours, saved)
    }

    @Test
    fun adding_a_photo_raises_the_edit_time() = runTest {
        val saved = commitAfter { repository.addPhotos(DraftKey.Edit("e1"), listOf(image("a"))) }

        assertEquals(T0 + 1.hours, saved)
    }

    @Test
    fun moving_a_photo_raises_the_edit_time() = runTest {
        val saved = commitAfter { repository.reorderPhotos(DraftKey.Edit("e1"), listOf(1, 0)) }

        assertEquals(T0 + 1.hours, saved)
    }

    /**
     * 찾을 수 없는 사진 줄은 임시 저장본에 없음
     * 이 줄 때문에 고친 것으로 치지 않음
     */
    @Test
    fun the_same_photos_keep_the_edit_time() = runTest {
        val saved = commitAfter(missing = true) {}

        assertEquals(T0, saved)
    }

    private suspend fun commitAfter(missing: Boolean = false, change: suspend () -> Unit): kotlin.time.Instant {
        db.seed(entry("e1"))
        db.seedPhotos(photo("p1", "e1", 0), photo("p2", "e1", 1))
        if (missing) db.seedPhotos(photo("gone", "e1", 2, MediaStatus.MISSING, legacyPath = "/old/gone.jpg"))
        repository.openEdit("e1")
        clock.advance(1.hours)
        change()
        repository.commit(DraftKey.Edit("e1"))
        return assertNotNull(db.entryDao().get("e1")).asModel().updatedAt
    }

    @Test
    fun discard_removes_only_that_draft() = runTest {
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a")))

        repository.discard(DraftKey.New())

        assertNull(repository.draft(DraftKey.New()).first())
        assertEquals(0, db.entryDao().countAll())
    }

    @Test
    fun save_rule_needs_text_photo_or_mood() {
        assertFalse(newDraft("<p>   </p>").canSave())
        assertFalse(newDraft("").canSave())
        assertTrue(newDraft("<p>글</p>").canSave())
        assertTrue(newDraft("", Mood.GOOD).canSave())
        // 목록 버튼만 누른 글
        assertFalse(newDraft("<ul><li></li></ul>").canSave())
        assertTrue(newDraft("<ul><li>글</li></ul>").canSave())
        // 직접 친 번호
        assertTrue(newDraft("<p>1. </p>").canSave())
    }

    @Test
    fun editing_text_keeps_the_positions_of_photos_that_are_still_missing() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(
            photo("pending", "e1", 0, MediaStatus.PENDING),
            photo("first", "e1", 1),
            photo("missing", "e1", 2, MediaStatus.MISSING),
            photo("second", "e1", 3)
        )
        val draft = assertNotNull(repository.openEdit("e1")).draft
        repository.save(draft.copy(bodyHtml = "<p>수정</p>"))
        repository.commit(DraftKey.Edit("e1"))

        assertEquals(listOf("pending", "first", "missing", "second"), db.mediaDao().forEntry("e1").map { it.id })
    }
}

class DraftPhotoOrderTest {
    private val db = memoryDatabase()
    private val repository = DefaultDraftRepository(db, photoStore(FakeFileSystem()), TestClock(T0))

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun removing_a_photo_does_not_move_a_pending_photo_after_the_next_one() = checkRemoval(arrives = false)

    @Test
    fun removing_a_photo_keeps_the_order_when_the_next_photo_arrives() = checkRemoval(arrives = true)

    /** 열어만 둔 사이 복원이 바꾼 일기. 고치지 않고 저장하면 복원한 그대로 둠 */
    @Test
    fun saving_an_untouched_draft_leaves_the_restored_photos_alone() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("a", "e1", 0), photo("b", "e1", 1))
        assertNotNull(repository.openEdit("e1"))
        val restored = listOf(photo("late", "e1", 0).copy(status = MediaStatus.PENDING), photo("a", "e1", 1), photo("b", "e1", 2))
        db.mediaDao().deleteForEntry("e1")
        db.seedPhotos(*restored.toTypedArray())
        db.draftDao().markEntryChanged("e1")

        repository.commit(DraftKey.Edit("e1"))

        assertEquals(listOf("late", "a", "b"), db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun changing_photos_counts_as_the_last_edit() = runTest {
        val key = DraftKey.New("new-1")
        val clock = TestClock(T0)
        val repository = DefaultDraftRepository(db, photoStore(FakeFileSystem()), clock)
        db.draftDao().upsert(DraftEntity(key.value, "2026-11-01", "09:00", "<p>글</p>", null, null, null, false, false, 0))
        db.draftDao().insertMedia(listOf("a", "b").mapIndexed { i, name -> DraftMediaEntity(key.value, "$name.jpg", name, 1, 1, 1, i) })
        val changes = listOf<suspend () -> Unit>(
            { repository.reorderPhotos(key, listOf(1, 0)) },
            { repository.removePhoto(key, "a.jpg", 1) },
            { repository.restorePhoto(key, RemovedPhoto(DraftPhoto("a.jpg", "a", 1, 1, 1), 1, 2)) }
        )
        for (change in changes) {
            clock.advance(60.seconds)
            change()
            assertEquals(clock.now().toEpochMilliseconds(), db.draftDao().get(key.value)?.updatedAt)
        }
    }

    private fun checkRemoval(arrives: Boolean) = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("first", "e1", 0), photo("late", "e1", 1).copy(status = MediaStatus.PENDING), photo("last", "e1", 2))
        val draft = assertNotNull(repository.openEdit("e1")).draft
        assertNotNull(repository.removePhoto(DraftKey.Edit("e1"), "first.jpg", 0))
        if (arrives) {
            db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
            db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        }
        repository.save(draft.copy(bodyHtml = "<p>수정</p>"))
        repository.commit(DraftKey.Edit("e1"))

        assertEquals(listOf("late", "last"), db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun removing_the_first_of_two_copies_keeps_the_second_after_the_missing_photo() = checkCopies(arrives = false)

    @Test
    fun the_missing_photo_arrives_before_the_remaining_copy() = checkCopies(arrives = true)

    private fun checkCopies(arrives: Boolean) = runTest {
        db.seed(entry("e1"))
        val first = photo("first", "e1", 0)
        db.seedPhotos(
            first,
            photo("late", "e1", 1).copy(status = MediaStatus.PENDING),
            first.copy(id = "last", sortOrder = 2, legacyPath = "/old/last.jpg")
        )
        val draft = assertNotNull(repository.openEdit("e1")).draft
        assertNotNull(repository.removePhoto(DraftKey.Edit("e1"), "first.jpg", 0))
        if (arrives) {
            db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
            db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        }
        repository.save(draft.copy(bodyHtml = "<p>수정</p>"))
        repository.commit(DraftKey.Edit("e1"))

        val saved = db.mediaDao().forEntry("e1")
        assertEquals(listOf("late", "first"), saved.map { it.sha256 })
        assertEquals("last", saved.last().id)
        assertEquals("/old/last.jpg", saved.last().legacyPath)
    }

    @Test
    fun reversing_photos_before_the_middle_photo_arrives_keeps_it_in_the_middle() = reordered(arrives = true)

    @Test
    fun reversing_photos_leaves_room_for_the_middle_photo_after_saving() = reordered(arrives = false)

    private fun reordered(arrives: Boolean) = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("first", "e1", 0), photo("late", "e1", 1).copy(status = MediaStatus.PENDING), photo("last", "e1", 2))
        val key = DraftKey.Edit("e1")
        assertNotNull(repository.openEdit("e1"))
        repository.reorderPhotos(key, listOf(1, 0))
        if (arrives) {
            db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
            db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        }
        repository.commit(key)

        assertEquals(listOf("last", "late", "first"), db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun removing_after_reordering_keeps_the_position_of_a_pending_photo() = reorderThenRemove(arrives = false)

    @Test
    fun removing_after_reordering_keeps_the_same_position_when_a_photo_arrives() = reorderThenRemove(arrives = true)

    private fun reorderThenRemove(arrives: Boolean) = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("first", "e1", 0), photo("late", "e1", 1).copy(status = MediaStatus.PENDING), photo("last", "e1", 2))
        val key = DraftKey.Edit("e1")
        assertNotNull(repository.openEdit("e1"))
        repository.reorderPhotos(key, listOf(1, 0))
        assertNotNull(repository.removePhoto(key, "first.jpg", 1))
        if (arrives) receive("late")
        repository.commit(key)

        assertEquals(listOf("last", "late"), db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun an_older_draft_keeps_its_photo_order_when_reopened() = olderDraft(reopen = true)

    @Test
    fun an_older_draft_keeps_its_photo_order_when_downloads_finish_in_the_background() = olderDraft(reopen = false)

    private fun olderDraft(reopen: Boolean) = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(
            photo("first", "e1", 0),
            photo("one", "e1", 1).copy(status = MediaStatus.PENDING),
            photo("two", "e1", 2).copy(status = MediaStatus.PENDING),
            photo("last", "e1", 3)
        )
        val key = DraftKey.Edit("e1")
        assertNotNull(repository.openEdit("e1"))
        val rows = db.draftDao().media(key.value)
        // 이전 버전에서 사진 두 장의 순서를 바꾼 임시글
        db.draftDao().replaceMedia(key.value, listOf(rows.last().copy(sortOrder = 0), rows.first().copy(sortOrder = 1)))
        if (reopen) assertNotNull(repository.openEdit("e1"))
        receive("two")
        receive("one")
        val expected = listOf("last", "one", "two", "first")
        assertEquals(expected, db.draftDao().media(key.value).map { it.sha256 })
        repository.commit(key)
        assertEquals(expected, db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun two_pending_copies_keep_their_places_in_an_older_draft() = runTest {
        db.seed(entry("e1"))
        val late = photo("late", "e1", 0).copy(status = MediaStatus.PENDING)
        db.seedPhotos(late, photo("middle", "e1", 1), late.copy(id = "again", sortOrder = 2))
        val key = DraftKey.Edit("e1")
        assertNotNull(repository.openEdit("e1"))
        val middle = db.draftDao().media(key.value).single()
        db.draftDao().replaceMedia(key.value, listOf(middle.copy(sortOrder = 0)))
        receive("late")

        assertEquals(listOf("late", "middle", "late"), db.draftDao().media(key.value).map { it.sha256 })
        repository.commit(key)
        assertEquals(listOf("late", "middle", "again"), db.mediaDao().forEntry("e1").map { it.id })
    }

    private suspend fun receive(id: String) {
        db.draftDao().adoptArriving(id, "$id.jpg", MediaStatus.PENDING.id)
        db.backupDao().settlePending(id, "$id.jpg", MediaStatus.NORMAL.id)
    }

    @Test
    fun undo_keeps_a_photo_after_one_that_arrived_while_it_was_removed() = undoWithArrival(arrivesFirst = true)

    @Test
    fun undo_leaves_the_missing_photo_before_the_restored_one() = undoWithArrival(arrivesFirst = false)

    private fun undoWithArrival(arrivesFirst: Boolean) = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("first", "e1", 0), photo("late", "e1", 1).copy(status = MediaStatus.PENDING), photo("last", "e1", 2))
        val key = DraftKey.Edit("e1")
        assertNotNull(repository.openEdit("e1"))
        assertNotNull(repository.removeAt(key, 0))
        val removed = assertNotNull(repository.removeAt(key, 0))
        if (!arrivesFirst) assertTrue(repository.restorePhoto(key, removed))
        db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
        db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        if (arrivesFirst) assertTrue(repository.restorePhoto(key, removed))

        assertEquals(listOf("late", "last"), db.draftDao().media(key.value).map { it.sha256 })
        repository.commit(key)
        assertEquals(listOf("late", "last"), db.mediaDao().forEntry("e1").map { it.id })
    }

    @Test
    fun a_photo_that_arrives_during_an_edit_keeps_its_original_position() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(photo("late", "e1", 0).copy(status = MediaStatus.PENDING), photo("last", "e1", 1))
        val draft = assertNotNull(repository.openEdit("e1")).draft

        db.draftDao().adoptArriving("late", "late.jpg", MediaStatus.PENDING.id)
        db.backupDao().settlePending("late", "late.jpg", MediaStatus.NORMAL.id)
        repository.save(draft.copy(bodyHtml = "<p>수정</p>"))
        repository.commit(DraftKey.Edit("e1"))

        assertEquals(listOf("late", "last"), db.mediaDao().forEntry("e1").map { it.id })
    }
}

class DurableDraftRepositoryTest {
    private val db = memoryDatabase()
    private val repository = DefaultDraftRepository(db, photoStore(FakeFileSystem()), TestClock(T0))

    @AfterTest
    fun tearDown() {
        db.close()
    }

    /** 일기를 저장하거나 임시글을 버릴 때만 디스크 기록을 기다리는지 확인함 */
    @Test
    fun saving_and_discarding_flush_the_transaction_but_autosave_keeps_the_usual_mode() = runTest {
        db.useWriterConnection { connection ->
            connection.executeSQL("PRAGMA synchronous = NORMAL")
            connection.executeSQL("CREATE TEMP TABLE writes(operation TEXT, mode INTEGER)")
            for ((event, table) in listOf("INSERT" to "draft", "INSERT" to "entry", "DELETE" to "draft")) {
                // 트랜잭션이 끝나면 설정이 돌아오므로 실제로 행이 바뀔 때 기록함
                connection.executeSQL(
                    "CREATE TEMP TRIGGER watch_$event$table BEFORE $event ON $table BEGIN " +
                        "INSERT INTO writes SELECT '$event $table', synchronous FROM pragma_synchronous; END"
                )
            }
        }
        repository.save(newDraft())
        val id = repository.commit(DraftKey.New())
        repository.openEdit(id)
        repository.discard(DraftKey.Edit(id))

        val writes = db.useWriterConnection { connection ->
            connection.usePrepared("SELECT operation, mode FROM writes ORDER BY rowid") { rows ->
                buildList { while (rows.step()) add(rows.getText(0) to rows.getLong(1)) }
            }
        }
        // NORMAL = 1, FULL = 2
        assertEquals(
            listOf("INSERT draft" to 1L, "INSERT entry" to 2L, "DELETE draft" to 2L, "INSERT draft" to 1L, "DELETE draft" to 2L),
            writes
        )
    }
}

private const val ROUNDS = 30
private const val WAIT_MILLIS = 300L
private const val BLOCKED_MILLIS = 3_000L

/** 지금 [index]번째 사진을 뺌 */
internal suspend fun DraftRepository.removeAt(key: DraftKey, index: Int): RemovedPhoto? =
    removePhoto(key, requireNotNull(draft(key).first()).photos[index].fileName, index)
