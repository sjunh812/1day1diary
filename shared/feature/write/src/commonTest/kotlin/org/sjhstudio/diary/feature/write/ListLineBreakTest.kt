@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichSpan
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.model.richtext.bodyToEditor
import org.sjhstudio.diary.core.model.richtext.editorToBody

/**
 * 목록 칸에 여러 줄을 붙여넣고 저장한 일기를 다시 열어 줄을 바꾸면 앱이 꺼지던 문제
 * 무작위 입력 시험으로 찾은 순서를 그대로 옮김
 */
class ListLineBreakTest {
    private fun reopen(state: RichTextState) {
        val caret = state.selection.max
        state.loadBody(bodyToEditor(editorToBody(state.toHtml())), caret, writing = true)
    }

    private fun linked(state: RichTextState): Boolean = state.richParagraphList.all { paragraph ->
        fun walk(span: RichSpan): Boolean = span.paragraph === paragraph && span.children.all(::walk)
        paragraph.children.all(::walk)
    }

    /** 목록 칸 "오늘은"의 "은"을 고르고 두 줄을 붙여넣은 뒤 저장하고 다시 엶 */
    private fun reopenedAfterPaste(): Pair<RichTextState, EditorInput> {
        val state = RichTextState()
        state.loadBody(bodyToEditor("<ul><li>오늘은</li></ul><p>비가 왔다</p>"), 6, writing = true)
        val input = EditorInput(state, fixKeyboard = false)
        state.selection = TextRange(4, 5)
        state.pendingClipboardHtml = "가<br><b>나다</b>라"
        state.pendingClipboardPlainText = "가\n나다라"
        val text = state.textFieldValue.text
        input.apply(TextFieldValue(text.substring(0, 4) + "가\n나다라" + text.substring(5), TextRange(9)))
        reopen(state)
        return state to input
    }

    @Test
    fun keyboardEditInAReopenedListItemDoesNotCrash() {
        val (state, input) = reopenedAfterPaste()
        val before = state.textFieldValue
        // 조합 중인 줄바꿈이 다음 칸의 표시 자리에 들어옴(무작위 시험이 찾은 입력)
        input.apply(TextFieldValue(before.text.substring(0, 6) + "\n" + before.text.substring(7), TextRange(7), TextRange(6, 7)))
        assertTrue(linked(state))
    }

    @Test
    fun enterInAReopenedListItemKeepsTheText() {
        val (state, input) = reopenedAfterPaste()

        assertEquals(listOf("• 오늘가", "• 나다라", "비가 왔다"), state.toText().lines())

        // "나" 뒤에서 줄 바꿈
        val before = state.textFieldValue
        val at = before.text.indexOf('나') + 1
        input.apply(before.copy(selection = TextRange(at)))
        input.apply(TextFieldValue(before.text.substring(0, at) + "\n" + before.text.substring(at), TextRange(at + 1)))

        assertTrue(linked(state))
        assertEquals(listOf("• 오늘가", "• 나", "• 다라", "비가 왔다"), state.toText().lines())
    }
}
