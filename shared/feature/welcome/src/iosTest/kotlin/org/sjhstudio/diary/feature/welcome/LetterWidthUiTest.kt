package org.sjhstudio.diary.feature.welcome

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.feature.welcome.resources.Res
import org.sjhstudio.diary.feature.welcome.resources.letter_open
import org.sjhstudio.diary.feature.welcome.resources.letter_start

// 넓은 화면에서 편지지가 화면 끝까지 퍼지지 않음
@OptIn(ExperimentalTestApi::class)
class LetterWidthUiTest {
    @Test
    fun the_first_letter_keeps_the_reading_width_on_a_wide_screen() = runComposeUiTest {
        var open = ""
        var start = ""
        setContent {
            open = stringResource(Res.string.letter_open)
            start = stringResource(Res.string.letter_start)
            DiaryTheme(darkTheme = false) {
                Box(Modifier.requiredSize(1280.dp, 900.dp).testTag(SCREEN)) { LetterScreen(1204, onStart = {}) }
            }
        }

        onNode(hasText(open)).performClick()
        waitForIdle()

        val screen = onNode(hasTestTag(SCREEN)).getUnclippedBoundsInRoot()
        val button = onNode(hasText(start)).getUnclippedBoundsInRoot()
        assertTrue(button.width <= DiaryWriteSize.bodyMax, "편지지 폭 ${button.width}")
        val offCenter = (button.left + button.right - screen.left - screen.right) / 2
        assertTrue(abs(offCenter.value) < 1f, "가운데에서 $offCenter 벗어남")
    }

    private companion object {
        const val SCREEN = "screen"
    }
}
