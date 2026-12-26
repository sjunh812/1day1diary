package org.sjhstudio.diary.feature.write

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals

/** 외장 키보드의 되돌리기. 화면에 보이는 글과 저장할 글이 늘 같아야 함 */
@OptIn(ExperimentalTestApi::class)
class UndoKeyUiTest {
    @Test
    fun undo_past_the_first_edit_keeps_the_field_and_the_diary_the_same() = runComposeUiTest {
        val state = RichTextState().apply { setText("처음") }
        val input = EditorInput(state)
        setContent {
            DiaryRichEditor(
                input = input,
                readOnly = false,
                textStyle = TextStyle(),
                cursorBrush = SolidColor(Color.Black),
                onTextLayout = {},
                modifier = Modifier.testTag(EDITOR)
            )
        }
        onNodeWithTag(EDITOR).performClick()
        runOnIdle { state.selection = TextRange(2) }
        onNodeWithTag(EDITOR).performTextInput("글")
        waitForIdle()
        assertEquals("처음글", state.toText())

        repeat(3) {
            onNodeWithTag(EDITOR).performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.Z) } }
            waitForIdle()
            assertEquals(state.annotatedString.text, input.field.text.toString())
        }
        assertEquals("처음", state.toText())

        repeat(3) {
            onNodeWithTag(EDITOR).performKeyInput { withKeysDown(listOf(Key.MetaLeft, Key.ShiftLeft)) { pressKey(Key.Z) } }
            waitForIdle()
            assertEquals(state.annotatedString.text, input.field.text.toString())
        }
        assertEquals("처음글", state.toText())
    }

    private companion object {
        const val EDITOR = "editor"
    }
}
