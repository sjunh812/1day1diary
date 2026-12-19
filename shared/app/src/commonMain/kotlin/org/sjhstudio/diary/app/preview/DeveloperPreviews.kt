package org.sjhstudio.diary.app.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.flow.MutableStateFlow
import org.sjhstudio.diary.app.dev.DevOnboarding
import org.sjhstudio.diary.app.dev.DevTool
import org.sjhstudio.diary.app.dev.DevUpdate
import org.sjhstudio.diary.app.dev.DeveloperScreen
import org.sjhstudio.diary.app.dev.DeveloperTools
import org.sjhstudio.diary.app.dev.DisplayMode
import org.sjhstudio.diary.app.dev.ToolResult
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Plan

private object PreviewTools : DeveloperTools {
    override val plan = MutableStateFlow(Plan.FREE)
    override val update = MutableStateFlow(DevUpdate.REAL)
    override val android = true
    override fun choosePlan(value: Plan) = Unit
    override suspend fun chooseUpdate(value: DevUpdate) = ToolResult.FAILED
    override suspend fun execute(tool: DevTool, title: String, body: String) = ToolResult.FAILED
}

@Preview(name = "개발자 모드", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DeveloperMenu() = DiaryTheme(darkTheme = false) { DeveloperScreen(PreviewTools, {}) }

@Preview(name = "개발자 모드 · 두 칸", locale = "ko", widthDp = 1024, heightDp = 768)
@Composable
private fun DeveloperWide() = DiaryTheme(darkTheme = true) { DeveloperScreen(PreviewTools, {}) }

@Preview(name = "온보딩 · 기록 이전", locale = "ko", widthDp = 390, heightDp = 780)
@Composable
private fun DeveloperPages() = DiaryTheme(darkTheme = true) { DevOnboarding(true, DisplayMode.WIDE, false, {}, {}, {}) }
