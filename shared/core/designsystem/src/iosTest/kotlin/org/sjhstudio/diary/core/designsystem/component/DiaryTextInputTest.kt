package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 입력칸이 사용자가 친 글을 규칙대로 받는지 확인
@OptIn(ExperimentalTestApi::class)
class DiaryTextInputTest {
    @Test
    fun keep_first_keeps_the_front_of_a_long_paste() = runComposeUiTest {
        val text = TextFieldState("제주")
        setContent {
            DiaryTheme(darkTheme = false) {
                BasicTextField(text, Modifier.testTag("field"), inputTransformation = InputTransformation.keepFirst(5))
            }
        }
        onNodeWithTag("field").performTextInput(" 애월 바다")
        waitForIdle()
        assertEquals("제주 애월", text.text.toString())
    }

    /** 한도에 걸린 이모지는 반쪽을 남기지 않고 통째로 뺌 */
    @Test
    fun keep_first_drops_a_whole_emoji_at_the_limit() = runComposeUiTest {
        val text = TextFieldState("제주")
        setContent {
            DiaryTheme(darkTheme = false) {
                BasicTextField(text, Modifier.testTag("field"), inputTransformation = InputTransformation.keepFirst(5))
            }
        }
        onNodeWithTag("field").performTextInput(" 밤🌙")
        waitForIdle()
        assertEquals("제주 밤", text.text.toString())
    }

    @Test
    fun color_code_takes_six_hex_digits_and_reports_the_color() = runComposeUiTest {
        val picked = mutableListOf<Int?>()
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryColorPicker(initial = 0x46A6FF, onChange = { picked += it }, padLabel = "판", hueLabel = "띠", hexLabel = "색 코드")
            }
        }
        val field = onNodeWithContentDescription("색 코드")
        field.performTextClearance()
        waitForIdle()
        assertEquals(null, picked.last())
        field.performTextInput("ff#00zz0012")
        waitForIdle()
        assertEquals(0xFF0000, picked.last())
    }

    /** 글자를 200%로 키워도 색 코드의 아래가 잘리지 않음 */
    @Test
    fun color_code_field_grows_with_large_type() = runComposeUiTest {
        var line = 0.dp
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    line = with(LocalDensity.current) { DiaryTheme.typography.reading.lineHeight.toDp() }
                    DiaryColorPicker(initial = 0x46A6FF, onChange = {}, padLabel = "판", hueLabel = "띠", hexLabel = "색 코드")
                }
            }
        }
        val field = onNodeWithContentDescription("색 코드").getUnclippedBoundsInRoot()
        assertTrue(field.bottom - field.top >= line, "칸 $field 글자 $line")
    }
}
