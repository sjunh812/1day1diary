package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiarySearchControlsTest {
    @Test
    fun tapping_the_magnifier_focuses_the_field_and_clear_keeps_focus() = runComposeUiTest {
        val text = TextFieldState()
        setContent {
            DiaryTheme(darkTheme = false) { DiarySearchField(text, "일기 검색", "지우기") }
        }
        val field = onNode(hasSetTextAction())
        field.performTouchInput { click(Offset(24.dp.toPx(), center.y)) }
        field.assertIsFocused().performTextInput("여름")
        onNodeWithContentDescription("지우기").performTouchInput { click() }
        field.assertIsFocused()
        assertEquals("", text.text.toString())
    }

    @Test
    fun instant_filter_reports_its_checked_state() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent {
            DiaryTheme(darkTheme = true) {
                DiaryGlassChip("사진 포함", checked, { checked = !checked }, DiaryIcons.Image)
            }
        }
        val chip = onNodeWithText("사진 포함")
        chip.assertIsOff().performClick()
        chip.assertIsOn().performClick()
        chip.assertIsOff()
    }
}
