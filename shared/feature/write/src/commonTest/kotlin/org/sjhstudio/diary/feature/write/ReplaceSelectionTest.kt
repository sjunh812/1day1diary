package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.sjhstudio.diary.core.model.richtext.editorToBody
import org.sjhstudio.diary.core.model.richtext.toPlainText

/** 고른 글을 지우거나 바꿔도 남은 글의 순서와 줄이 그대로이고, 커서는 바꾼 글 바로 뒤에 있음 */
class ReplaceSelectionTest {
    private val bodies = listOf(
        "<p>ab</p><p></p><p>cd</p><p>e</p>",
        "<ul><li>ab</li><li>c</li><li></li><li>e</li></ul>",
        "<p>ab</p><ul><li>cd</li><li>e</li></ul><p>f</p>",
        "<ul><li>ab</li><li>c</li></ul><p></p><p>d</p><ul><li>e</li><li></li></ul>",
        "<ul><li>a</li></ul><p>bcd</p><p>e f</p><ul><li>gh</li></ul><p>i j</p>"
    )

    private fun state(html: String) = RichTextState().apply { setHtml(html) }

    private fun RichTextState.lineText() = KeyboardLines(this).shown(keyboardValue).text

    /** 글머리와 띄어쓰기를 뺀 글. 글머리는 이웃한 줄에 따라 붙거나 빠짐 */
    private fun String.letters() = replace("•", "").replace(" ", "")

    private fun RichTextState.replace(range: TextRange, text: ClipboardText, pastes: Boolean, fixKeyboard: Boolean) {
        val input = EditorInput(this, fixKeyboard) {}
        selection = range
        if (pastes) {
            input.clipboard.preparePaste(text)
        }
        val held = input.draw(this).text
        input.apply(TextFieldValue(held.replaceRange(range.min, range.max, text.plain), TextRange(range.min + text.plain.length)))
    }

    private fun check(body: String, range: TextRange, text: ClipboardText, pastes: Boolean, fixKeyboard: Boolean) {
        val state = state(body)
        val old = state.lineText()
        val before = state.toHtml()
        state.replace(range, text, pastes, fixKeyboard)
        val new = state.lineText()
        val at = state.selection.min
        val case = "[${old.take(range.min)}<${old.substring(range.min, range.max)}>${old.drop(range.max)}] ${text.plain}"
        assertEquals((old.take(range.min) + text.plain).letters(), new.take(at).letters(), case)
        assertEquals(old.drop(range.max).letters(), new.drop(at).letters(), case)

        val after = state.toHtml()
        if (after == before) return
        state.history.undo()
        assertEquals(before, state.toHtml(), case)
        state.history.redo()
        assertEquals(after, state.toHtml(), case)
        assertEquals(TextRange(at), state.selection, case)
    }

    private fun rangesOf(body: String): List<TextRange> {
        val length = state(body).lineText().length
        return (0..length).flatMap { start -> (start + 1..length).map { TextRange(start, it) } }
    }

    @Test
    fun deleting_and_typing_over_any_selection_keeps_the_rest() {
        for (body in bodies) {
            for (range in rangesOf(body)) {
                // 고른 글의 끝 글자와 같은 글자를 치면 글만 견주어서는 어디가 바뀌었는지 알 수 없음
                val last = state(body).lineText().substring(range.min, range.max).trim('•', ' ', '\n').takeLast(1)
                for (typed in setOf("", "x", last)) check(body, range, ClipboardText(typed, ""), pastes = false, fixKeyboard = false)
            }
        }
    }

    /** 한글은 조합 중인 자리를 잃으면 자모가 나뉨 */
    @Test
    fun a_syllable_typed_over_a_whole_item_stays_composing() {
        val state = state("<ul><li>하나</li></ul><p>둘</p>")
        val picked = state.lineText().indexOf('하')
        state.selection = TextRange(picked, picked + 3)
        val input = EditorInput(state, fixKeyboard = false)
        val composing = TextFieldValue("• ㅎ둘", TextRange(picked + 1), TextRange(picked, picked + 1))
        input.apply(composing)
        assertEquals("ㅎ둘", state.lineText())
        val next = input.lines!!.receive(composing.copy(text = "• 하둘"))
        assertEquals(TextRange(0, 1), next.composition)
        assertEquals("하둘", next.text)
        assertEquals(TextRange(1), state.selection)
    }

    /** 한 줄 안에서 덮어 칠 때와 같이 고른 첫 글자의 서식을 이음 */
    @Test
    fun typing_over_lines_keeps_the_style_of_the_first_letter() {
        for ((body, expected) in listOf(
            "<p>가<b>나</b></p><p>다라</p>" to "<p>가<b>x</b>라</p>",
            "<p>가나</p><p><b>다라</b></p>" to "<p>가x<b>라</b></p>",
            "<ul><li><b>가나</b></li><li>다라</li></ul>" to "<ul><li><b>가x</b>라</li></ul>"
        )) {
            val state = state(body)
            val text = state.lineText()
            state.replace(TextRange(text.indexOf('나'), text.indexOf('라')), ClipboardText("x", ""), pastes = false, fixKeyboard = false)
            assertEquals(expected, state.toHtml(), body)
        }
        val items = state("<ul><li><b>가</b></li><li>나</li></ul>")
        items.replace(TextRange(0, items.lineText().length), ClipboardText("x", ""), pastes = false, fixKeyboard = false)
        assertEquals("<p><b>x</b></p>", items.toHtml())
    }

