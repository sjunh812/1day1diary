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

        /** 마지막에 알린 커서. 안드로이드는 같은 자리를 다시 알리지 않음 */
        private var sent = told

        fun edit(text: String, from: Int, to: Int = from) {
            change {
                var entered = input.field.value()
                input.field.edit {
                    replace(from, to, text)
                    selection = TextRange(from + text.length)
                    entered = TextFieldValue(toString(), selection)
                    input.accept(this)
                }
                told = entered.selection
                entered.takeIf { it != input.field.value() }
            }
            // 글자는 조합 중이라 다시 그리지 않음
            if (text.isBlank()) redraw()
        }

        /** 키보드의 커서 이동. 스페이스바를 밀거나 Home을 누름 */
        fun move(to: Int) {
            change {
                input.field.edit {
                    selection = TextRange(to)
                    input.accept(this)
                }
                told = TextRange(to)
                TextFieldValue(input.field.text.toString(), told).takeIf { it != input.field.value() }
            }
            redraw()
            assertTold()
        }

        /** 되돌리기와 서식 단추처럼 키보드 밖에서 바꿈 */
        fun outside(edit: RichTextState.() -> Unit) {
            redraw { state.edit() }
            assertTold()
        }

        private fun assertTold() = assertEquals(input.hidden.shown(state.selection), told)

        private fun redraw(edit: () -> Unit = {}) = change {
            edit()
            input.show(state.keyboardValue)
            null
        }

        /**
         * 입력칸은 앞뒤의 글을 그려 보고 커서가 다를 때만 키보드에 알림
         * 앱이 고쳤으면 [edit]이 돌려준 키보드가 넣은 글과, 아니면 바꾸기 앞의 글과 견줌
         */
        private fun change(edit: () -> TextFieldValue?) {
            val before = input.field.value()
            val entered = edit()
            val now = drawn(input.field.value())
            if (drawn(entered ?: before).selection != now.selection && sent != now.selection) {
                sent = now.selection
                told = sent
            }
            assertEquals(shown + tail, now.text.replace('\n', ' '))
        }

        fun type(text: String) = text.forEach {
            edit("$it", input.field.selection.min)
            assertTold()
        }

        fun backspace() {
            edit("", input.field.selection.min - 1, input.field.selection.min)
            assertTold()
        }

        private fun TextFieldState.value() = TextFieldValue(text.toString(), selection)

        private fun drawn(value: TextFieldValue) = TextFieldState(value.text, value.selection).run {
            edit { with(output) { transformOutput() } }
            value().copy(selection = TextRange(caretOf(value)))
        }

        /** 입력칸은 앱이 그린 커서를 쓰지 않고, 바뀐 범위의 뒤에 있던 커서만 늘어난 만큼 옮김 */
        private fun caretOf(value: TextFieldValue): Int {
            val caret = value.selection.max
            val drawn = input.lines?.drawnFrom(value.text, value.selection) ?: return caret
            val range = replacement(value.text, drawn.text, drawn.selection.min)
            return when {
                caret <= range.min -> caret
                caret >= range.max -> caret + drawn.text.length - value.text.length
                else -> range.min
            }
        }

        private val shown get() = input.hidden.shown(state.annotatedString.text)

        /** 표시만 있는 마지막 줄은 커서 뒤에 공백을 그림 */
        private val tail get() = if (input.hidden.marks.lastOrNull()?.max == state.annotatedString.length) " " else ""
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

    /** 표시만 지우고 줄을 남기면 커서가 제자리로 돌아와, 알리지 않으면 키보드는 윗줄에 있다고 봄 */
    @Test
    fun the_keyboard_knows_the_caret_after_ending_a_list() {
        for (body in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>")) {
            with(Connection(body)) {
                edit("\n", input.field.text.length)
                backspace()
                type("나")
                assertEquals("가\n나", state.toText().drop(2), body)
            }
        }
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
        assertEquals("• 가\n• ", state.toText())
        backspace()
        assertEquals("• 가\n", state.toText())
        type("- ")
        assertEquals("• 가\n• ", state.toText())
        assertEquals("• 가\n", input.field.text.toString())
    }

    /** 키보드가 셈한 자리와 커서가 다르면 느린 기기에서 다음 한글이 "ㅇㅗ늘"처럼 나뉨 */
    @Test
    fun a_new_item_leaves_the_caret_where_the_keyboard_put_it() {
        for (body in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>", "<p>☑ 가</p><ul><li>나</li></ul>")) {
            with(Connection(body)) {
                edit("", input.field.text.length)
                for (letter in "\n나 다\n라") {
                    val text = "${input.field.text}$letter"
                    type("$letter")
                    assertEquals(text, input.field.text.toString(), body)
                    assertEquals(TextRange(text.length), input.field.selection, body)
                }
            }
        }
    }

    /** 첫 줄의 표시 앞에서 친 글자는 표시 뒤로 옮겨져 키보드가 조합을 놓치고 첫 자음이 빠짐 */
    @Test
    fun the_caret_does_not_stay_before_the_first_mark() {
        for (body in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>")) {
            for (from in 2..3) {
                with(Connection(body)) {
                    move(from)
                    move(0)
                    assertEquals(TextRange(2), state.selection, body)
                    type("나")
                    assertEquals(state.toText(), input.field.text.toString(), body)
                }
            }
        }
    }

    /** 조합 중에 입력칸의 글을 바꾸면 키보드가 다시 연결되어 친 글자가 빠짐 */
    @Test
    fun a_letter_before_a_check_mark_waits_for_the_keyboard() = with(Connection("<p>☐ 가</p>")) {
        outside { selection = TextRange(0) }
        edit("나", 0)
        assertEquals("나☐ 가", input.field.text.toString())
        outside { input.commitComposition() }
        assertEquals("☐ 나가", input.field.text.toString())
    }
}
