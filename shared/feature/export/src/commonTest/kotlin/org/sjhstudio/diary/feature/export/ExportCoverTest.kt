package org.sjhstudio.diary.feature.export

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakePlanRepository

/** 표지 시트의 제목·그림·사진 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportCoverTest {
    private val repository = FakeExportRepository()
    private val store = ViewModelStore()
    private val picked = PickedImage { }

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun resetTestMain() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(): ExportViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    ExportViewModel(
                        repository,
                        FakePlanRepository(),
                        { DiaryFont.GOWUN_BATANG },
                        { LocalDate(2026, 11, 30) },
                        { PageSize.A4 },
                        FakeBadgeRepository(),
                        decode = { FakeImage }
                    )
                }
            }
        return ViewModelProvider.create(store, factory)[ExportViewModel::class]
    }

    @Test
    fun picked_cover_photo_replaces_scene_and_failure_is_told() = runTest {
        val viewModel = viewModel()
        viewModel.openCover()

        viewModel.editCover(CoverEdit.Photo(picked))
        advanceUntilIdle()
        assertEquals(FakeImage, (viewModel.coverDraft.value?.cover?.art as? CoverArt.Photo)?.image)

        viewModel.editCover(CoverEdit.Scene(DiaryCoverScene.SNOW))
        // 읽을 수 없는 그림
        repository.cover = null
        viewModel.editCover(CoverEdit.Photo(picked))
        advanceUntilIdle()
        assertEquals(CoverDraft(ExportCover(art = CoverArt.Scene(DiaryCoverScene.SNOW)), photoFailed = true), viewModel.coverDraft.value)

        viewModel.editCover(CoverEdit.Scene(DiaryCoverScene.HILLS))
        assertEquals(false, viewModel.coverDraft.value?.photoFailed)
    }

    // 앞 사진을 읽는 중에 고르기 창이 열리지 못해도 앞 사진은 그대로 들어감
    @Test
    fun a_picker_that_fails_to_open_does_not_end_the_photo_being_read() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.coverGate = gate
        val viewModel = viewModel()
        viewModel.openCover()
        viewModel.editCover(CoverEdit.Photo(picked))
        advanceUntilIdle()

        viewModel.photoFailed()
        assertEquals(true, viewModel.coverDraft.value?.readingPhoto)
        assertEquals(true, viewModel.coverDraft.value?.photoFailed)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(FakeImage, (viewModel.coverDraft.value?.cover?.art as? CoverArt.Photo)?.image)
        assertEquals(false, viewModel.coverDraft.value?.photoFailed)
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
}
