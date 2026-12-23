package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.ui.MarkIndent

/** 안드로이드 키보드가 글을 바꾸자마자 바뀐 글과 커서를 아는지. 모르면 다음 한글이 자모로 나뉨 */
class KeyboardCaretTest {
    private class Connection(html: String) {
        val state = RichTextState().apply { setHtml(html) }
        val input = EditorInput(state, fixKeyboard = false)
        private val output = EditorOutput(input, mutableStateOf(MarkIndent(10.sp, 10.sp, 0.sp)))
        private var told = drawn(input.field.value()).selection

        fun edit(text: String, from: Int, to: Int = from) = change {
            var entered = input.field.value()
            input.field.edit {
                replace(from, to, text)
                selection = TextRange(from + text.length)
                entered = TextFieldValue(toString(), selection)
                input.accept(this)
            }
            entered.takeIf { it != input.field.value() }
        }

        /** 되돌리기와 서식 단추처럼 키보드 밖에서 바꿈 */
        fun outside(edit: RichTextState.() -> Unit) {
            state.edit()
            change {
                input.show(state.keyboardValue)
                null
            }
        }

        /**
         * 입력칸은 앞뒤의 글을 그려 보고 커서가 다를 때만 키보드에 알림
         * 앱이 고쳤으면 [edit]이 돌려준 키보드가 넣은 글과, 아니면 바꾸기 앞의 글과 견줌
         */
        private fun change(edit: () -> TextFieldValue?) {
            val before = input.field.value()
            val entered = edit()
            val now = drawn(input.field.value())
            if (entered != null) told = entered.selection
            if (drawn(entered ?: before).selection != now.selection) told = now.selection
            assertEquals(state.annotatedString.text, now.text.replace('\n', ' '))
            assertEquals(state.selection, told)
        }

        fun type(text: String) = text.forEach { edit("$it", input.field.selection.min) }

        fun backspace() = edit("", input.field.selection.min - 1, input.field.selection.min)

        private fun TextFieldState.value() = TextFieldValue(text.toString(), selection)

        private fun drawn(value: TextFieldValue) = TextFieldState(value.text, value.selection).run {
            edit { with(output) { transformOutput() } }
            value()
        }
    }

    @Test
    fun the_keyboard_knows_the_caret_after_each_letter() = with(Connection("")) {
        type("가..")
        backspace()
        backspace()
        type("나\n다")
    }

    @Test
    fun the_keyboard_knows_the_caret_after_a_new_bullet() = with(Connection("<ul><li>가</li></ul>")) {
        edit("\n", input.field.text.length)
        type("나")
        backspace()
        backspace()
        type("다")
    }

    @Test
    fun the_keyboard_knows_the_caret_after_a_button() = with(Connection("<p>가나</p>")) {
        edit("다", 2)
        outside { toggleList() }
        type("라")
        outside { history.undo() }
        outside { selection = TextRange(1) }
    }

    /** 삼성 키보드의 지우기는 지운 뒤 그린 글의 커서를 입력칸에 다시 넣음. 두 글이 다르면 옆 글자까지 골라짐 */
    @Test
    fun a_bullet_goes_into_the_field_at_once() = with(Connection("<ul><li>가</li></ul>")) {
        type("\n")
        assertEquals("• 가\n• ", input.field.text.toString())
        backspace()
        assertEquals("• 가\n", input.field.text.toString())
        type("- ")
        assertEquals("• 가\n• ", input.field.text.toString())
    }

    /** 조합 중에 입력칸의 글을 바꾸면 키보드가 다시 연결되어 친 글자가 빠짐 */
    @Test
    fun a_letter_before_a_check_mark_waits_for_the_keyboard() = with(Connection("<p>☐ 가</p>")) {
        edit("나", 0)
        assertEquals("나☐ 가", input.field.text.toString())
        outside { input.commitComposition() }
        assertEquals("☐ 나가", input.field.text.toString())
    }
}
