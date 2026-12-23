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
import androidx.compose.ui.text.TextRange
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
                val end = input.hidden.shown(input.state.annotatedString.length)
                val layout = assertNotNull(input.layout())
                assertEquals(0f, layout.getCursorRect(end).left, body)
                assertEquals(end, layout.layoutInput.text.length)
            }
        }
    }

    /** 글자가 없는 마지막 항목에서 커서가 글머리나 체크 칸 위에 겹치면 글자를 칠 때 밀림 */
    @Test
    fun the_caret_of_an_empty_item_waits_after_the_mark() {
        for (body in listOf("<ul><li>가</li><li></li></ul>", "<p>☐ 가<br>☐ </p>", "<ul><li>가<ul><li></li></ul></li></ul>")) {
            onBoth(body) { input ->
                runOnIdle { input.state.selection = TextRange(input.state.annotatedString.length) }
                waitForIdle()
                val empty = caret(input)
                press(input, "나")
                val typed = input.layout()?.getHorizontalPosition(input.hidden.shown(input.state.selection.max) - 1, true)
                assertEquals(typed, empty?.left, body)
                assertEquals(1, caretLine(input), body)
            }
        }
    }

    /** 줄 앞 표시를 빼고 넘기는 안드로이드도 표시가 있을 때와 글자 자리가 같음. 하위 목록은 글머리 모양이 다름 */
    @Test
    fun letters_stay_in_place_without_the_marks() {
        for (body in BODIES + "<ul><li>가<ul><li>나나나나나나<ul><li>다</li></ul></li></ul></li></ul>") {
            val places = ArrayList<List<Pair<Char, Float>>>()
            onBoth(body) { input ->
                val layout = assertNotNull(input.layout())
                val text = layout.layoutInput.text.text
                places += text.indices.filter { text[it] in '가'..'힣' }.map { text[it] to layout.getHorizontalPosition(it, true) }
            }
            for ((without, with) in places[0].zip(places[1])) {
                assertEquals(with.first, without.first, body)
                assertEquals(with.second, without.second, 1f, "$body ${with.first}")
            }
            assertEquals(places[1].size, places[0].size, body)
        }
    }

    /** 줄 앞 표시를 빼고 그려도 글이 표시를 둔 줄과 나란함 */
    @Test
    fun text_after_a_hidden_mark_keeps_its_place() {
        for (body in listOf("<ul><li>가</li><li>가</li></ul>", "<p>☐ 가<br>☑ 가</p>")) {
            onBoth(body) { input ->
                val layout = assertNotNull(input.layout())
                val lefts = layout.layoutInput.text.text.indices
                    .filter { layout.layoutInput.text.text[it] == '가' }
                    .map { layout.getHorizontalPosition(it, usePrimaryDirection = true) }
                assertEquals(2, lefts.size)
                assertEquals(lefts[0], lefts[1], 1f, body)
            }
        }
    }

    private fun ComposeUiTest.press(input: EditorInput, text: String) {
        onNodeWithTag(EDITOR).performTextInput(text)
        waitForIdle()
        assertEquals(input.hidden.shown(input.state.selection), input.field.selection)
    }

    private fun caret(input: EditorInput) = input.layout()?.getCursorRect(input.hidden.shown(input.state.selection.max))

    private fun caretLine(input: EditorInput): Int? = caret(input)?.let { input.layout()?.getLineForVerticalPosition(it.center.y) }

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
