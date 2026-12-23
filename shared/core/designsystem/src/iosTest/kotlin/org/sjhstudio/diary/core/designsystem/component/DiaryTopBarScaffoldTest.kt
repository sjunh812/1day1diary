package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryTopBarScaffoldTest {
    @Test
    fun a_row_inside_the_system_gesture_area_returns_when_scrolled_up() = runComposeUiTest {
        val visible = mutableStateOf(0.dp)
        setContent {
            val bottom = with(LocalDensity.current) { 120.dp.roundToPx() }
            Box(Modifier.offset(y = 120.dp - visible.value).size(48.dp).listItemFocusBetween(0, bottom)) {
                Box(Modifier.fillMaxSize().testTag("row").clickable {})
            }
        }

        onNodeWithTag("row").assertDoesNotExist()
        visible.value = 1.dp
        waitForIdle()
        onNodeWithTag("row").assertExists()
        visible.value = 0.dp
        waitForIdle()
        onNodeWithTag("row").assertDoesNotExist()
    }

    @Test
    fun a_covered_action_gets_focus_again_as_soon_as_it_emerges() = runComposeUiTest {
        val visible = mutableStateOf(0.dp)
        var opened = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryTopBarScaffold(topBar = { DiaryTabTopBar("Home", collapsed = { 1f }) }) { top ->
                    Box(Modifier.offset(y = top - 48.dp + visible.value).size(48.dp).diaryListItemFocus()) {
                        Box(Modifier.fillMaxSize().testTag("action").clickable { opened++ })
                    }
                }
            }
        }

        onNodeWithTag("action").assertDoesNotExist()
        visible.value = 1.dp
        waitForIdle()
        onNodeWithTag("action").assertExists()
        visible.value = 48.dp
        waitForIdle()
        onNodeWithTag("action").performClick()
        assertEquals(1, opened)
        visible.value = 0.dp
        waitForIdle()
        onNodeWithTag("action").assertDoesNotExist()
    }

    /** 바의 빈 곳을 눌러도 밑을 지나는 일기가 열리지 않음 */
    @Test
    fun empty_spot_of_the_bar_does_not_open_what_passes_under() = runComposeUiTest {
        var opened = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryTopBarScaffold(topBar = { DiaryTabTopBar("홈", collapsed = { 1f }) }, Modifier.testTag(SCREEN)) {
                    Box(Modifier.fillMaxSize().clickable { opened++ })
                }
            }
        }

        onNodeWithTag(SCREEN).performTouchInput { click(Offset(centerX, 20f)) }
        assertEquals(0, opened)
        onNodeWithTag(SCREEN).performTouchInput { click(center) }
        assertEquals(1, opened)
    }
}

private const val SCREEN = "screen"
