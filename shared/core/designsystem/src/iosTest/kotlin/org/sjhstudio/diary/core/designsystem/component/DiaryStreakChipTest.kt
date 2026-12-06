package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 화면 전환·광고 동안은 앞 숫자로 기다렸다가 앞에 오면 한 번 움직임
@OptIn(ExperimentalTestApi::class)
class DiaryStreakChipTest {
    @Test
    fun waits_until_play_then_animates_once() = runComposeUiTest {
        var play by mutableStateOf(false)
        var ended = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryStreakChip(
                    "4일째",
                    "4",
                    writtenToday = true,
                    contentDescription = "",
                    onClick = {},
                    previousNumber = "3",
                    play = play,
                    onAnimationEnd = { ended++ }
                )
            }
        }
        waitForIdle()
        assertEquals(0, ended)
        play = true
        waitForIdle()
        assertEquals(1, ended)
    }
}
