package org.sjhstudio.diary.core.export

import androidx.room3.Room
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import okio.IOException
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.database.DiaryDatabaseConstructor
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.database.configured
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.platform.LongWork

class ExportControllerTest {
    private val database = Room.inMemoryDatabaseBuilder(DiaryDatabaseConstructor::initialize).configured().build()
    private val fileSystem = FakeFileSystem()
    private val renderer = FakeRenderer()
    private val longWork = LongWork()
    private var freeBytes = Long.MAX_VALUE
    private val today = LocalDate(2026, 11, 30)

    @AfterTest
    fun close() = database.close()

    private fun repository(dispatcher: CoroutineDispatcher) = ExportController(
        entries = database.entryDao(),
        media = database.mediaDao(),
        renderer = renderer,
        photos = FakePhotos(),
        assets = { PdfAssets() },
        longWork = longWork,
        freeSpace = { freeBytes },
        shareDirectory = SHARE,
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
        assertEquals(listOf(done.name), fileSystem.list(SHARE.toPath()).map { it.name })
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
        assertTrue(fileSystem.list(SHARE.toPath()).isEmpty())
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
        assertTrue(fileSystem.list(SHARE.toPath()).isEmpty())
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
        assertTrue(fileSystem.list(SHARE.toPath()).isEmpty())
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
        assertEquals(listOf(listOf("$SHARE/photo-0.jpg")), renderer.photos)
        assertEquals(listOf(done.name), fileSystem.list(SHARE.toPath()).map { it.name })
        assertTrue(fileSystem.exists("$MEDIA/p1.jpg".toPath()))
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

    private suspend fun seed(vararg entries: Entry) = database.entryDao().insertAll(entries.map { it.asEntity() })

    private fun entry(id: String, date: String, deleted: Boolean = false) = Entry(
        id = id,
        date = LocalDate.parse(date),
        time = LocalTime(21, 0),
        bodyHtml = "",
        plainText = "글 $id",
        mood = null,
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

        override fun shrink(source: String, target: String): String {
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
        var title = ""

        override fun open(path: String, style: PdfStyle): PdfWriter = object : PdfWriter {
            override fun title(title: String, count: String) {
                this@FakeRenderer.title = title
            }

            override fun entry(entry: ExportEntry) {
                failure?.let { throw it }
                headings += entry.heading
                photos += entry.photos.onEach { check(fileSystem.exists(it.toPath())) }
                onEntry()
            }

            override fun finish() {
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

    private companion object {
        const val SHARE = "/cache/share"
        const val MEDIA = "/files/media"
        val T0 = Instant.parse("2026-11-01T00:00:00Z")
    }
}
