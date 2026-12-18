package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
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
    @Test
    fun follows_system_motion_setting_when_the_screen_provides_no_override() = runComposeUiTest {
        mainClock.autoAdvance = false
        val state = DiaryToastState()
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) { DiaryToastHost(state) }
            }
        }
        val job = runOnIdle { scope.launch { state.show("저장했어요") } }
        mainClock.advanceTimeBy(250)
        onNodeWithText("저장했어요").assertExists()
        runOnIdle { job.cancel() }
        mainClock.advanceTimeBy(48)
        onNodeWithText("저장했어요").assertDoesNotExist()
    }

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