    @Test
    fun pasting_over_any_selection_keeps_the_rest() = repeat(ROUNDS) { seed ->
        val random = Random(seed)
        val body = bodies.random(random)
        val ranges = rangesOf(body)
        val copied = state(body).textIn(ranges.random(random))
        // 줄바꿈 하나를 빈 글머리에 붙여넣으면 줄을 바꾼 것과 같이 목록이 끝남
        if (copied.plain == "\n") return@repeat
        check(body, ranges.random(random), copied, pastes = true, fixKeyboard = random.nextBoolean())
    }

    @Test
    fun pasting_a_copied_selection_back_changes_nothing() {
        val body = "<p>ab</p><p></p><p><b>cd</b></p><p>e</p>"
        for (range in rangesOf(body)) {
            val state = state(body)
            state.replace(range, state.textIn(range), pastes = true, fixKeyboard = false)
            assertEquals(state(body).toHtml(), state.toHtml(), "$range")
        }
    }

    /** 메뉴가 뜨면 클립보드를 미리 읽음. 복사한 글을 고른 채 다른 곳을 눌러도 붙여넣기가 아님 */
    @Test
    fun moving_the_caret_off_the_copied_text_is_not_a_paste() {
        val state = state("<p>하나 둘</p>")
        val copied = state.textIn(TextRange(0, 2))
        state.selection = TextRange(0, 2)
        val input = EditorInput(state)
        input.clipboard.preparePaste(copied)
        input.apply(input.draw(state).copy(selection = TextRange(4)))
        assertEquals(TextRange(4), state.selection)
        assertFalse(state.history.canUndo)
    }

    /** 글머리까지 골라 줄째 바꾸면 목록인 줄만 목록으로 남음 */
    @Test
    fun pasting_copied_lines_back_keeps_which_lines_are_items() {
        val body = "<ul><li>ab</li><li>c</li></ul><p>d</p><p></p><ul><li>e</li><li>f</li></ul>"
        val text = state(body).lineText()
        val starts = text.indices.filter { it == 0 || text[it - 1] == '\n' }
        for (start in starts.filter { text[it] == '•' }) {
            for (end in (starts + text.indices.filter { text[it] == '\n' } + text.length).filter { it > start }) {
                val state = state(body)
                val range = TextRange(start, end)
                state.replace(range, state.textIn(range), pastes = true, fixKeyboard = false)
                assertEquals(state(body).toHtml(), state.toHtml(), "[${text.substring(start, end)}]")
            }
        }
    }

    /** 줄바꿈까지 고른 줄을 옮기면 줄째 옮겨짐 */
    @Test
    fun a_copied_line_break_is_pasted_too() {
        for ((body, expected) in listOf(
            "<p>하나</p><p>둘</p>" to "하나\n하나\n둘",
            "<ul><li>하나</li><li>둘</li></ul>" to "• 하나\n• 하나\n• 둘"
        )) {
            val next = state(body).lineText().indexOf('\n') + 1
            for (at in listOf(0, next)) {
                val state = state(body)
                state.replace(TextRange(at), state.textIn(TextRange(0, next)), pastes = true, fixKeyboard = false)
                assertEquals(expected, state.lineText(), "$body $at")
            }
        }
    }

    /** 붙여넣은 앞줄만 목록으로 바꿨는데 저장하고 다시 열면 뒷줄도 목록이 되던 것 */
    @Test
    fun a_pasted_line_made_into_an_item_leaves_the_next_line() {
        val state = state("<p></p>")
        state.replace(TextRange(0), ClipboardText("하나\n둘", "하나<br>둘"), pastes = true, fixKeyboard = false)
        state.selection = TextRange(1)
        state.toggleUnorderedList()
        assertEquals("• 하나\n둘", state.lineText())
        assertEquals("<ul><li>하나</li></ul><p>둘</p>", editorToBody(state.toHtml()))
    }

    @Test
    fun empty_lines_and_items_are_copied() {
        val lines = state("<p>a</p><p></p><p>b</p>").textIn(TextRange(0, 3))
        assertEquals("a\n\n", lines.plain)
        assertEquals("a<br><br>", lines.html)
        val state = state("<ul><li>a</li><li></li><li>b</li></ul>")
        val items = state.textIn(TextRange(0, state.annotatedString.text.length))
        assertEquals("• a\n• \n• b", items.plain)
        assertEquals("• a<br>• <br>• b", items.html)
        assertEquals("• a\n• \n• b", toPlainText(items.html))
    }

    private companion object {
        const val ROUNDS = 1500
    }
}
