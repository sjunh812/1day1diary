package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryTopBarScaffoldTest {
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
