package org.sjhstudio.diary.feature.lock

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.rememberDiaryPinDotsState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.lock.resources.Res
import org.sjhstudio.diary.feature.lock.resources.lock_title

/** 틀림 진동은 틀릴 때 한 번. 다음 숫자로 안내가 지워져도 다시 울리지 않음 */
@OptIn(ExperimentalTestApi::class)
class LockScreenUiTest {
    private class CountingHaptics : HapticFeedback {
        var rejects = 0

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            if (hapticFeedbackType == HapticFeedbackType.Reject) rejects++
        }
    }

    @Test
    fun a_wrong_pin_vibrates_once_even_after_the_next_digit() = runComposeUiTest {
        val haptics = CountingHaptics()
        val wrongs = Channel<Unit>(Channel.BUFFERED)
        var state by mutableStateOf(LockUiState())
        var title = ""
        setContent {
            title = stringResource(Res.string.lock_title)
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DiaryTheme(darkTheme = false) {
                    val dots = rememberDiaryPinDotsState()
                    LaunchedEffect(dots) { wrongs.receiveAsFlow().collect { dots.shake() } }
                    LockScreen(state, showBiometric = false, onDigit = {}, onDelete = {}, onBiometric = {}, onForgotPin = {}, dots = dots)
                }
            }
        }

        state = LockUiState(message = LockMessage.Wrong(4))
        wrongs.trySend(Unit)
        waitForIdle()
        assertEquals(1, haptics.rejects)
        val titleNode = onNodeWithText(title).fetchSemanticsNode().id

        state = LockUiState(entered = 1)
        waitForIdle()
        assertEquals(1, haptics.rejects)
        // 안내 문구가 바뀌어도 화면 틀을 새로 만들지 않음
        assertEquals(titleNode, onNodeWithText(title).fetchSemanticsNode().id)
    }
}
