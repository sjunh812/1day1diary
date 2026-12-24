package org.sjhstudio.diary.feature.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import okio.Sink
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPeriod
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportSummary
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.export.period
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakePlanRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val main = StandardTestDispatcher()
    private val repository = FakeExportRepository()
    private val plans = FakePlanRepository()
    private val badges = FakeBadgeRepository()
    private val store = ViewModelStore()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(main)

    @AfterTest
    fun resetTestMain() {
        store.clear()
        Dispatchers.resetMain()
    }

    private var currentDay = TODAY

    private fun viewModel(): ExportViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    ExportViewModel(repository, plans, { FONT }, { currentDay }, { PageSize.A4 }, badges, decode = { FakeImage })
                }
            }
        return ViewModelProvider.create(store, factory)[ExportViewModel::class]
    }

    /** 진행 화면은 만들기 시작할 때 고른 형식을 말함. 0.5초 사이 형식을 바꿔도 그대로 */
    @Test
    fun progress_names_the_format_being_made() = runTest {
        repository.progress = steps(600, PDF)
        val viewModel = viewModel()

        viewModel.export(FakeText)
        viewModel.selectFormat(ExportFormat.TEXT)
        advanceTimeBy(501)

        assertEquals(ExportFormat.PDF, (viewModel.stage.value as ExportStage.Working).format)
    }

    @Test
    fun quick_file_goes_straight_to_done_without_progress_screen() = runTest {
        repository.progress = steps(100, PDF)
        val viewModel = viewModel()
        val shown = mutableListOf<ExportStage>()
        backgroundScope.launch { viewModel.stage.collect { shown += it } }

        viewModel.export(FakeText)
        runCurrent()
        assertTrue(viewModel.busy.value)
        advanceUntilIdle()

        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
        assertTrue(shown.none { it is ExportStage.Working })
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun slow_file_shows_progress_and_keeps_it_for_half_a_second() = runTest {
        repository.progress = steps(600, PDF)
        val viewModel = viewModel()

        viewModel.export(FakeText)
        advanceTimeBy(499)
        assertEquals(ExportStage.Choosing, viewModel.stage.value)
        advanceTimeBy(2)
        assertEquals(ExportStage.Working(ExportFormat.PDF, 1, 2), viewModel.stage.value)
        // 600에 다 만들어도 띄운 지 0.5초(1000)까지는 진행 화면
        advanceTimeBy(400)
        assertEquals(ExportStage.Working(ExportFormat.PDF, 1, 2), viewModel.stage.value)
        advanceTimeBy(200)
        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
    }

    @Test
    fun finishing_fills_the_count_and_says_so() = runTest {
        repository.progress = flow {
            emit(ExportProgress.Working(1, 2))
            emit(ExportProgress.Finishing)
            delay(1_000)
            emit(PDF)
        }
        val viewModel = viewModel()

        viewModel.export(FakeText)
        advanceTimeBy(501)

        assertEquals(ExportStage.Working(ExportFormat.PDF, 2, 2, finishing = true), viewModel.stage.value)
    }

    @Test
    fun cancel_goes_back_to_choosing_without_events() = runTest {
        repository.progress = steps(5_000, PDF)
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.export(FakeText)
        advanceTimeBy(800)
        viewModel.cancel()
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertEquals(ExportStage.Choosing, viewModel.stage.value)
        assertFalse(viewModel.busy.value)
    }

    // 마무리는 멈출 수 없어 취소를 받지 않고 끝까지 감
    @Test
    fun cancel_while_finishing_is_ignored() = runTest {
        val merged = CompletableDeferred<Unit>()
        repository.progress = flow {
            emit(ExportProgress.Working(1, 1))
            emit(ExportProgress.Finishing)
            merged.await()
            emit(PDF)
        }
        val viewModel = viewModel()

        viewModel.export(FakeText)
        advanceTimeBy(600)
        viewModel.cancel()
        runCurrent()

        assertEquals(ExportStage.Working(ExportFormat.PDF, 1, 1, finishing = true), viewModel.stage.value)
        merged.complete(Unit)
        advanceUntilIdle()
        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
        assertFalse(viewModel.busy.value)
    }

    // 다 만든 뒤 진행 화면을 0.5초 채우는 사이에 취소
    @Test
    fun cancel_after_file_is_made_discards_it() = runTest {
        repository.progress = steps(600, PDF)
        val viewModel = viewModel()

        viewModel.export(FakeText)
        advanceTimeBy(700)
        viewModel.cancel()
        advanceUntilIdle()

        assertEquals(ExportStage.Choosing, viewModel.stage.value)
        assertEquals(listOf(PDF), repository.discarded)
    }

    // 저장 창이 떠 있는 사이 앱이 종료되어 돌아오면 넘길 파일이 없음
    @Test
    fun picked_place_without_file_removes_it_and_tells() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        var removed = false

        viewModel.saveTo({ error("쓰지 않음") }, { removed = true })
        advanceUntilIdle()

        assertTrue(removed)
        assertEquals(listOf<ExportEvent>(ExportEvent.SaveFailed(ExportProgress.Reason.Other)), events)
    }

    @Test
    fun save_puts_file_on_device_once() = runTest {
        val viewModel = done()

        viewModel.save("1일1일기")
        viewModel.save("1일1일기")
        advanceUntilIdle()
        viewModel.save("1일1일기")
        advanceUntilIdle()

        assertEquals(ExportStage.Done(PDF, ExportPlace.Downloads), viewModel.stage.value)
        assertEquals(listOf("1일1일기"), repository.saved)
    }

    @Test
    fun device_without_direct_save_asks_for_a_folder() = runTest {
        repository.saveResult = ExportSaveResult.NeedsPicker
        val viewModel = done()
        val events = collectEvents(viewModel)

        viewModel.save("1일1일기")
        advanceUntilIdle()

        assertEquals(listOf<ExportEvent>(ExportEvent.Pick("a", "pdf")), events)
        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
    }

    @Test
    fun failed_save_is_told_and_can_retry() = runTest {
        repository.saveResult = ExportSaveResult.Failed(ExportProgress.Reason.NoSpace)
        val viewModel = done()
        val events = collectEvents(viewModel)

        viewModel.save("1일1일기")
        advanceUntilIdle()

        assertEquals(listOf<ExportEvent>(ExportEvent.SaveFailed(ExportProgress.Reason.NoSpace)), events)
        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun closing_without_share_discards_the_file() = runTest {
        val viewModel = done()

        viewModel.close()
        advanceUntilIdle()

        assertEquals(ExportStage.Choosing, viewModel.stage.value)
        assertEquals(listOf(PDF), repository.discarded)
    }

    @Test
    fun unexpected_save_error_is_told() = runTest {
        repository.saveCrash = IllegalStateException("insert")
        val viewModel = done()
        val events = collectEvents(viewModel)

        viewModel.save("1일1일기")
        advanceUntilIdle()

        assertEquals(listOf<ExportEvent>(ExportEvent.SaveFailed(ExportProgress.Reason.Other)), events)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun leaving_done_screen_lets_go_of_the_copy() = runTest {
        val viewModel = done()

        store.clear()

        assertEquals(listOf(PDF), repository.discarded)
    }

    @Test
    fun an_unopened_share_sheet_does_not_keep_a_file() = runTest {
        val viewModel = done()
        val events = collectEvents(viewModel)
        viewModel.share { _, _ -> false }
        advanceUntilIdle()
        viewModel.close()
        assertEquals(listOf<ExportEvent>(ExportEvent.ShareFailed), events)
        assertEquals(listOf(PDF), repository.discarded)
        assertTrue(repository.released.isEmpty())
    }

    @Test
    fun closing_while_preparing_a_share_cancels_the_request() = runTest {
        val viewModel = done()
        val release = CompletableDeferred<Unit>()
        var opened = false
        viewModel.share { _, _ ->
            release.await()
            opened = true
            true
        }
        advanceUntilIdle()
        viewModel.close()
        release.complete(Unit)
        advanceUntilIdle()
        assertFalse(opened)
        assertEquals(listOf(PDF), repository.discarded)
    }

    @Test
    fun shared_file_is_kept_for_the_receiving_app() = runTest {
        val viewModel = done()
        var sent: Pair<String, String>? = null
        viewModel.share { path, type ->
            sent = path to type
            true
        }
        advanceUntilIdle()
        viewModel.close()
        assertEquals("/share/a.pdf" to "application/pdf", sent)
        assertTrue(repository.discarded.isEmpty())
        assertEquals(listOf(PDF), repository.released)
    }

    // 카카오톡이 text/plain은 메시지 글로 받아 파일이 가지 않음
    @Test
    fun text_file_is_shared_as_a_file() = runTest {
        val viewModel = done(ExportProgress.Done("/share/a.txt", "a.txt", ExportFormat.TEXT, 2))
        var sent: Pair<String, String>? = null
        viewModel.share { path, type ->
            sent = path to type
            true
        }
        advanceUntilIdle()
        assertEquals("/share/a.txt" to "application/octet-stream", sent)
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
        repository.progress = steps(10, ExportProgress.Done("/share/a.txt", "a.txt", ExportFormat.TEXT, 2))
        val viewModel = viewModel()
        val custom = ExportRange.Custom(LocalDate(2026, 10, 1), LocalDate(2026, 10, 9))
        viewModel.selectFormat(ExportFormat.TEXT)
        viewModel.selectRange(custom)

        viewModel.export(FakeText)
        advanceUntilIdle()

        assertEquals(ExportRequest(custom, ExportFormat.TEXT, PageSize.A4), repository.requested)
    }

    @Test
    fun export_keeps_the_preview_period_when_the_month_changes() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.summary.collect {} }
        runCurrent()
        val shown = assertNotNull(viewModel.summary.value).period
        currentDay = LocalDate(2026, 12, 1)
        repository.progress = steps(100, PDF)

        viewModel.export(FakeText)
        advanceUntilIdle()

        assertEquals(shown, repository.exportedPeriod)
    }

    @Test
    fun choosing_a_range_after_midnight_uses_the_new_month() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.summary.collect {} }
        runCurrent()
        currentDay = LocalDate(2026, 12, 1)
        viewModel.selectRange(ExportRange.LastMonth)
        runCurrent()
        assertEquals(ExportRange.LastMonth.period(currentDay), assertNotNull(viewModel.summary.value).period)
    }

    @Test
    fun count_follows_chosen_range() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.summary.collect {} }
        runCurrent()
        assertEquals(1, viewModel.summary.value?.count)
        viewModel.selectRange(ExportRange.All)
        runCurrent()
        assertEquals(30, viewModel.summary.value?.count)
    }

    // 재설치 직후처럼 요금제를 모를 때 Plus 사용자에게 결제 화면이 스치지 않음

    /** 읽지 못하면 세는 중으로 남지 않고 다시 읽을 수 있음 */
    @Test
    fun a_period_that_cannot_be_read_says_so_and_reads_again() = runTest {
        repository.readFailure = IllegalStateException("읽을 수 없음")
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.summary.collect {} }
        backgroundScope.launch { viewModel.preview.collect {} }
        backgroundScope.launch { viewModel.loadFailed.collect {} }
        advanceUntilIdle()
        assertTrue(viewModel.loadFailed.value)
        assertNull(viewModel.summary.value)

        // 다른 기간을 골라도 그대로 다시 시도할 수 있음
        viewModel.selectRange(ExportRange.All)
        advanceUntilIdle()
        assertTrue(viewModel.loadFailed.value)

        repository.readFailure = null
        viewModel.retry()
        advanceUntilIdle()
        assertFalse(viewModel.loadFailed.value)
        assertEquals(30, viewModel.summary.value?.count)
    }

    @Test
    fun plus_user_not_yet_known_gets_book_style_without_plus_screen() = runTest {
        plans.plan.value = Plan.PLUS
        plans.known.value = false
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.setDecorated(true)
        viewModel.export(FakeText) { Look }
        runCurrent()
        plans.known.value = true
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertNotNull(repository.requested?.decoration)
    }

    // 그림을 찍는 동안 다시 눌러도 한 번만 찍음. 찍지 못하면 알림
    @Test
    fun capturing_the_book_look_blocks_a_second_press_and_failure_is_told() = runTest {
        plans.plan.value = Plan.PLUS
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        viewModel.setDecorated(true)
        val gate = CompletableDeferred<Unit>()
        var captures = 0
        val look: suspend () -> ExportLook = {
            captures++
            gate.await()
            throw IllegalStateException()
        }

        viewModel.export(FakeText, look)
        runCurrent()
        assertTrue(viewModel.busy.value)
        viewModel.export(FakeText, look)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, captures)
        assertFalse(viewModel.busy.value)
        assertEquals(listOf<ExportEvent>(ExportEvent.Failed(ExportProgress.Reason.Other)), events)
    }

    /** 요금제를 아는 Plus 사용자는 첫 장면부터 Plus 표시가 없음. 모르는 동안은 어느 쪽도 그리지 않음 */
    @Test
    fun plus_is_known_from_the_first_frame() = runTest {
        plans.plan.value = Plan.PLUS
        assertEquals(true, viewModel().plus.value)
        store.clear()

        plans.known.value = false
        assertNull(viewModel().plus.value)
    }

    @Test
    fun free_user_turning_on_book_style_sees_plus_sheet_and_stays_off() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plus.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plusSheet.collect {} }

        viewModel.setDecorated(true)
        advanceUntilIdle()

        assertTrue(viewModel.plusSheet.value)
        assertEquals(emptyList(), events)
        assertEquals(false, viewModel.plus.value)
        viewModel.export(FakeText) { Look }
        advanceUntilIdle()
        assertNull(repository.requested?.decoration)
    }

    @Test
    fun closing_plus_sheet_takes_back_book_style() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plusSheet.collect {} }
        viewModel.setDecorated(true)
        advanceUntilIdle()

        viewModel.dismissPlusSheet()
        advanceUntilIdle()
        assertFalse(viewModel.plusSheet.value)

        // 나중에 사도 저절로 켜지지 않음
        plans.plan.value = Plan.PLUS
        advanceUntilIdle()
        assertFalse(viewModel.choice.value.decorated)
        assertEquals(emptyList(), events)
    }

    @Test
    fun see_plus_from_sheet_opens_plus_and_keeps_book_style() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plusSheet.collect {} }
        viewModel.setDecorated(true)
        advanceUntilIdle()

        viewModel.seePlus()
        advanceUntilIdle()

        assertFalse(viewModel.plusSheet.value)
        assertTrue(viewModel.choice.value.decorated)
        assertEquals(listOf<ExportEvent>(ExportEvent.OpenPlus), events)
    }

    @Test
    fun plus_user_turning_on_book_style_sees_no_sheet() = runTest {
        plans.plan.value = Plan.PLUS
        val viewModel = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plusSheet.collect {} }
        viewModel.setDecorated(true)
        advanceUntilIdle()

        assertFalse(viewModel.plusSheet.value)
    }

    @Test
    fun plus_sheet_goes_away_when_plan_turns_out_plus() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plusSheet.collect {} }
        viewModel.setDecorated(true)
        advanceUntilIdle()
        assertTrue(viewModel.plusSheet.value)

        // 스토어 답이 늦게 와 Plus로 확정됨
        plans.plan.value = Plan.PLUS
        advanceUntilIdle()

        assertFalse(viewModel.plusSheet.value)
    }

    @Test
    fun book_style_turns_on_by_itself_after_buying_plus() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.plus.collect {} }
        viewModel.setDecorated(true)
        viewModel.openCover()
        viewModel.editCover(CoverEdit.Title("바다 보러 간 겨울"))
        viewModel.commitCover()

        plans.plan.value = Plan.PLUS
        advanceUntilIdle()
        viewModel.export(FakeText) { Look }
        advanceUntilIdle()

        assertEquals(true, viewModel.plus.value)
        val decoration = assertNotNull(repository.requested?.decoration)
        assertEquals("바다 보러 간 겨울", decoration.title)
        assertEquals(FONT, decoration.font)
        assertEquals(Look.dateColor, decoration.dateColor)
    }

    @Test
    fun plus_user_without_book_style_or_with_text_gets_plain_file() = runTest {
        plans.plan.value = Plan.PLUS
        val viewModel = viewModel()
        viewModel.export(FakeText) { Look }
        advanceUntilIdle()
        assertNull(repository.requested?.decoration)

        viewModel.close()
        viewModel.setDecorated(true)
        viewModel.selectFormat(ExportFormat.TEXT)
        viewModel.export(FakeText) { Look }
        advanceUntilIdle()
        assertNull(repository.requested?.decoration)
    }

    // 시스템 창이 열리지 못해도 말없이 끝나지 않게
    @Test
    fun windows_that_fail_to_open_are_told() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)

        viewModel.photoPickFailed()
        viewModel.saveFailed()
        advanceUntilIdle()

        assertEquals(listOf(ExportEvent.PhotoFailed, ExportEvent.SaveFailed(ExportProgress.Reason.Other)), events)
    }

    @Test
    fun picked_cover_photo_replaces_scene_and_failure_is_told() = runTest {
        val viewModel = viewModel()
        val events = collectEvents(viewModel)
        viewModel.openCover()

        viewModel.editCover(CoverEdit.Photo(picked))
        advanceUntilIdle()
        assertEquals(FakeImage, (viewModel.coverDraft.value?.cover?.art as? CoverArt.Photo)?.image)

        viewModel.editCover(CoverEdit.Scene(DiaryCoverScene.SNOW))
        // 읽을 수 없는 그림
        repository.cover = null
        viewModel.editCover(CoverEdit.Photo(picked))
        advanceUntilIdle()
        assertEquals(CoverArt.Scene(DiaryCoverScene.SNOW), viewModel.coverDraft.value?.cover?.art)
        assertEquals(listOf<ExportEvent>(ExportEvent.PhotoFailed), events)
    }

    @Test
    fun cover_changes_apply_only_on_done() = runTest {
        val viewModel = viewModel()
        val before = viewModel.choice.value.cover

        viewModel.openCover()
        viewModel.editCover(CoverEdit.Title("바다 보러 간 겨울"))
        viewModel.editCover(CoverEdit.Scene(DiaryCoverScene.SNOW))
        // 시트 뒤 미리보기와 파일은 그대로
        assertEquals(before, viewModel.choice.value.cover)

        viewModel.discardCover()
        assertNull(viewModel.coverDraft.value)
        assertEquals(before, viewModel.choice.value.cover)

        // 다시 열면 고르기 전 표지에서 시작
        viewModel.openCover()
        assertEquals(before, viewModel.coverDraft.value?.cover)
        viewModel.editCover(CoverEdit.Title("바다 보러 간 겨울"))
        viewModel.commitCover()
        assertNull(viewModel.coverDraft.value)
        assertEquals("바다 보러 간 겨울", viewModel.choice.value.cover.title)
    }

    @Test
    fun photo_read_after_sheet_closed_is_dropped() = runTest {
        val viewModel = viewModel()
        val gate = CompletableDeferred<Unit>().also { repository.coverGate = it }
        viewModel.openCover()
        viewModel.editCover(CoverEdit.Photo(picked))
        runCurrent()
        viewModel.discardCover()

        // 닫고 바로 다시 연 시트에 닫기 전 사진이 들어가지 않음
        viewModel.openCover()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(CoverDraft(ExportCover()), viewModel.coverDraft.value)
        assertEquals(CoverArt.Scene(DiaryCoverScene.SUNSET), viewModel.choice.value.cover.art)
    }

    @Test
    fun cover_sheet_does_not_open_while_exporting() = runTest {
        repository.progress = steps(600, PDF)
        val viewModel = viewModel()

        viewModel.export(FakeText)
        viewModel.openCover()
        assertNull(viewModel.coverDraft.value)

        advanceUntilIdle()
        viewModel.close()
        viewModel.openCover()
        assertEquals(CoverDraft(ExportCover()), viewModel.coverDraft.value)
    }

    @Test
    fun done_waits_while_picked_photo_is_read() = runTest {
        val viewModel = viewModel()
        val gate = CompletableDeferred<Unit>().also { repository.coverGate = it }
        viewModel.openCover()
        viewModel.editCover(CoverEdit.Photo(picked))
        runCurrent()

        viewModel.commitCover()
        assertEquals(true, viewModel.coverDraft.value?.readingPhoto)
        assertEquals(CoverArt.Scene(DiaryCoverScene.SUNSET), viewModel.choice.value.cover.art)

        gate.complete(Unit)
        advanceUntilIdle()
        viewModel.commitCover()
        assertNull(viewModel.coverDraft.value)
        assertEquals(FakeImage, (viewModel.choice.value.cover.art as? CoverArt.Photo)?.image)
    }

    @Test
    fun scene_picked_while_photo_is_read_wins() = runTest {
        val viewModel = viewModel()
        val gate = CompletableDeferred<Unit>().also { repository.coverGate = it }
        viewModel.openCover()
        viewModel.editCover(CoverEdit.Photo(picked))
        runCurrent()

        viewModel.editCover(CoverEdit.Scene(DiaryCoverScene.SNOW))
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(CoverDraft(ExportCover(art = CoverArt.Scene(DiaryCoverScene.SNOW))), viewModel.coverDraft.value)
    }

    @Test
    fun cover_is_captured_before_progress_screen_replaces_it() = runTest {
        plans.plan.value = Plan.PLUS
        repository.progress = steps(600, PDF)
        val viewModel = viewModel()
        viewModel.setDecorated(true)
        var stageAtCapture: ExportStage? = null

        viewModel.export(FakeText) {
            // 표지 찍기가 0.5초를 넘김
            delay(800)
            stageAtCapture = viewModel.stage.value
            Look
        }
        advanceUntilIdle()

        assertEquals(ExportStage.Choosing, stageAtCapture)
        assertNotNull(repository.requested?.decoration)
        assertEquals(ExportStage.Done(PDF), viewModel.stage.value)
    }

    private fun TestScope.done(end: ExportProgress.Done = PDF): ExportViewModel {
        repository.progress = steps(10, end)
        return viewModel().also {
            it.export(FakeText)
            advanceUntilIdle()
        }
    }

    private fun TestScope.collectEvents(viewModel: ExportViewModel): List<ExportEvent> {
        val events = mutableListOf<ExportEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.collect { events += it } }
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
        var exportedPeriod: ExportPeriod? = null
        var cover: ByteArray? = byteArrayOf(1)

        /** 열기 전까지 사진 줄이기가 끝나지 않음 */
        var coverGate: CompletableDeferred<Unit>? = null

        override suspend fun coverPhoto(picked: PickedImage): ByteArray? {
            coverGate?.await()
            return cover
        }
        private val counts = MutableStateFlow(mapOf<ExportRange, Int>(ExportRange.ThisMonth to 1, ExportRange.All to 30))

        override fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary> = counts.map {
            readFailure?.let { failure -> throw failure }
            ExportSummary(it[range] ?: 0, range.period(today))
        }

        var readFailure: Exception? = null

        override fun preview(range: ExportRange, today: LocalDate): Flow<List<ExportPreviewEntry>> = flowOf(emptyList())

        override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> {
            exportedPeriod = request.range.period(today)
            requested = request
            return progress
        }

        var saveResult: ExportSaveResult = ExportSaveResult.Saved(ExportPlace.Downloads)
        val saved = mutableListOf<String>()
        val discarded = mutableListOf<ExportProgress.Done>()
        val released = mutableListOf<ExportProgress.Done>()

        var saveCrash: Throwable? = null

        override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult {
            saveCrash?.let { throw it }
            saved += folder
            return saveResult
        }

        override suspend fun copy(file: ExportProgress.Done, open: () -> Sink, discard: suspend () -> Unit): ExportSaveResult = saveResult

        override fun close(file: ExportProgress.Done, shared: Boolean) {
            if (shared) released += file else discarded += file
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

    /** 그릴 일 없는 사진 자리 */
    private val picked = PickedImage { }

    private object FakeImage : ImageBitmap {
        override val width = 1
        override val height = 1
        override val colorSpace = ColorSpaces.Srgb
        override val hasAlpha = false
        override val config = ImageBitmapConfig.Argb8888

        override fun prepareToDraw() = Unit

        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    }

    private companion object {
        val FONT = DiaryFont.GOWUN_BATANG
        val Look = ExportLook(0xFF6550B9, { byteArrayOf(0) }, emptyMap())

        val TODAY = LocalDate(2026, 11, 30)
        val PDF = ExportProgress.Done("/share/a.pdf", "a.pdf", ExportFormat.PDF, 2)
    }
}
