package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.sjhstudio.diary.core.ui.MarkIndent
import org.sjhstudio.diary.core.ui.NO_WIDTH

/** 안드로이드 키보드가 글을 바꾸자마자 바뀐 글과 커서를 아는지. 모르면 다음 한글이 자모로 나뉨 */
class KeyboardCaretTest {
    private class Connection(html: String) {
        val state = RichTextState().apply { setHtml(html) }
        val input = EditorInput(state, fixKeyboard = false)
        private val output = EditorOutput(input, mutableStateOf(MarkIndent(10.sp, 10.sp)))
        private var told = drawn(input.field.value()).selection

        /** 마지막에 알린 커서. 안드로이드는 같은 자리를 다시 알리지 않음 */
        private var sent = told

        fun edit(text: String, from: Int, to: Int = from) {
            change { enter(text, from, to).also { told = TextRange(from + text.length) } }
            // 글자는 조합 중이라 다시 그리지 않음
            if (text.isBlank()) redraw()
        }

        /**
         * [range]를 고르고 연결한 키보드나 편집 메뉴로 바꿈. 커서만 있으면 [before]와 [after]만큼 앞뒤를 지움
         * 알려 주지 않으면 화면 키보드는 아직 [range]를 고른 것으로 봄
         */
        fun key(range: TextRange, text: String, before: Int = 0, after: Int = 0) {
            change {
                pick(range)
                null
            }
            redraw()
            assertTold()
            val picked = input.field.selection
            val from = (picked.min - before).coerceAtLeast(0)
            change { enter(text, from, (picked.max + after).coerceAtMost(input.field.text.length)) }
            redraw()
            assertTold()
        }

        /** 앱이 고쳤으면 고치기 전의 글을 돌려줌 */
        private fun enter(text: String, from: Int, to: Int): TextFieldValue? {
            var entered = input.field.value()
            input.field.edit {
                replace(from, to, text)
                selection = TextRange(from + text.length)
                entered = TextFieldValue(toString(), selection)
                input.accept(this)
            }
            return entered.takeIf { it != input.field.value() }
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

        /** 손가락으로 커서를 옮김. 알려 주지 않으면 키보드는 커서가 옮겨진 것을 모름 */
        fun tap(to: Int) {
            val before = input.field.value()
            change {
                pick(TextRange(to))
                before.copy(selection = TextRange(to)).takeIf { it != input.field.value() }
            }
            assertTold()
            redraw()
            assertTold()
        }

        /** 다시 그리기 전까지 손가락으로 고름 */
        fun pick(range: TextRange) = input.field.edit {
            selection = range
            input.accept(this)
        }

        /** 키보드가 읽는 커서 앞의 글 */
        fun before() = drawn(input.field.value()).run { text.take(selection.min) }

        /** 되돌리기와 서식 단추처럼 키보드 밖에서 바꿈 */
        fun outside(edit: RichTextState.() -> Unit) {
            redraw { state.edit() }
            assertTold()
        }

        fun assertTold() = assertEquals(input.hidden.shown(state.selection), told)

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
            value().copy(selection = TextRange(drawnAt(value, value.selection.start), drawnAt(value, value.selection.end)))
        }

