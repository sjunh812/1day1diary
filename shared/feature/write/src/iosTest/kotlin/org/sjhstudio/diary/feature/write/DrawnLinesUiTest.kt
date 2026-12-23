package org.sjhstudio.diary.feature.write

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.sjhstudio.diary.core.model.richtext.bodyToEditor

/**
 * 쓰는 화면에 그린 줄이 일기의 줄과 같은지
 * 안드로이드 입력칸은 줄 사이를 줄바꿈으로, iOS 입력칸은 공백으로 들고 있어 두 가지를 모두 확인
 */
@OptIn(ExperimentalTestApi::class)
class DrawnLinesUiTest {
    @Test
    fun every_line_is_drawn_once() {
        for (body in BODIES) {
            onBoth(body) { input ->
                assertEquals(input.state.toText().split("\n").size, input.layout()?.lineCount, body)
            }
        }
    }

    @Test
    fun the_caret_moves_to_the_new_last_line() = onBoth("<p>가나</p>") { input ->
        press(input, "\n")
        assertEquals("가나\n", input.state.toText())
        assertEquals(1, caretLine(input))
        press(input, "\n")
        press(input, "다")
        assertEquals("가나\n\n다", input.state.toText())
        assertEquals(2, caretLine(input))
    }

    /** 목록 뒤의 빈 줄에서 커서가 목록만큼 들어가 있으면 글자를 칠 때 밀림 */
    @Test
    fun the_caret_after_a_list_starts_at_the_edge() {
        for (body in listOf("<ul><li>가<ul><li>나</li></ul></li></ul><p></p>", "<p>☐ 가<br></p>")) {
            onBoth(body) { input ->
                val end = input.state.annotatedString.length
                val layout = assertNotNull(input.layout())
                assertEquals(0f, layout.getCursorRect(end).left, body)
                assertEquals(end, layout.layoutInput.text.length)
            }
        }
    }

    private fun ComposeUiTest.press(input: EditorInput, text: String) {
        onNodeWithTag(EDITOR).performTextInput(text)
        waitForIdle()
        assertEquals(input.state.selection, input.field.selection)
    }

    private fun caretLine(input: EditorInput): Int? = input.layout()?.let { layout ->
        val caret = layout.getCursorRect(input.state.selection.max)
        layout.getLineForVerticalPosition(caret.center.y)
    }

    private fun onBoth(body: String, check: ComposeUiTest.(EditorInput) -> Unit) {
        for (fixKeyboard in listOf(false, true)) {
            runComposeUiTest {
                val state = RichTextState().apply { loadBody(bodyToEditor(body), -1, writing = true) }
                val input = EditorInput(state, fixKeyboard)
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
                waitForIdle()
                check(input)
            }
        }
    }

    private companion object {
        const val EDITOR = "editor"
        val BODIES = listOf(
            "<p>가나</p>",
            "<p>가<br>나<br>다</p>",
            "<p>가<br><br>나</p>",
            "<p>가<br></p>",
            "<ul><li>가</li><li></li><li>나</li></ul>",
            "<ul><li>가</li><li></li></ul>",
            "<p>☐ 가<br>☑ 나<br>다</p>",
            "<p><b>가</b></p><ul><li>나<ul><li>다</li></ul></li></ul><p>라</p>"
        )
    }
}
