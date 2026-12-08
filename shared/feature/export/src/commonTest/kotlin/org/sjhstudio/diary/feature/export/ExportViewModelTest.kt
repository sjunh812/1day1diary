package org.sjhstudio.diary.feature.export

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPeriod
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.model.Entry

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val main = StandardTestDispatcher()
    private val repository = FakeExportRepository()
    private val store = ViewModelStore()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(main)

    @AfterTest
    fun resetTestMain() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(): ExportViewModel {
        val factory = viewModelFactory { initializer { ExportViewModel(repository, { TODAY }, { PageSize.A4 }) } }
        return ViewModelProvider.create(store, factory)[ExportViewModel::class]
    }

    @Test
    fun quick_file_goes_straight_to_share_without_progress_screen() = runTest {
        repository.progress = steps(100, ExportProgress.Done("/share/a.pdf", "a.pdf", ExportFormat.PDF))
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        val shown = mutableListOf<ExportWorking?>()
        backgroundScope.launch { viewModel.working.collect { shown += it } }

        viewModel.export(FakeText)
        runCurrent()
        assertTrue(viewModel.busy.value)
        advanceUntilIdle()

        assertEquals(listOf<ExportEvent>(ExportEvent.Share("/share/a.pdf", "application/pdf")), events)
        assertTrue(shown.all { it == null })
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun slow_file_shows_progress_and_keeps_it_for_half_a_second() = runTest {
        repository.progress = steps(600, ExportProgress.Done("/share/a.pdf", "a.pdf", ExportFormat.PDF))
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.export(FakeText)
        advanceTimeBy(499)
        assertNull(viewModel.working.value)
        advanceTimeBy(2)
        assertEquals(ExportWorking(1, 2), viewModel.working.value)
        // 600에 다 만들어도 띄운 지 0.5초(1000)까지는 진행 화면
        advanceTimeBy(400)
        assertTrue(events.isEmpty())
        assertEquals(ExportWorking(1, 2), viewModel.working.value)
        advanceTimeBy(200)
        assertEquals(1, events.size)
        assertNull(viewModel.working.value)
    }

    @Test
    fun cancel_closes_progress_without_events() = runTest {
        repository.progress = steps(5_000, ExportProgress.Done("/share/a.pdf", "a.pdf", ExportFormat.PDF))
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.export(FakeText)
        advanceTimeBy(800)
        viewModel.cancel()
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertNull(viewModel.working.value)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun failure_is_told_once() = runTest {
        repository.progress = steps(50, ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.export(FakeText)
        advanceUntilIdle()

        assertEquals(listOf<ExportEvent>(ExportEvent.Failed(ExportProgress.Reason.NoSpace)), events)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun export_uses_chosen_format_and_range() = runTest {
        repository.progress = steps(10, ExportProgress.Done("/share/a.txt", "a.txt", ExportFormat.TEXT))
        val viewModel = viewModel()
        val custom = ExportRange.Custom(LocalDate(2026, 10, 1), LocalDate(2026, 10, 9))
        viewModel.selectFormat(ExportFormat.TEXT)
        viewModel.selectRange(custom)

        viewModel.export(FakeText)
        advanceUntilIdle()

        assertEquals(ExportRequest(custom, ExportFormat.TEXT, PageSize.A4), repository.requested)
    }

    @Test
    fun count_follows_chosen_range() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.count.collect {} }
        runCurrent()
        assertEquals(1, viewModel.count.value)
        viewModel.selectRange(ExportRange.All)
        runCurrent()
        assertEquals(30, viewModel.count.value)
    }

    private fun kotlinx.coroutines.test.TestScope.collectEvents(viewModel: ExportViewModel): List<ExportEvent> {
        val events = mutableListOf<ExportEvent>()
        backgroundScope.launch { viewModel.events.collect { events += it } }
        return events
    }

    /** 반쯤 만든 진행을 내고 [millis] 뒤에 [end] */
    private fun steps(millis: Long, end: ExportProgress): Flow<ExportProgress> = flow {
        emit(ExportProgress.Working(0, 2))
        emit(ExportProgress.Working(1, 2))
        delay(millis)
        emit(end)
    }

    private class FakeExportRepository : ExportRepository {
        var progress: Flow<ExportProgress> = emptyFlow()
        var requested: ExportRequest? = null
        private val counts = MutableStateFlow(mapOf<ExportRange, Int>(ExportRange.ThisMonth to 1, ExportRange.All to 30))

        override fun count(range: ExportRange, today: LocalDate): Flow<Int> = counts.map { it[range] ?: 0 }

        override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> {
            requested = request
            return progress
        }
    }

    private object FakeText : ExportText {
        override fun title(range: ExportRange, period: ExportPeriod) = ""

        override suspend fun count(count: Int) = ""

        override fun heading(entry: Entry) = ""

        override fun details(entry: Entry) = ""

        override fun plain(entry: Entry) = ""

        override val filePrefix = ""
        override val footer = ""
    }

    private companion object {
        val TODAY = LocalDate(2026, 11, 30)
    }
}
