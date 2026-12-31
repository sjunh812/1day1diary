package org.sjhstudio.diary.core.export

import androidx.room3.Room
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import okio.Buffer
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.Timeout
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.database.DiaryDatabaseConstructor
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.database.configured
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.LongWork
import org.sjhstudio.diary.core.platform.SaveTarget

@OptIn(ExperimentalCoroutinesApi::class)
class ExportControllerTest {
    private val database = Room.inMemoryDatabaseBuilder(DiaryDatabaseConstructor::initialize).configured().build()
    private val fileSystem = FakeFileSystem()
    private val renderer = FakeRenderer()
    private val photos = FakePhotos()
    private val longWork = LongWork()
    private var freeBytes: Long
        get() = free()
        set(value) {
            free = { value }
        }
    private var free: () -> Long = { Long.MAX_VALUE }
    private val today = LocalDate(2026, 11, 30)
    private var saver = ExportSaver { _, _, _, _ -> ExportPlace.Downloads }

    @AfterTest
    fun close() = database.close()

    private fun TestScope.repository(dispatcher: CoroutineDispatcher) = ExportController(
        entries = database.entryDao(),
        media = database.mediaDao(),
        renderer = renderer,
        photos = photos,
        assets = { directory, chosen ->
            val font = chosen?.let { copyFont(directory, it) }
            PdfAssets(chosenFont = font, chosenBoldFont = font?.takeIf { chosen.hasBold }?.plus(BOLD))
        },
        longWork = longWork,
        saver = saver,
        freeSpace = { freeBytes },
        shareDirectory = SHARE,
        scope = backgroundScope,
        io = dispatcher,
        fileSystem = fileSystem
    )

