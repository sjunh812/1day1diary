package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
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

    /** 다시 저장하고 열어도 각 문단의 글과 서식이 그대로임 */
    private fun assertReopens(state: RichTextState) {
        val saved = editorToBody(state.toHtml())
        val copy = RichTextState().apply { loadBody(bodyToEditor(saved), -1, writing = false) }
        assertEquals(state.toText(), copy.toText())
        assertEquals(saved, editorToBody(copy.toHtml()))
    }

    /** 목록 칸 "오늘은"의 "은"을 고르고 두 줄을 붙여넣은 뒤 저장하고 다시 엶 */
    private fun reopenedAfterPaste(): Pair<RichTextState, EditorInput> {
        val state = RichTextState()
        state.loadBody(bodyToEditor("<ul><li>오늘은</li></ul><p>비가 왔다</p>"), 6, writing = true)
        val input = EditorInput(state, fixKeyboard = false) {}
        state.selection = TextRange(4, 5)
        input.clipboard.preparePaste(ClipboardText("가\n나다라", "가<br><b>나다</b>라"))
        val text = input.draw(state).text
        input.apply(TextFieldValue(text.substring(0, 4) + "가\n나다라" + text.substring(5), TextRange(9)))
        reopen(state)
        return state to input
    }

    @Test
    fun pastedLinesHaveBulletsBeforeAndAfterSaving() {
        val state = RichTextState().apply { setHtml("<ul><li>today</li></ul>") }
        val input = EditorInput(state)
        val at = state.annotatedString.text.indexOf('y')
        state.selection = TextRange(at)
        input.clipboard.preparePaste(ClipboardText("aa\nbb", "<b>aa<br>bb</b>"))
        val text = input.draw(state).text
        input.apply(TextFieldValue(text.replaceRange(at, at, "aa\nbb"), TextRange(at + 5)))
        assertEquals("• todaaa\n• bby", state.toText())
        assertEquals("<ul><li>toda<b>aa</b></li><li><b>bb</b>y</li></ul>", editorToBody(state.toHtml()))
        assertEquals(state.annotatedString.text.indexOf('y'), state.selection.end)
        assertReopens(state)
    }

    @Test
    fun keyboardEditInAReopenedListItemDoesNotCrash() {
        val (state, input) = reopenedAfterPaste()
        val before = input.draw(state)
        // 조합 중인 줄바꿈이 다음 칸의 표시 자리에 들어옴(무작위 시험이 찾은 입력)
        input.apply(TextFieldValue(before.text.substring(0, 6) + "\n" + before.text.substring(7), TextRange(7), TextRange(6, 7)))
        assertReopens(state)
    }

    @Test
    fun enterInAReopenedListItemKeepsTheText() {
        val (state, input) = reopenedAfterPaste()

        assertEquals(listOf("• 오늘가", "• 나다라", "비가 왔다"), state.toText().lines())

        // "나" 뒤에서 줄 바꿈
        val before = input.draw(state)
        val at = before.text.indexOf('나') + 1
        input.apply(before.copy(selection = TextRange(at)))
        input.apply(TextFieldValue(before.text.substring(0, at) + "\n" + before.text.substring(at), TextRange(at + 1)))

        assertReopens(state)
        assertEquals(listOf("• 오늘가", "• 나", "• 다라", "비가 왔다"), state.toText().lines())
    }

    /** 커서가 글머리 기호 앞이나 가운데에 있어도 줄바꿈이 다른 글자를 지우지 않음 */
    @Test
    fun enter_at_any_caret_position_keeps_every_letter() {
        val bodies =
            listOf(
                "<ul><li></li><li>한글입니다</li></ul>",
                "<p>앞</p><ul><li>첫째</li><li></li><li>둘째</li></ul>",
                "<p>앞</p><ul><li></li><li>둘째</li></ul><p>끝</p>",
                "<ul><li>첫째</li><li><b>둘</b>째</li></ul>"
            )
        for (body in bodies) {
            for (fixKeyboard in listOf(false, true)) {
                var at = 0
                while (true) {
                    val state = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = false) }
                    val input = EditorInput(state, fixKeyboard) { it() }
                    val before = input.draw(state)
                    if (at > before.text.length) break
                    input.apply(before.copy(selection = TextRange(at)))
                    val text = before.text.substring(0, at) + "\n" + before.text.substring(at)
                    input.apply(TextFieldValue(text, TextRange(at + 1)))

                    val letters = state.annotatedString.text.filter { it.isLetter() }
                    assertEquals(before.text.filter { it.isLetter() }, letters, "$body $at")
                    assertReopens(state)
                    at++
                }
            }
        }
    }

    private fun EditorInput.type(state: RichTextState, letters: String) {
        for (letter in letters) {
            val old = draw(state)
            val at = old.selection.min
            apply(TextFieldValue(old.text.substring(0, at) + letter + old.text.substring(at), TextRange(at + 1)))
        }
    }

    /** 목록 가운데 빈 줄에서 줄을 바꾸면 목록만 끝나고, 이어 쓴 글은 그 줄에 들어감 */
    @Test
    fun enter_on_an_empty_bullet_keeps_writing_on_that_line() {
        for (below in listOf(
            "<ul><li></li><li>나</li></ul>",
            "<ul><li></li></ul><p>나</p>",
            "<ul><li></li></ul><p></p><p>나</p>",
            "<ul><li></li></ul>"
        )) {
            val body = "<ul><li>가</li></ul>$below"
            for (fixKeyboard in listOf(false, true)) {
                fun opened() = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = false) }
                val start = opened().annotatedString.paragraphStyles[1].start
                val bullet = TextRange(start, start + "• ".length)
                for (at in bullet.min..bullet.max) {
                    val state = opened()
                    val input = EditorInput(state, fixKeyboard) { it() }
                    val lines = state.toText().lines()
                    input.apply(input.draw(state).copy(selection = input.hidden.shown(TextRange(at))))
                    input.type(state, "\n다라")

                    assertEquals(lines.toMutableList().apply { set(1, "다라") }, state.toText().lines(), "$body $at $fixKeyboard")
                    assertReopens(state)
                }
            }
        }
    }

    /** 커서가 글머리 기호 앞이나 가운데에 있어도 친 글자가 모두 남고 다른 글자를 지우지 않음 */
    @Test
    fun letters_typed_at_any_caret_position_are_all_kept() {
        for (body in listOf("<p>앞</p><ul><li>첫째</li><li></li><li>둘째</li></ul>", "<ul><li></li><li><b>둘</b>째</li></ul><p>끝</p>")) {
            for (fixKeyboard in listOf(false, true)) {
                val length = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = false) }.keyboardValue.text.length
                for (at in 0..length) {
                    val state = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = false) }
                    val input = EditorInput(state, fixKeyboard) { it() }
                    val before = state.keyboardValue.text.filter { it.isLetter() }
                    input.apply(input.draw(state).copy(selection = TextRange(at)))
                    input.type(state, "xyz")

                    val letters = state.annotatedString.text.filter { it.isLetter() }
                    assertEquals(before, letters.filterNot { it in "xyz" }, "$body $at $fixKeyboard")
                    assertEquals("xyz", letters.filter { it in "xyz" }, "$body $at $fixKeyboard")
                }
            }
        }
    }

    /** 라이트·다크가 바뀌면 같은 편집기에 본문을 다시 넣음. 그 뒤에도 커서 자리에서 줄이 바뀜 */
    @Test
    fun enter_breaks_at_the_caret_after_the_body_is_put_back() {
        for ((at, expected) in listOf(1 to "앞 줄 • ", 2 to "앞줄  • ")) {
            val state = RichTextState()
            repeat(2) { state.loadBody("<p>앞줄</p><ul><li></li></ul>", at, writing = true) }
            val text = state.keyboardValue.text
            state.applyKeyboardValue(TextFieldValue(text.substring(0, at) + "\n" + text.substring(at), TextRange(at + 1)))

            assertEquals(expected, state.annotatedString.text)
            assertEquals(at + 1, state.selection.min)
        }
    }

    /** 저장하고 다시 열기를 거듭해도 줄·서식이 늘거나 줄지 않음 */
    @Test
    fun reopeningAgainKeepsEveryLineAndStyle() {
        val cases =
            mapOf(
                "<ul><li>a</li><li></li><li>b</li></ul>" to "• a\n• \n• b",
                "<ul><li>a<br>b</li></ul>" to "• a\n• b",
                "<ul><li>a<br></li></ul>" to "• a\n• ",
                "<ul><li><b>a<br>b</b></li></ul>" to "• a\n• b",
                "<ul><li><span style=\"color: #ff0000\">a<br>b</span>c</li></ul>" to "• a\n• bc",
                "<p>x</p><ul><li>a<br><br>b</li></ul><p>y</p>" to "x\n• a\n• \n• b\ny",
                "<ul><li>a&amp;b<br>c&lt;d</li></ul>" to "• a&b\n• c<d"
            )
        for ((body, text) in cases) {
            val first = RichTextState().apply { loadBody(bodyToEditor(body), -1, writing = false) }
            assertEquals(text, first.toText(), body)
            val saved = editorToBody(first.toHtml())
            val second = RichTextState().apply { loadBody(bodyToEditor(saved), -1, writing = false) }
            assertEquals(saved, editorToBody(second.toHtml()), body)
            assertReopens(second)
        }
        // 색은 줄을 넘어 다음 글자로 번지지 않음
        val colored = RichTextState().apply {
            loadBody(bodyToEditor("<ul><li><span style=\"color: #ff0000\">a<br>b</span>c</li></ul>"), -1, false)
        }
        val red = "<span style=\"color: rgba(255, 0, 0, 1.0);\">"
        assertEquals("<ul><li>${red}a</span></li><li>${red}b</span>c</li></ul>", editorToBody(colored.toHtml()))
    }
}
