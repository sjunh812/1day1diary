package org.sjhstudio.diary.app.dev

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.datastore.PromptStore
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.StoreCheck
import org.sjhstudio.diary.core.testing.FakeStoreUpdates
import org.sjhstudio.diary.core.testing.InMemoryDataStore

class DevUpdateTest {
    @Test
    fun reselecting_the_store_retries_only_after_failure() = runTest {
        val store = FakeStoreUpdates().apply {
            previewInstalls = MutableSharedFlow()
            answer = null
        }
        val prompts = PromptStore(InMemoryDataStore(emptyPreferences()))
        val repo = AppUpdateRepository(store, { "" }, prompts, "2.0.1", backgroundScope)
        val mode = MutableStateFlow(DevUpdate.AVAILABLE)
        var attempts = 0
        val tools = object : BaseDeveloperTools(
            MutableStateFlow(Plan.FREE),
            mode,
            {},
            {
                attempts++
                if (attempts == 1) {
                    false
                } else {
                    mode.value = it
                    store.previewInstalls = null
                    true
                }
            },
            android = true,
            updates = { repo }
        ) {
            override suspend fun send(tool: DevTool, title: String, body: String) = ToolResult.FAILED
        }
        assertEquals(ToolResult.FAILED, tools.chooseUpdate(DevUpdate.REAL))
        assertEquals(DevUpdate.AVAILABLE, mode.value)
        assertEquals(0, store.checks)
        assertEquals(ToolResult.FAILED, tools.chooseUpdate(DevUpdate.REAL))
        assertEquals(DevUpdate.REAL, mode.value)
        assertEquals(ToolResult.FAILED, tools.chooseUpdate(DevUpdate.REAL))
        store.answer = StoreCheck.Downloaded("45")
        assertEquals(ToolResult.DONE, tools.chooseUpdate(DevUpdate.REAL))
        assertEquals(ToolResult.DONE, tools.chooseUpdate(DevUpdate.REAL))
        assertEquals(3, store.checks)
        assertEquals(2, attempts)
    }
}
