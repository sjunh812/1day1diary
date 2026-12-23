package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 값이 바뀌는 순간에만 한 번씩(`docs/design.md` 촉감). 화면을 열 때는 울리지 않음 */
@OptIn(ExperimentalTestApi::class)
class DiaryHapticsTest {
    private val felt = mutableListOf<HapticFeedbackType>()

    @Test
    fun a_switch_ticks_once_each_way() = runComposeUiTest {
        var on by mutableStateOf(false)
        setFelt { DiarySettingsSwitchRow("알림", on, { on = it }) }
        assertEquals(emptyList(), felt)
        onNodeWithText("알림").performClick()
        onNodeWithText("알림").performClick()
        waitForIdle()
        assertEquals(listOf(HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff), felt)
    }

    /** 결제 안내나 권한 창이 뜨고 값은 그대로일 때 */
    @Test
    fun a_switch_is_silent_when_the_tap_did_not_change_it() = runComposeUiTest {
        setFelt { DiarySettingsSwitchRow("꾸미기", false, {}) }
        onNodeWithText("꾸미기").performClick()
        waitForIdle()
        assertEquals(emptyList(), felt)
    }

    @Test
    fun a_switch_is_silent_when_the_stored_value_arrives() = runComposeUiTest {
        var on by mutableStateOf(false)
        setFelt { DiarySettingsSwitchRow("꾸미기", on, {}) }
        on = true
        waitForIdle()
        assertEquals(emptyList(), felt)
    }

    @Test
    fun a_wheel_ticks_for_every_row_it_passes() = runComposeUiTest {
        setFelt { DiaryTimeWheel(minuteOfDay = 10 * 60, onChange = {}, is24Hour = true) }
        assertEquals(emptyList(), felt)
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))[0].performTouchInput {
            down(center)
            moveBy(Offset(0f, -viewConfiguration.touchSlop))
            repeat(2) { moveBy(Offset(0f, -40.dp.toPx()), delayMillis = 100) }
        }
        waitForIdle()
        assertEquals(List(2) { HapticFeedbackType.SegmentFrequentTick }, felt)
    }

    @Test
    fun a_step_slider_ticks_once_per_step() = runComposeUiTest {
        var step by mutableIntStateOf(0)
        setFelt { DiaryStepSlider(listOf("작게", "보통", "크게"), step, { step = it }, preview = {}) { _, _ -> } }
        assertEquals(emptyList(), felt)
        onNodeWithText("크게").performClick()
        waitForIdle()
        assertEquals(2, step)
        assertEquals(listOf(HapticFeedbackType.SegmentTick), felt)
    }

    private fun ComposeUiTest.setFelt(content: @Composable () -> Unit) {
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                felt += hapticFeedbackType
            }
        }
        setContent { CompositionLocalProvider(LocalHapticFeedback provides haptics) { DiaryTheme(darkTheme = false) { content() } } }
        waitForIdle()
    }
}
