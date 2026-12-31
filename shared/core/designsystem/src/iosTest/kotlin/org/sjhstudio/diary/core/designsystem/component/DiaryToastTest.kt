package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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

    /** 아이폰은 글을 가진 곳에 단 표시만 읽음 */
    @Test
    fun a_toast_is_announced_with_its_words() = runComposeUiTest {
        val state = DiaryToastState()
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            DiaryTheme(darkTheme = false) { DiaryToastHost(state) }
        }
        val job = runOnIdle { scope.launch { state.show("저장했어요") } }
        waitForIdle()
        onNodeWithText("저장했어요").assert(expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        job.cancel()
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

    /** 배지를 받은 알림이 완료 화면의 [확인]을 덮던 문제 */
    @Test
    fun a_toast_stays_above_the_fixed_bottom_button() = runComposeUiTest {
        mainClock.autoAdvance = false
        val state = DiaryToastState()
        var button by mutableStateOf(true)
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true, LocalDiaryActionArea provides remember { DiaryActionArea() }) {
                    Box(Modifier.requiredSize(390.dp, 800.dp).testTag("화면")) {
                        if (button) {
                            Column(Modifier.fillMaxSize()) {
                                DiaryActionScroll(bottom = {
                                    DiaryButton("확인", {}, Modifier.fillMaxWidth(), size = DiaryButtonSize.XLarge)
                                }) {}
                            }
                        }
                        DiaryToastHost(state, Modifier.align(Alignment.BottomCenter).padding(bottom = diaryToastBottom()))
                    }
                }
            }
        }
        runOnIdle { scope.launch { state.show("첫 백업 배지를 받았어요", "보기") } }
        mainClock.advanceTimeBy(250)

        val toast = onNodeWithText("첫 백업 배지를 받았어요").getUnclippedBoundsInRoot()
        // 글 위아래 여백은 같으니 토스트 아래 끝은 글 가운데에서 최소 높이 52의 반만큼 아래
        val toastBottom = (toast.top + toast.bottom) / 2 + 26.dp
        assertEquals(16.dp, onNodeWithText("확인").getUnclippedBoundsInRoot().top - toastBottom)

        button = false
        mainClock.advanceTimeBy(250)
        val alone = onNodeWithText("첫 백업 배지를 받았어요").getUnclippedBoundsInRoot()
        val screen = onNodeWithTag("화면").getUnclippedBoundsInRoot()
        assertEquals(16.dp, screen.bottom - ((alone.top + alone.bottom) / 2 + 26.dp))
    }

    @Test
    fun the_action_sits_beside_a_short_message() = actionToast(fontScale = 1f) { message, action ->
        assertTrue(action.left >= message.right)
    }

    // 큰 글자에서 버튼 옆이 좁아 "In den Pa / pierkorb"처럼 끊겼음
    @Test
    fun the_action_moves_below_when_the_message_would_split_a_word() = actionToast(fontScale = 2f) { message, action ->
        assertTrue(action.top >= message.bottom)
    }

    private fun actionToast(fontScale: Float, check: (message: DpRect, action: DpRect) -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val state = DiaryToastState()
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale)
                ) {
                    Box(Modifier.requiredSize(360.dp, 640.dp)) { DiaryToastHost(state) }
                }
            }
        }
        runOnIdle { scope.launch { state.show("In den Papierkorb verschoben", "Rückgängig") } }
        mainClock.advanceTimeBy(250)
        check(
            onNodeWithText("In den Papierkorb verschoben", useUnmergedTree = true).getUnclippedBoundsInRoot(),
            onNodeWithText("Rückgängig", useUnmergedTree = true).getUnclippedBoundsInRoot()
        )
    }
}
