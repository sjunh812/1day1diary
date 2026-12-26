package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals

/** 저장하는 동안의 편집기. 저장이 실패하면 쓰던 자리에서 이어 씀 */
@OptIn(ExperimentalTestApi::class)
class LeavingEditorUiTest {
    @Test
    fun the_caret_stays_when_saving_fails() = runComposeUiTest {
        val state = RichTextState()
        val input = EditorInput(state)
        state.setText("첫 줄 둘째 줄")
        var leaving by mutableStateOf(false)
        setContent {
            DiaryRichEditor(
                input = input,
                readOnly = leaving,
                textStyle = TextStyle(),
                cursorBrush = SolidColor(Color.Black),
                onTextLayout = {},
                modifier = Modifier.testTag(EDITOR)
            )
        }
        onNodeWithTag(EDITOR).performClick()
        runOnIdle { state.selection = TextRange(3) }

        leaving = true
        waitForIdle()
        onNodeWithTag(EDITOR).assertIsFocused().performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
        assertEquals("첫 줄 둘째 줄", state.toText())

        leaving = false
        waitForIdle()
        onNodeWithTag(EDITOR).assertIsFocused().performTextInput("!")
        waitForIdle()
        assertEquals("첫 줄! 둘째 줄", state.toText())
    }

    @Test
    fun nothing_can_be_pressed_while_leaving() = runComposeUiTest {
        var leaving by mutableStateOf(true)
        var presses = 0
        setContent {
            Column(Modifier.ignoreTouches(leaving)) {
                Box(Modifier.size(48.dp).testTag(BUTTON).clickable { presses++ })
            }
        }
        onNodeWithTag(BUTTON).performClick()
        assertEquals(0, presses)

        leaving = false
        waitForIdle()
        onNodeWithTag(BUTTON).performClick()
        assertEquals(1, presses)
    }

    private companion object {
        const val EDITOR = "editor"
        const val BUTTON = "button"
    }
}
