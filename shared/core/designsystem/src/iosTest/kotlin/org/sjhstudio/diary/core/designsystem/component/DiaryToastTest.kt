package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryToastTest {
    /** 누르던 토스트가 사라지는 사이 다음 토스트가 같은 자리에 와도 제때 사라짐 */
    @Test
    fun a_toast_gone_while_pressed_does_not_hold_the_next_one() = runComposeUiTest {
        mainClock.autoAdvance = false
        val state = DiaryToastState()
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            DiaryTheme(darkTheme = false) { DiaryToastHost(state) }
        }
        var first: Job? = null
        runOnIdle { first = scope.launch { state.show("첫 토스트") } }
        mainClock.advanceTimeBy(100)
        onNodeWithText("첫 토스트").performTouchInput { down(center) }
        var result: DiaryToastResult? = null
        runOnIdle {
            first?.cancel()
            scope.launch { result = state.show("다음 토스트") }
        }
        mainClock.advanceTimeBy(3_500)

        assertEquals(DiaryToastResult.Dismissed, result)
    }
}
