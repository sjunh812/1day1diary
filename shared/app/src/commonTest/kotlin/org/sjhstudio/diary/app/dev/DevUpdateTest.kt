package org.sjhstudio.diary.app.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.model.Plan

class DevUpdateTest {
    @Test
    fun reselecting_the_store_does_not_reset_installation() = runTest {
        val tools = object : BaseDeveloperTools(
            MutableStateFlow(Plan.FREE),
            MutableStateFlow(DevUpdate.REAL),
            {},
            { error("스토어 변경") },
            android = true
        ) {
            override suspend fun send(tool: DevTool, title: String, body: String) = ToolResult.FAILED
        }
        assertEquals(ToolResult.DONE, tools.chooseUpdate(DevUpdate.REAL))
    }
}
