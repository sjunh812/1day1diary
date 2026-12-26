package org.sjhstudio.diary.feature.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.testing.FakeBadgeRepository

/** 넓은 화면에서 만드는 중에 다른 설정으로 간 때 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportWorkTest {
    private val repository = FakeExportRepository()

    private fun TestScope.work(from: ExportRepository = repository) = ExportWork(from, FakeBadgeRepository(), backgroundScope)

    private fun ExportWork.make() = export(ExportFormat.PDF, LocalDate(2026, 12, 24), FakeText) {
        ExportRequest(ExportRange.All, ExportFormat.PDF, PageSize.A4)
    }

    @Test
    fun leaving_while_making_keeps_going() = runTest {
        repository.progress = steps(600, PDF)
        val work = work()
        work.make()
        advanceTimeBy(501)
        assertTrue(work.stage.value is ExportStage.Working)

        work.left()
        advanceTimeBy(2_000)

        assertEquals(ExportStage.Done(PDF), work.stage.value)
        assertEquals(ExportNews.Made(ExportFormat.PDF), work.news.arrival.value?.result)
        assertTrue(repository.discarded.isEmpty())
    }

    /** 결과 화면을 보기 전에 떠나면 [보기]로 열 수 있게 둠 */
    @Test
    fun an_unseen_file_stays_after_leaving() = runTest {
        repository.progress = steps(10, PDF)
        val work = work()
        work.make()
        advanceTimeBy(100)

        work.left()

        assertEquals(ExportStage.Done(PDF), work.stage.value)
        assertTrue(repository.discarded.isEmpty())
    }

    @Test
    fun a_file_seen_on_its_screen_is_closed_on_leaving() = runTest {
        repository.progress = steps(10, PDF)
        val work = work()
        work.make()
        advanceTimeBy(100)
        work.news.see()

        work.left()

        assertEquals(ExportStage.Choosing, work.stage.value)
        assertEquals(listOf(PDF), repository.discarded)
    }

    @Test
    fun a_failure_after_leaving_is_news() = runTest {
        repository.progress = steps(10, ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        val work = work()
        work.make()
        runCurrent()

        work.left()
        advanceTimeBy(100)

        assertEquals(ExportStage.Choosing, work.stage.value)
        assertEquals(ExportNews.Failed(ExportProgress.Reason.NoSpace), work.news.arrival.value?.result)
    }

    /** 옮기는 중인 사본을 놓으면 저장한 곳에 반쪽 파일이 남음 */
    @Test
    fun leaving_while_saving_finishes_the_copy() = runTest {
        repository.progress = steps(10, PDF)
        val slow = object : ExportRepository by repository {
            override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult {
                delay(1_000)
                return repository.save(file, folder)
            }
        }
        val work = work(slow)
        work.make()
        advanceTimeBy(100)
        work.news.see()
        work.save("1일1일기")
        runCurrent()

        work.left()
        assertTrue(repository.discarded.isEmpty())
        advanceTimeBy(1_100)

        assertEquals(listOf("1일1일기"), repository.saved)
        assertEquals(ExportNews.Saved(ExportPlace.Downloads), work.news.arrival.value?.result)
    }

    @Test
    fun stopping_leaves_nothing_to_tell() = runTest {
        repository.progress = steps(600, PDF)
        val work = work()
        work.make()
        advanceTimeBy(501)

        work.cancel()
        advanceUntilIdle()

        assertEquals(ExportStage.Choosing, work.stage.value)
        assertEquals(null, work.news.arrival.value?.result)
    }
}