    @Test
    fun text_file_holds_visible_entries_oldest_first() = runTest {
        seed(entry("b", "2026-11-02"), entry("a", "2026-11-01"), entry("x", "2026-11-03", deleted = true), entry("o", "2026-10-31"))
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, FakeText).last()
        assertIs<ExportProgress.Done>(done)
        assertEquals("diary_2026-11.txt", done.name)
        assertEquals("글 a\n\n\n글 b\n", fileSystem.read(done.path.toPath()) { readUtf8() })
        assertEquals(listOf(done.name), fileSystem.list(done.work).map { it.name })
    }

    @Test
    fun save_hands_file_to_device_folder() = runTest {
        val saved = mutableListOf<String>()
        saver = ExportSaver { source, name, mimeType, folder ->
            saved += listOf(source, name, mimeType, folder)
            ExportPlace.Downloads
        }
        val file = file()

        val result = repository(UnconfinedTestDispatcher(testScheduler)).save(file, "1일1일기")

        assertEquals(ExportSaveResult.Saved(ExportPlace.Downloads), result)
        assertEquals(listOf(file.path, file.name, "text/plain", "1일1일기"), saved)
    }

    @Test
    fun device_without_direct_save_needs_picker() = runTest {
        saver = ExportSaver { _, _, _, _ -> null }

        val result = repository(UnconfinedTestDispatcher(testScheduler)).save(file(), "1일1일기")

        assertEquals(ExportSaveResult.NeedsPicker, result)
    }

    @Test
    fun save_failure_tells_only_known_cause() = runTest {
        saver = ExportSaver { _, _, _, _ -> throw ExportSaveException(FreeSpace { freeBytes }.writeFailure()) }
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val file = file()

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.Other), repository.save(file, "f"))
        freeBytes = 0
        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.NoSpace), repository.save(file, "f"))
    }

    @Test
    fun copy_writes_same_bytes_to_picked_place() = runTest {
        val file = file()
        val target = "/picked/a.txt".toPath()
        fileSystem.createDirectories(target.parent!!)

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(file, SaveTarget({ fileSystem.sink(target) }, { true }, {}))

        assertEquals(ExportSaveResult.Saved(ExportPlace.Picked), result)
        assertEquals(fileSystem.read(file.path.toPath()) { readUtf8() }, fileSystem.read(target) { readUtf8() })
    }

    /** 휴대폰 공간은 넉넉해도 고른 자리가 좁을 수 있음 */
    @Test
    fun a_picked_place_without_room_is_not_opened() = runTest {
        val target = SaveTarget({ error("열지 않음") }, { false }, { error("지우지 않음") }, { 0 })

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(file(), target)

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.NoRoom), result)
        assertFalse(target.opened)
    }

    @Test
    fun leaving_while_copying_still_finishes_the_file() = runTest {
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val file = file()
        val copied = Buffer()
        lateinit var screen: Job
        val target =
            SaveTarget({
                screen.cancel()
                copied
            }, { true }, {})

        screen = launch(start = CoroutineStart.LAZY) { repository.copy(file, target) }
        screen.join()

        assertTrue(screen.isCancelled)
        assertTrue(target.saved)
        assertEquals(fileSystem.read(file.path.toPath()) { readUtf8() }, copied.readUtf8())
    }

    /** 앞의 저장을 기다리다 떠나도 저장 창이 만든 빈 파일이 남지 않음 */
    @Test
    fun leaving_while_waiting_to_copy_still_finishes_the_file() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val slow = CompletableDeferred<Unit>()
        saver =
            ExportSaver { _, _, _, _ ->
                slow.await()
                null
            }
        val repository = repository(dispatcher)
        val file = file()
        val copied = Buffer()
        launch(dispatcher) { repository.save(file, "f") }

        val screen = launch(dispatcher) { repository.copy(file, SaveTarget({ copied }, { true }, {})) }
        screen.cancel()
        slow.complete(Unit)
        screen.join()

        assertEquals(fileSystem.read(file.path.toPath()) { readUtf8() }, copied.readUtf8())
    }

    @Test
    fun failed_copy_removes_the_half_written_file() = runTest {
        val file = file()
        val target = "/picked/a.txt".toPath()
        fileSystem.createDirectories(target.parent!!)
        // 고른 곳에 빈 파일을 만든 뒤 쓰다가 실패
        val broken =
            object : Sink {
                override fun write(source: Buffer, byteCount: Long) = throw IOException("full")

                override fun flush() = Unit

                override fun timeout() = Timeout.NONE

                override fun close() = Unit
            }

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(
            file,
            SaveTarget({
                fileSystem.write(target) {}
                broken
            }, { true }, { fileSystem.delete(target) })
        )

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.Other), result)
        assertFalse(fileSystem.exists(target))
    }

    /** 저장 앱은 IOException이 아닌 예외도 던짐 */
    @Test
    fun a_place_that_refuses_the_app_leaves_no_empty_file() = runTest {
        var removed = false

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(
            file(),
            SaveTarget({ throw IllegalStateException("권한 없음") }, { true }, { removed = true })
        )

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.Other), result)
        assertTrue(removed)
    }

    @Test
    fun closing_unshared_copy_removes_it() = runTest {
        val file = file()

        repository(UnconfinedTestDispatcher(testScheduler)).close(file, shared = false)

        assertFalse(fileSystem.exists(file.work))
    }

    @Test
    fun closing_while_copying_removes_after_copy_ends() = runTest {
        val file = file()
        val target = "/picked/a.txt".toPath()
        fileSystem.createDirectories(target.parent!!)
        val repository = repository(StandardTestDispatcher(testScheduler))

        val copied = async { repository.copy(file, SaveTarget({ fileSystem.sink(target) }, { true }, {})) }
        repository.close(file, shared = false)
        // 지우기는 저장소 범위(배경)에서 돌아 runCurrent로 돌림
        runCurrent()

        assertEquals(ExportSaveResult.Saved(ExportPlace.Picked), copied.await())
        assertTrue(fileSystem.read(target) { readUtf8() }.isNotEmpty())
        assertFalse(fileSystem.exists(file.work))
    }

    @Test
    fun next_export_keeps_held_file_and_clears_released_one() = runTest {
        seed(entry("a", "2026-11-01"))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val request = ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4)
        val first = assertIs<ExportProgress.Done>(repository.export(request, today, FakeText).last())

        // 태블릿 두 칸에서 다른 완료 화면이 아직 떠 있음
        val second = assertIs<ExportProgress.Done>(repository.export(request, today, FakeText).last())
        assertTrue(fileSystem.exists(first.path.toPath()))

        // 공유하고 닫은 사본은 다음 내보내기 때 지움
        repository.close(first, shared = true)
        repository.export(request, today, FakeText).last()
        assertFalse(fileSystem.exists(first.work))
        assertTrue(fileSystem.exists(second.path.toPath()))
    }

    @Test
    fun entry_removed_while_exporting_does_not_skip_later_ones() = runTest {
        // 한 번에 읽는 묶음(200편)보다 하나 많게
        val ids = (0..200).map { "e" + it.toString().padStart(3, '0') }
        seed(*ids.map { entry(it, "2026-11-01") }.toTypedArray())
        var removed = false
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, FakeText)
            .onEach {
                // 첫 묶음을 쓰는 중에 이미 쓴 일기를 지움
                if (it is ExportProgress.Working && it.done > 0 && !removed) {
                    database.entryDao().deletePermanently(ids.first())
                    removed = true
                }
            }
            .last()
        assertIs<ExportProgress.Done>(done)
        assertEquals(ids.joinToString("\n\n\n") { "글 $it" } + "\n", fileSystem.read(done.path.toPath()) { readUtf8() })
    }

    @Test
    fun done_counts_only_entries_written() = runTest {
        // 날짜를 읽을 수 없는 줄은 기간 안으로 세지만 쓰지 않음
        seed(entry("a", "2026-11-01"))
        database.entryDao().insertAll(listOf(entry("b", "2026-11-02").asEntity().copy(date = "2026-11-1")))
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, FakeText).last()

        assertEquals(1, assertIs<ExportProgress.Done>(done).entries)
    }

    @Test
    fun finishing_is_told_before_done() = runTest {
        seed(entry("a", "2026-11-01"))
        val steps = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).toList()

        assertEquals(ExportProgress.Finishing, steps[steps.size - 2])
        assertIs<ExportProgress.Done>(steps.last())
    }

    // 묶음 합치기는 멈출 수 없어 그사이 취소해도 끝난 뒤 지움
    @Test
    fun cancel_while_finishing_removes_the_folder() = runTest {
        seed(entry("a", "2026-11-01"))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        var work: Path? = null
        lateinit var job: Job
        renderer.onFinish = {
            work = fileSystem.list(SHARE.toPath() / "export").single()
            job.cancel()
        }
        job = launch(start = CoroutineStart.LAZY) {
            repository.export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).collect {}
        }
        job.join()

        assertFalse(fileSystem.exists(assertNotNull(work)))
    }

    // 닫기가 스스로 정리하므로 실패해도 멈춤으로 한 번 더 풀지 않음
    @Test
    fun failed_finish_does_not_abort_again() = runTest {
        seed(entry("a", "2026-11-01"))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        renderer.onFinish = { throw IOException("full") }

        val result = repository.export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()

        assertTrue(result is ExportProgress.Failed)
        assertFalse(renderer.aborted)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun free_name_numbers_taken_names() {
        val taken = setOf("a.pdf", "a (2).pdf")
        assertEquals("b.pdf", freeName("b.pdf") { it in taken })
        assertEquals("a (3).pdf", freeName("a.pdf") { it in taken })
        assertEquals("notes (2)", freeName("notes") { it == "notes" })
    }

    @Test
    fun single_holds_only_that_entry_on_a_shared_date() = runTest {
        seed(entry("a", "2026-11-01"), entry("b", "2026-11-01"))
        val range = ExportRange.Single("b", LocalDate(2026, 11, 1))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        assertEquals(1, repository.summary(range, today).first().count)
        val done = repository.export(ExportRequest(range, ExportFormat.TEXT, PageSize.A4), today, FakeText).last()
        assertIs<ExportProgress.Done>(done)
        assertEquals("diary_2026-11-01.txt", done.name)
        assertEquals("글 b\n", fileSystem.read(done.path.toPath()) { readUtf8() })
    }

    @Test
    fun all_titles_with_first_and_last_written_dates() = runTest {
        seed(entry("a", "2019-03-04"), entry("b", "2024-10-31"), entry("c", "2025-01-01", deleted = true))
        val summary = repository(UnconfinedTestDispatcher(testScheduler)).summary(ExportRange.All, today).first()
        assertEquals(2, summary.count)
        assertEquals(ExportPeriod(LocalDate(2019, 3, 4), LocalDate(2024, 10, 31)), summary.period)
    }

    @Test
    fun single_in_trash_has_nothing_to_export() = runTest {
        seed(entry("a", "2026-11-01", deleted = true))
        val range = ExportRange.Single("a", LocalDate(2026, 11, 1))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        assertEquals(0, repository.summary(range, today).first().count)
        val done = repository.export(ExportRequest(range, ExportFormat.TEXT, PageSize.A4), today, FakeText).last()
        assertEquals(ExportProgress.Failed(ExportProgress.Reason.NoEntries), done)
    }

    @Test
    fun progress_counts_every_entry() = runTest {
        seed(entry("a", "2026-11-01"), entry("b", "2026-11-02"))
        val all = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, FakeText).toList()
        val working = all.filterIsInstance<ExportProgress.Working>()
        assertEquals(listOf(0, 1, 2), working.map { it.done })
        assertTrue(working.all { it.total == 2 })
    }

    @Test
    fun empty_range_fails_without_file() = runTest {
        seed(entry("o", "2026-10-31"))
        val result = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()
        assertEquals(ExportProgress.Failed(ExportProgress.Reason.NoEntries), result)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun all_range_names_file_by_written_dates() = runTest {
        seed(entry("a", "2019-04-02"), entry("b", "2026-11-14"))
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.All, ExportFormat.PDF, PageSize.A4), today, FakeText).last()
        assertIs<ExportProgress.Done>(done)
        assertEquals("diary_2019-04-02_2026-11-14.pdf", done.name)
        assertEquals(listOf("2019-04-02", "2026-11-14"), renderer.headings)
        assertEquals("2019-04-02~2026-11-14", renderer.title)
    }

    @Test
    fun cancel_removes_unfinished_file() = runTest {
        seed(entry("a", "2026-11-01"), entry("b", "2026-11-02"))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        // 첫 편을 그리는 중에 화면이 그만 받음
        val job = launch {
            repository.export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).collect {}
        }
        renderer.onEntry = { job.cancel() }
        job.join()
        assertEquals(1, renderer.headings.size)
        assertTrue(renderer.aborted)
        assertTrue(leftovers().isEmpty())
        assertFalse(longWork.running.first())
    }

    @Test
    fun write_failure_reports_no_space_only_when_space_is_low() = runTest {
        seed(entry("a", "2026-11-01"))
        renderer.failure = IOException("write")
        val request = ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4)
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        assertEquals(ExportProgress.Failed(ExportProgress.Reason.Other), repository.export(request, today, FakeText).last())
        freeBytes = 1024
        assertEquals(ExportProgress.Failed(ExportProgress.Reason.NoSpace), repository.export(request, today, FakeText).last())
        assertTrue(leftovers().isEmpty())
    }

    /** 쓰다 만 파일을 지우면 공간이 돌아와 모자랐는지 알 수 없음 */
    @Test
    fun a_disk_filled_by_the_unfinished_file_is_reported_as_no_space() = runTest {
        seed(entry("a", "2026-11-01"))
        renderer.failure = IOException("full")
        free = { if (leftovers().isEmpty()) Long.MAX_VALUE else 0 }

        val result = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()

        assertEquals(ExportProgress.Failed(ExportProgress.Reason.NoSpace), result)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun a_disk_filled_by_the_picked_copy_is_reported_as_no_space() = runTest {
        var copied = 0L
        free = { Long.MAX_VALUE - copied }
        val full = { copied = Long.MAX_VALUE }

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(
            file(),
            SaveTarget({
                full()
                throw IOException("full")
            }, { true }, { copied = 0 })
        )

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.NoSpace), result)
    }

    /** 저장소가 가득 차면 지우기도 실패할 수 있음. 까닭과 함께 파일이 남았다고 알려야 함 */
    @Test
    fun a_picked_copy_that_cannot_be_removed_is_told_as_left() = runTest {
        free = { 0 }

        val result = repository(UnconfinedTestDispatcher(testScheduler)).copy(
            file(),
            SaveTarget({ throw IOException("full") }, { true }, { throw IOException("지울 수 없다") })
        )

        assertEquals(ExportSaveResult.Failed(ExportProgress.Reason.NoSpace, left = true), result)
    }

    @Test
    fun pdf_gets_shrunk_photos_and_they_are_removed_after() = runTest {
        seed(entry("a", "2026-11-01"))
        fileSystem.createDirectories(MEDIA.toPath())
        fileSystem.write("$MEDIA/p1.jpg".toPath()) { writeUtf8("1") }
        database.mediaDao().insertAll(listOf(photo("p1", 0).asEntity(), photo("gone", 1).asEntity()))
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()
        assertIs<ExportProgress.Done>(done)
        assertEquals(listOf(listOf("${done.work}/photo-0.jpg")), renderer.photos)
        assertEquals(listOf(done.name), fileSystem.list(done.work).map { it.name })
        assertTrue(fileSystem.exists("$MEDIA/p1.jpg".toPath()))
    }

    /** 미리보기는 앞 두 편만 읽고, 사진은 있는 파일 앞 두 장. 휴지통 일기와 원본은 그대로 */
    @Test
    fun preview_reads_first_two_entries_and_their_first_two_photos() = runTest {
        seed(entry("a", "2026-11-01"), entry("b", "2026-11-02"), entry("c", "2026-11-03"), entry("x", "2026-11-01", deleted = true))
        fileSystem.createDirectories(MEDIA.toPath())
        listOf("p1", "p2", "p3").forEach { fileSystem.write("$MEDIA/$it.jpg".toPath()) { writeUtf8(it) } }
        database.mediaDao().insertAll(
            listOf(photo("gone", 0), photo("p1", 1), photo("p2", 2), photo("p3", 3)).map { it.asEntity() }
        )
        val preview = repository(UnconfinedTestDispatcher(testScheduler)).preview(ExportRange.ThisMonth, today).first()
        assertEquals(listOf("a", "b"), preview.map { it.entry.id })
        assertEquals(listOf("$MEDIA/p1.jpg", "$MEDIA/p2.jpg"), preview.first().photos)
        assertEquals("글 a", preview.first().body.text)
        assertTrue(preview[1].photos.isEmpty())
    }

    @Test
    fun preview_is_empty_without_entries() = runTest {
        seed(entry("x", "2026-11-01", deleted = true))
        assertTrue(repository(UnconfinedTestDispatcher(testScheduler)).preview(ExportRange.ThisMonth, today).first().isEmpty())
    }

    // 파일이 없거나 깨졌거나 찾을 수 없거나 아직 받지 않은 사진은 빼고 만들고 그 수를 알림
    @Test
    fun pdf_counts_photos_it_could_not_read() = runTest {
        seed(entry("a", "2026-11-01"))
        fileSystem.createDirectories(MEDIA.toPath())
        fileSystem.write("$MEDIA/p1.jpg".toPath()) { writeUtf8("1") }
        fileSystem.write("$MEDIA/bad.jpg".toPath()) { writeUtf8(BROKEN) }
        val missing = photo("old", 3).copy(status = MediaStatus.MISSING, fileName = null, sha256 = null)
        val pending = photo("later", 4).copy(status = MediaStatus.PENDING)
        database.mediaDao().insertAll(listOf(photo("p1", 0), photo("gone", 1), photo("bad", 2), missing, pending).map { it.asEntity() })
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()

        assertIs<ExportProgress.Done>(done)
        assertEquals(4, done.skippedPhotos)
        assertEquals(1, renderer.photos.single().size)
    }

    @Test
    fun book_style_pdf_gets_cover_and_faces_and_they_are_removed_after() = runTest {
        seed(entry("a", "2026-11-01", mood = Mood.GOOD), entry("b", "2026-11-02", mood = Mood.GOOD), entry("c", "2026-11-03"))
        val decoration = PdfDecoration(
            title = "바다 보러 간 겨울",
            dateColor = 0xFF6550B9,
            cover = { byteArrayOf(1) },
            faces = mapOf(Mood.GOOD to ExportImage { byteArrayOf(2) }),
            font = DiaryFont.NANUM_CHEER
        )
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4, decoration), today, FakeText).last()

        assertIs<ExportProgress.Done>(done)
        val work = done.work
        assertEquals(PdfDecorated(0xFF6550B9, "$work/cover.png", "$work/assets/nanum_cheer.ttf"), renderer.style?.decorated)
        assertEquals("바다 보러 간 겨울", renderer.title)
        assertEquals(listOf("$work/mood-GOOD.png", "$work/mood-GOOD.png", null), renderer.faces)
    }

    @Test
    fun book_style_pdf_uses_the_bold_file_of_the_chosen_font() = runTest {
        seed(entry("a", "2026-11-01"))
        val decoration = PdfDecoration("제목", 0xFF6550B9, { byteArrayOf(1) }, emptyMap(), DiaryFont.HEEJOY)
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4, decoration), today, FakeText).last()

        val font = "${assertIs<ExportProgress.Done>(done).work}/assets/heejoy.ttf"
        assertEquals(font, renderer.style?.decorated?.font)
        assertEquals(font + BOLD, renderer.style?.decorated?.boldFont)
    }

    /** 교보손글씨는 앱 화면 표시에만 허락받아 PDF에 넣지 않고 기본 글꼴로 만듦(docs/release.md) */
    @Test
    fun book_style_pdf_leaves_out_a_font_not_allowed_in_files() = runTest {
        seed(entry("a", "2026-11-01"))
        val decoration = PdfDecoration(
            title = null,
            dateColor = 0xFF6550B9,
            cover = { byteArrayOf(1) },
            faces = emptyMap(),
            font = DiaryFont.KYOBO_2019
        )
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4, decoration), today, FakeText).last()

        assertIs<ExportProgress.Done>(done)
        assertNull(renderer.style?.decorated?.font)
        assertTrue(fileSystem.listRecursively(done.work).none { it.name.startsWith(DiaryFont.KYOBO_2019.id) })
    }

    @Test
    fun plain_pdf_has_no_decoration() = runTest {
        seed(entry("a", "2026-11-01", mood = Mood.GOOD))
        repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.PDF, PageSize.A4), today, FakeText).last()
        assertNull(renderer.style?.decorated)
        assertEquals(listOf<String?>(null), renderer.faces)
    }

    @Test
    fun long_work_is_held_only_while_exporting() = runTest {
        seed(entry("a", "2026-11-01"))
        var running = false
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { longWork.running.collect { running = it } }
        // flowOn 버퍼로 받는 쪽은 늦게 보므로 일기를 쓰는 순간에 잼
        val seen = mutableListOf<Boolean>()
        val text = object : ExportText by FakeText {
            override fun plain(entry: Entry) = FakeText.plain(entry).also { seen += running }
        }
        repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, text)
            .last()
        assertEquals(listOf(true), seen)
        assertFalse(longWork.running.first())
    }

    /** 저장하는 동안 앱을 나가도 잘리지 않게 시간을 받아 둠 */
    @Test
    fun long_work_is_held_while_saving_and_copying() = runTest {
        val seen = mutableListOf<Boolean>()
        saver = ExportSaver { _, _, _, _ ->
            seen += longWork.running.first()
            ExportPlace.Downloads
        }
        val file = file()
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        var copying: Job? = null
        val target =
            SaveTarget({ Buffer().also { copying = launch(Dispatchers.Unconfined) { seen += longWork.running.first() } } }, { true }, {})

        repository.save(file, "1일1일기")
        repository.copy(file, target)
        copying?.join()

        assertEquals(listOf(true, true), seen)
        assertFalse(longWork.running.first())
    }

    @Test
    fun cover_photo_is_shrunk_to_cover_size_and_leaves_nothing() = runTest {
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val jpeg = repository.coverPhoto(picked("jpeg"))
        assertEquals("jpeg", jpeg?.decodeToString())
        assertEquals(listOf(1600), photos.sides)
        assertNull(repository.coverPhoto(picked(BROKEN)))
        assertEquals(emptyList(), leftovers())
    }

    @Test
    fun cover_photo_keeps_shared_copy_until_next_export() = runTest {
        seed(entry("a", "2026-11-01"))
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val request = ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4)
        val shared = assertIs<ExportProgress.Done>(repository.export(request, today, FakeText).last())
        repository.close(shared, shared = true)

        // 받는 앱이 아직 읽는 중일 수 있음
        repository.coverPhoto(picked("jpeg"))
        assertTrue(fileSystem.exists(shared.path.toPath()))
    }

    @Test
    fun unreadable_cover_photo_is_a_result_not_a_crash() = runTest {
        val repository = repository(UnconfinedTestDispatcher(testScheduler))
        val broken = PickedImage { _ -> throw IllegalStateException("gone") }

        assertNull(repository.coverPhoto(broken))
        assertEquals(emptyList(), leftovers())
    }

    private fun picked(content: String) = PickedImage { write -> content.encodeToByteArray().let { write(it, it.size) } }

    private val ExportProgress.Done.work get() = path.toPath().parent!!

    // 내보내기 폴더에 남은 것
    private fun leftovers() = "$SHARE/export".toPath().let { if (fileSystem.exists(it)) fileSystem.list(it) else emptyList() }

    private fun copyFont(directory: String, font: DiaryFont): String {
        val file = directory.toPath() / "${font.id}.ttf"
        fileSystem.createDirectories(file.parent!!)
        fileSystem.write(file) { writeUtf8(font.id) }
        return file.toString()
    }

    private suspend fun seed(vararg entries: Entry) = database.entryDao().insertAll(entries.map { it.asEntity() })

    private fun entry(id: String, date: String, deleted: Boolean = false, mood: Mood? = null) = Entry(
        id = id,
        date = LocalDate.parse(date),
        time = LocalTime(21, 0),
        bodyHtml = "",
        plainText = "글 $id",
        mood = mood,
        weather = null,
        placeName = null,
        isFavorite = false,
        createdAt = T0,
        updatedAt = T0,
        deletedAt = if (deleted) T0 else null
    )

    private fun photo(id: String, order: Int) = Media(
        id = id,
        entryId = "a",
        sortOrder = order,
        status = MediaStatus.NORMAL,
        fileName = "$id.jpg",
        sha256 = id,
        width = 1,
        height = 1,
        byteSize = 1,
        legacyPath = null,
        createdAt = T0
    )

    private inner class FakePhotos : ExportPhotos {
        override val mediaDirectory = MEDIA

        val sides = mutableListOf<Int>()

        override fun shrink(source: String, target: String, maxSide: Int): String? {
            sides += maxSide
            if (fileSystem.read(source.toPath()) { readUtf8() } == BROKEN) return null
            fileSystem.copy(source.toPath(), target.toPath())
            return target
        }
    }

    /** 받은 일기와 사진을 적고, 끝내면 빈 파일을 씀 */
    private inner class FakeRenderer : PdfRenderer {
        val headings = mutableListOf<String>()
        val photos = mutableListOf<List<String>>()
        var aborted = false
        var failure: IOException? = null
        var onEntry: () -> Unit = {}
        var onFinish: () -> Unit = {}
        val faces = mutableListOf<String?>()
        var title = ""
        var style: PdfStyle? = null

        override fun open(path: String, style: PdfStyle): PdfWriter = object : PdfWriter {
            init {
                this@FakeRenderer.style = style
                style.decorated?.cover?.let { check(fileSystem.exists(it.toPath())) }
                // 공유 폴더를 비운 뒤 준비해야 글꼴 파일이 남아 있음
                style.decorated?.font?.let { check(fileSystem.exists(it.toPath())) }
            }

            override fun title(title: String, count: String) {
                this@FakeRenderer.title = title
            }

            override fun entry(entry: ExportEntry) {
                failure?.let { throw it }
                headings += entry.heading
                photos += entry.photos.onEach { check(fileSystem.exists(it.toPath())) }
                faces += entry.face?.also { check(fileSystem.exists(it.toPath())) }
                onEntry()
            }

            override fun finish() {
                onFinish()
                fileSystem.write(path.toPath()) { writeUtf8("%PDF") }
            }

            override fun abort() {
                aborted = true
            }
        }
    }

    private object FakeText : ExportText {
        override fun title(range: ExportRange, period: ExportPeriod) = "${period.from}~${period.to}"

        override suspend fun count(count: Int) = "$count"

        override fun heading(entry: Entry) = entry.date.toString()

        override fun details(entry: Entry) = ""

        override fun plain(entry: Entry) = entry.plainText

        override val filePrefix = "diary"
        override val footer = "1일 1일기"
    }

    private suspend fun TestScope.file(): ExportProgress.Done {
        seed(entry("a", "2026-11-01"))
        val done = repository(UnconfinedTestDispatcher(testScheduler))
            .export(ExportRequest(ExportRange.ThisMonth, ExportFormat.TEXT, PageSize.A4), today, FakeText).last()
        return assertIs<ExportProgress.Done>(done)
    }

    private companion object {
        const val BOLD = ".bold"
        const val SHARE = "/cache/share"
        const val MEDIA = "/files/media"
        const val BROKEN = "broken"
        val T0 = Instant.parse("2026-11-01T00:00:00Z")
    }
}
