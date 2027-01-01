package org.sjhstudio.diary.feature.backup

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.core.testing.FakeRestoreRepository

@OptIn(ExperimentalCoroutinesApi::class)
class RestorePreviewViewModelTest {
    private val entry = BackupEntry("snapshot", "d", "기기", "android", Instant.fromEpochSeconds(0), 1, 0, 0, "2.0.0", BackupEntryState.Ready)
    private val shown = RestorePreparation.Ready(entry, RestorePreview(1, 0, 0, 0, 0, 0, 0, false, 1_000))
    private val restore = FakeRestoreRepository().apply { preparation = shown }
    private val store = ViewModelStore()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetTestMain() = Dispatchers.resetMain()

    private fun viewModel(): RestorePreviewViewModel {
        val factory = viewModelFactory { initializer { RestorePreviewViewModel("snapshot", restore) } }
        return ViewModelProvider.create(store, factory)[RestorePreviewViewModel::class]
    }

    @Test
    fun leaving_without_restoring_clears_the_copy() {
        viewModel()

        store.clear()

        assertEquals(listOf(shown), restore.discarded)
    }

    @Test
    fun leaving_for_the_progress_screen_keeps_the_restore_running() {
        viewModel().merge()

        store.clear()

        assertEquals(1, restore.merges)
        assertEquals(emptyList(), restore.discarded)
    }

    @Test
    fun replacing_also_keeps_the_restore_running() {
        viewModel().replace()

        store.clear()

        assertEquals(1, restore.replaces)
        assertEquals(emptyList(), restore.discarded)
    }

    /** 다시 바꾸면 지난 사본이 지워지므로 확인창이 알림 */
    @Test
    fun an_earlier_replace_that_can_be_undone_is_known() = runTest {
        val viewModel = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.replacedBefore.collect {} }
        assertEquals(false, viewModel.replacedBefore.value)

        restore.rollback.value = RollbackInfo(Instant.fromEpochSeconds(100), 500, 0)

        assertEquals(true, viewModel.replacedBefore.value)
    }

    /** 작은 백업은 두 번째 누름 전에 끝날 수 있음. 끝난 결과를 실패로 덮지 않음 */
    @Test
    fun pressing_twice_starts_one_restore() {
        val viewModel = viewModel()

        viewModel.merge()
        viewModel.merge()

        assertEquals(1, restore.merges)
    }

    /** 다른 탭에서 다른 백업을 열었다 돌아오면 이 화면의 백업을 다시 받음 */
    @Test
    fun coming_back_after_another_backup_receives_this_one_again() {
        val viewModel = viewModel()
        viewModel.refresh()
        assertEquals(1, restore.prepares)

        restore.prepared = shown.copy(entry = entry.copy(snapshotName = "other"))
        viewModel.refresh()

        assertEquals(2, restore.prepares)
        assertEquals(shown, restore.prepared)
        assertEquals(shown, viewModel.state.value)
    }

    @Test
    fun retry_repeats_what_was_chosen_instead_of_merging() {
        val repository = FakeRestoreRepository()
        RestoreProgressViewModel(repository).retry()

        assertEquals(1, repository.retries)
        assertEquals(0, repository.merges)
    }
}
