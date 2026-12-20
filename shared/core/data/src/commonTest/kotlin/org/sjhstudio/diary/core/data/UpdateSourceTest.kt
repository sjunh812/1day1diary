package org.sjhstudio.diary.core.data

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.datastore.PromptStore
import org.sjhstudio.diary.core.model.InstallStep
import org.sjhstudio.diary.core.model.StoreCheck
import org.sjhstudio.diary.core.model.UpdateNotice
import org.sjhstudio.diary.core.testing.FakeStoreUpdates
import org.sjhstudio.diary.core.testing.InMemoryDataStore

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateSourceTest {
    private fun TestScope.repo(store: FakeStoreUpdates) = AppUpdateRepository(
        store = store,
        remote = { "" },
        prompts = PromptStore(InMemoryDataStore(emptyPreferences())),
        versionName = "2.0.1",
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
    )

    @Test
    fun matching_text_does_not_merge_two_store_versions() = runTest {
        val store = FakeStoreUpdates().apply { answer = StoreCheck.Available("45") }
        val prompts = PromptStore(InMemoryDataStore(emptyPreferences()))
        val updates = AppUpdateRepository(store, { "" }, prompts, "2.0.1", backgroundScope)
        updates.refresh()
        val first = assertIs<UpdateNotice.Available>(updates.notice.first { it is UpdateNotice.Available })
        val checking = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        store.duringCheck = {
            checking.complete(Unit)
            release.await()
        }
        store.answer = StoreCheck.Available("46")
        val refresh = launch { updates.refresh() }
        checking.await()
        val dismiss = launch { updates.dismiss(first) }
        release.complete(Unit)
        refresh.join()
        dismiss.join()
        assertNull(prompts.prefs.first().updateDismissed)
        assertEquals(false, updates.start(first))
        val second = updates.notice.first { it is UpdateNotice.Available && it.version == "46" }
        updates.dismiss(second)
        assertEquals("46", prompts.prefs.first().updateDismissed)
    }

    @Test
    fun switching_to_an_unreachable_store_drops_the_preview() = runTest {
        val store = FakeStoreUpdates()
        val repo = repo(store)
        assertEquals(
            true,
            repo.switchSource(real = false) {
                store.previewInstalls = MutableSharedFlow()
                store.answer = StoreCheck.Available("99.0")
                true
            }
        )
        assertEquals(false, repo.notice.value == UpdateNotice.None)
        assertEquals(
            false,
            repo.switchSource(real = true) {
                store.previewInstalls = null
                store.answer = null
                true
            }
        )
        assertEquals(UpdateNotice.None, repo.notice.value)
    }

    @Test
    fun play_download_survives_preview_and_failed_return() = runTest {
        val store = FakeStoreUpdates().apply { answer = StoreCheck.Downloaded("45") }
        val repo = repo(store)
        repo.refresh()
        val steps = MutableSharedFlow<InstallStep>()
        repo.switchSource(real = false) {
            store.previewInstalls = steps
            store.answer = StoreCheck.Available("99")
            true
        }
        steps.emit(InstallStep.Downloading(0.5f))
        assertEquals(UpdateNotice.Downloading(0.5f), repo.notice.value)
        repo.switchSource(real = true) {
            store.previewInstalls = null
            store.answer = null
            true
        }
        steps.emit(InstallStep.Failed)
        assertEquals(UpdateNotice.Downloaded("45"), repo.notice.value)
        assertEquals(UpdateNotice.Downloaded("45"), repo.homeCard.first())
    }

    @Test
    fun play_finishing_during_preview_is_only_shown_on_return() = runTest {
        val store = FakeStoreUpdates().apply { previewInstalls = MutableSharedFlow() }
        val repo = repo(store)
        store.installs.emit(InstallStep.Downloaded)
        assertEquals(UpdateNotice.None, repo.notice.value)
        repo.switchSource(real = true) {
            store.previewInstalls = null
            store.answer = null
            true
        }
        assertEquals(UpdateNotice.Downloaded(), repo.notice.value)
    }

    @Test
    fun actions_stay_with_the_source_shown_on_screen() = runTest {
        val store = FakeStoreUpdates().apply { answer = StoreCheck.Downloaded("45") }
        val repo = repo(store)
        repo.refresh()
        val real = assertIs<UpdateNotice.Downloaded>(repo.homeCard.first())
        suspend fun preview(answer: StoreCheck) {
            repo.switchSource(real = false) {
                store.previewInstalls = MutableSharedFlow()
                store.answer = answer
                true
            }
        }
        preview(StoreCheck.Downloaded("99"))
        repo.restart(real)
        val sample = assertIs<UpdateNotice.Downloaded>(repo.notice.value)
        preview(StoreCheck.Downloaded("99"))
        repo.restart(sample)
        preview(StoreCheck.Available("99"))
        val old = assertIs<UpdateNotice.Available>(repo.notice.value)
        preview(StoreCheck.Available("99"))
        assertEquals(false, repo.start(old))
        assertEquals(0, store.starts)
        repo.switchSource(real = true) {
            store.previewInstalls = null
            store.answer = StoreCheck.Downloaded("45")
            true
        }
        repo.restart(sample)
        repo.dismiss(sample)
        assertEquals(real, repo.homeCard.first())
        assertEquals(0, store.restarts)
        repo.restart(real)
        assertEquals(1, store.restarts)
    }

    @Test
    fun downloaded_card_stays_dismissed_only_for_its_source() = runTest {
        val store = FakeStoreUpdates().apply { answer = StoreCheck.Downloaded("45") }
        val repo = repo(store)
        repo.refresh()
        repo.dismiss(repo.notice.value)
        assertNull(repo.homeCard.first())

        repeat(2) {
            repo.switchSource(real = false) {
                store.previewInstalls = MutableSharedFlow()
                store.answer = StoreCheck.Downloaded("99")
                true
            }
            assertIs<UpdateNotice.Downloaded>(repo.homeCard.first())
            repo.dismiss(repo.notice.value)
            assertNull(repo.homeCard.first())
        }

        repo.switchSource(real = true) {
            store.previewInstalls = null
            store.answer = StoreCheck.Downloaded("45")
            true
        }
        assertNull(repo.homeCard.first())
        assertEquals(UpdateNotice.Downloaded("45"), repo.notice.value)
    }
}