        /** 입력칸은 앱이 그린 커서를 쓰지 않고, 바뀐 범위의 뒤에 있던 커서만 늘어난 만큼 옮김 */
        private fun drawnAt(value: TextFieldValue, caret: Int): Int {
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
        private val tail get() = if (input.hidden.marks.lastOrNull()?.let { input.hidden.shown(it.min) } == shown.length) " " else ""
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

    /** 앱은 표시만 지우고 줄을 남김. 지울 글자가 없으면 삼성 키보드가 두 줄을 이어진 것으로 보고 윗줄 낱말을 한 번 더 넣음 */
    @Test
    fun the_keyboard_erases_one_letter_before_an_item() {
        for (body in listOf("<ul><li>가</li><li>나</li><li>다</li></ul>", "<p>☐ 가<br>☑ 나<br>☐ 다</p>")) {
            with(Connection(body)) {
                tap(input.field.text.indexOf('나'))
                assertEquals("가 $NO_WIDTH", before().drop(2), body)
                backspace()
                assertEquals("가\n나\n", state.toText().substring(2, 6), body)
                assertEquals("가 ", before().drop(2), body)
                type("하")
                assertEquals("가\n하나\n", state.toText().substring(2, 7), body)
                assertFalse(NO_WIDTH in state.toText(), body)
            }
        }
    }

    @Test
    fun the_keyboard_erases_one_letter_after_splitting_an_item() = with(Connection("<ul><li>가나</li></ul>")) {
        tap(3)
        type("\n")
        assertEquals("• 가 $NO_WIDTH", before())
        backspace()
        type("하")
        assertEquals("• 가\n하나", state.toText())
    }

    /** 치는 중에 공백을 빼면 키보드가 센 커서와 어긋나 한글이 나뉨 */
    @Test
    fun the_space_stays_until_the_caret_moves() = with(Connection("<ul><li>가</li><li>나</li><li></li></ul>")) {
        val text = input.field.text.toString()
        repeat(2) {
            tap(text.indexOf('나'))
            assertEquals(text.replace("나", "${NO_WIDTH}나"), input.field.text.toString())
            tap(input.field.text.indexOf('나') + 1)
            assertEquals(text, input.field.text.toString())
            tap(text.indexOf('나'))
            tap(text.indexOf('가') + 1)
            assertEquals(text, input.field.text.toString())
        }
        tap(text.indexOf('나'))
        type("다 ")
        assertEquals(text.replace("나", "${NO_WIDTH}다 나"), input.field.text.toString())
        type("라\n마 바")
        assertEquals("• 가\n• 다 라\n• 마 바나\n• ", state.toText())
        tap(text.indexOf('가'))
        assertEquals("• 가\n다 라\n마 바나\n", input.field.text.toString())
    }

    /** 길게 눌러 끌 때 입력칸은 끌기를 시작한 자리를 기억함. 고르는 동안 글자 수가 바뀌면 처음 누른 낱말이 빠짐 */
    @Test
    fun the_text_stays_while_picking() = with(Connection("<ul><li>가</li><li>나 다 라</li></ul>")) {
        tap(4)
        val text = input.field.text.toString()
        val from = text.indexOf('다')
        for (to in listOf(from + 1, from + 3, 3)) {
            pick(TextRange(from, to))
            input.show(state.keyboardValue)
            assertEquals(text, input.field.text.toString())
            assertEquals(TextRange(from, to), input.field.selection)
        }
        assertEquals("\n• 나 ", state.toText().substring(state.selection.min, state.selection.max))
        assertEquals("\n• 나 ", input.clipboard.copy(text.substring(3, from))?.plain)
        edit("마", 3, from)
        assertEquals("• 가마다 라", state.toText())
    }

    /** 조합 중에는 공백을 뺄 수 없어 남아 있음. 그 뒤를 눌러도 누른 자리에 커서가 있어야 함 */
    @Test
    fun a_tap_while_composing_lands_where_it_was_tapped() = with(Connection("<ul><li>가</li><li>나라</li></ul>")) {
        tap(4)
        edit("다", 5)
        assertEquals("• 가\n${NO_WIDTH}다나라", input.field.text.toString())
        pick(TextRange(7))
        assertEquals("• 가\n• 다나".length, state.selection.max)
        pick(TextRange(3, 7))
        pick(TextRange(3, 8))
        assertEquals(TextRange("• 가".length, state.toText().length), state.selection)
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

    /** 첫 줄을 지우면 편집기의 커서가 새 첫 줄의 표시 앞에 남음 */
    @Test
    fun the_caret_is_after_the_mark_once_the_first_line_is_gone() {
        for ((body, left) in listOf(
            "<p>☐ 가<br>☑ 나</p>" to "☑ 하나",
            "<ul><li>가</li><li>나</li></ul>" to "• 하나"
        )) {
            for (from in listOf(0, 2)) {
                with(Connection(body)) {
                    pick(TextRange(from, 4))
                    edit("", input.field.selection.min, input.field.selection.max)
                    assertEquals(TextRange(2), input.field.selection, "$body $from")
                    assertTold()
                    type("하")
                    assertEquals(left, state.toText(), "$body $from")
                }
            }
        }
    }

    /** 첫 줄을 지우며 다음 줄의 체크를 옮겨 그리면 지운 것을 알리지 못함. 삼성 키보드는 이어 친 글자로 다음 줄을 덮음 */
    @Test
    fun the_keyboard_knows_the_caret_after_keys_from_another_keyboard() {
        val wrong = listOf(
            "<p>☐ 가<br>☑ 나<br>☐ 다</p>",
            "<p>☑ 가<br>☐ 나<br>글<br>☐ </p>",
            "<ul><li>가</li><li>나</li><li></li></ul><p>글</p>",
            "<p>글</p><ul><li>가</li><li>나 다</li></ul>"
        ).flatMap { body ->
            val length = Connection(body).input.field.text.length
            val ranges = (0..length).flatMap { from -> (from..length).map { TextRange(from, it) } }
            ranges.flatMap { range ->
                val keys = listOf("", "\n", "a", " ").associate<String, String, Connection.() -> Unit> { "'$it'" to { key(range, it) } }
                val erasers = mapOf<String, Connection.() -> Unit>(
                    "지우기" to { key(range, "", before = 1) },
                    "Delete" to { key(range, "", after = 1) }
                )
                (if (range.collapsed) keys + erasers else keys)
                    .filter { (_, press) -> runCatching { Connection(body).press() }.isFailure }
                    .map { (name, _) -> "$body $range $name" }
            }
        }
        assertEquals(emptyList(), wrong)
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

    @Test
    fun reopening_at_the_first_mark_keeps_the_composing_letter_after_it() {
        for (html in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>")) {
            with(Connection(html)) {
                outside { loadBody(html, caret = 0, writing = false) }
                assertEquals(TextRange(2), input.field.selection)
                type("ㅎ")
                edit("하", 2, 3)
                edit("한", 2, 3)
                assertEquals("한가", state.toText().drop(2))
                assertEquals(state.toText(), input.field.text.toString())
            }
        }
    }

    @Test
    fun replacing_the_space_before_an_item_removes_the_mark_before_composing() {
        for (body in listOf("<ul><li>가</li><li>나</li></ul>", "<p>☐ 가<br>☐ 나</p>")) {
            with(Connection(body)) {
                tap(input.field.text.indexOf('나'))
                val at = input.field.selection.min - 1
                assertEquals(NO_WIDTH.single(), input.field.text[at])
                edit("ㅎ", at, at + 1)
                edit("하", at, at + 1)
                edit("한", at, at + 1)
                assertEquals("가\n한나", state.toText().drop(2))
                assertFalse(NO_WIDTH in state.toText())
            }
        }
    }

    @Test
    fun one_undo_brings_back_the_mark_erased_with_the_first_letter() = with(Connection("<ul><li>가</li><li>나</li></ul>")) {
        tap(input.field.text.indexOf('나'))
        val at = input.field.selection.min - 1
        val before = state.toText()
        edit("ㅎ", at, at + 1)
        outside { history.undo() }
        assertEquals(before, state.toText())
    }

    /** 첫 줄의 표시는 입력칸에도 있어 표시의 공백을 지우며 글자가 옴 */
    @Test
    fun replacing_the_space_of_the_first_mark_keeps_the_letter_before_the_text() {
        for (html in listOf("<ul><li>가나</li></ul>", "<p>☐ 가나</p>")) {
            with(Connection(html)) {
                tap(2)
                edit("ㅎ", 1, 2)
                assertEquals("ㅎ가나", state.toText(), html)
            }
        }
    }

    @Test
    fun erasing_a_new_item_and_composing_in_the_same_edit_keeps_the_line_break() {
        for (html in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>")) {
            with(Connection(html)) {
                edit("\n", input.field.text.length)
                val at = input.field.selection.min - 1
                edit("ㅎ", at, at + 1)
                edit("하", at, at + 1)
                edit("한", at, at + 1)
                assertEquals("가\n한", state.toText().drop(2))
            }
        }
    }

    @Test
    fun recomposing_two_letters_after_ending_a_list_preserves_the_new_line() {
        for (html in listOf("<ul><li>가</li></ul>", "<p>☐ 가</p>")) {
            with(Connection(html)) {
                edit("\n", input.field.text.length)
                val at = input.field.selection.min - 1
                edit("ㅎ", at, at + 1)
                edit("ㅏ", at + 1)
                edit("하", at, at + 2)
                edit("한", at, at + 1)
                assertEquals("가\n한", state.toText().drop(2))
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
