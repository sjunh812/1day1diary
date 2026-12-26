package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals

/** 연결한 키보드의 위아래 키. 짧은 줄로 가면 그 줄 끝에 커서가 놓여야 함 */
@OptIn(ExperimentalTestApi::class)
class LineKeysUiTest {
    @Test
    fun up_reaches_a_shorter_line_from_every_column() = editing("<p>12</p><p>3456789</p>") { state, _ ->
        val second = "12 ".length
        for (column in 0..7) {
            caret(state, second + column)
            keys { pressKey(Key.DirectionUp) }
            assertEquals(TextRange(minOf(column, 2)), state.selection, "$column")
        }
    }

    @Test
    fun down_reaches_a_shorter_line_from_every_column() = editing("<p>3456789</p><p>12</p><p>3456789</p>") { state, _ ->
        val second = "3456789 ".length
        for (column in 0..7) {
            caret(state, column)
            keys { pressKey(Key.DirectionDown) }
            assertEquals(TextRange(second + minOf(column, 2)), state.selection, "$column")
        }
    }

    @Test
    fun the_column_is_kept_across_short_and_empty_lines() = editing("<p>3456789</p><p></p><p>12</p><p>3456789</p>") { state, _ ->
        val last = "3456789  12 ".length
        caret(state, last + 5)
        val stops = List(3) {
            keys { pressKey(Key.DirectionUp) }
            state.selection
        }
        assertEquals(listOf(TextRange(last - 1), TextRange("3456789 ".length), TextRange(5)), stops)
        repeat(3) { keys { pressKey(Key.DirectionDown) } }
        assertEquals(TextRange(last + 5), state.selection)
    }

    @Test
    fun a_caret_moved_sideways_starts_a_new_column() = editing("<p>3456789</p><p>12</p><p>3456789</p>") { state, _ ->
        caret(state, 6)
        keys { pressKey(Key.DirectionDown) }
        caret(state, "3456789 1".length)
        keys { pressKey(Key.DirectionDown) }
        assertEquals(TextRange("3456789 12 3".length), state.selection)
    }

    @Test
    fun shift_keeps_where_the_selection_started() = editing("<p>12</p><p>3456789</p><p>12</p>") { state, _ ->
        val start = "12 34567".length
        caret(state, start)
        keys { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionUp) } }
        assertEquals(TextRange(start, 2), state.selection)
        repeat(2) { keys { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } } }
        assertEquals(TextRange(start, "12 3456789 12".length), state.selection)
    }

    @Test
    fun another_key_pressed_while_up_is_held_does_not_move_the_caret() = editing("<p>1</p><p>2</p><p>3</p>") { state, _ ->
        caret(state, "1 2 3".length)
        keys { withKeyDown(Key.DirectionUp) { pressKey(Key.F1) } }
        assertEquals(TextRange("1 2".length), state.selection)
    }

    @Test
    fun page_keys_reach_the_first_and_last_line() = editing("<p>12</p><p>3456789</p><p>12</p><p>3456789</p>") { state, _ ->
        caret(state, state.annotatedString.text.length)
        keys { pressKey(Key.PageUp) }
        assertEquals(TextRange(2), state.selection)
        keys { pressKey(Key.PageDown) }
        assertEquals(TextRange(state.annotatedString.text.length), state.selection)
    }

    @Test
    fun up_reaches_a_line_wrapped_without_a_space() = editing("<p>${"8".repeat(40)}</p>") { state, input ->
        caret(state, 40)
        repeat(9) {
            val line = input.lineOf(state.selection.end)
            if (line == 0) return@editing
            keys { pressKey(Key.DirectionUp) }
            assertEquals(line - 1, input.lineOf(state.selection.end))
        }
    }

    @Test
    fun a_bullet_line_keeps_the_caret_after_the_bullet() = editing("<ul><li>1</li><li>2222</li></ul>") { state, _ ->
        caret(state, state.annotatedString.text.length)
        keys { pressKey(Key.DirectionUp) }
        assertEquals(TextRange("• 1".length), state.selection)
    }

    @Test
    fun an_empty_bullet_and_typed_spaces_belong_to_their_line() {
        editing("<ul><li></li><li>2222</li></ul>") { state, _ ->
            caret(state, state.annotatedString.text.length)
            keys { pressKey(Key.DirectionUp) }
            assertEquals(TextRange("• ".length), state.selection)
        }
        editing("<p>1</p><p>3456789</p>") { state, input ->
            caret(state, 1)
            runOnIdle { input.apply(TextFieldValue("1   3456789", TextRange(3))) }
            waitForIdle()
            caret(state, state.annotatedString.text.length)
            keys { pressKey(Key.DirectionUp) }
            assertEquals(TextRange("1  ".length), state.selection)
        }
    }

    /** iOS는 앱이 키를 처리해도 커서를 스스로 옮김. 줄 사이 공백까지 세어 가려던 줄 다음 줄 맨 앞을 넘김 */
    @Test
    fun ios_moves_land_at_the_end_of_the_shorter_line() = editing("<p>12</p><p>3456789</p><p></p><p>3456789</p>", ios = true) {
            state,
            input
        ->
        val second = "12 ".length
        val fourth = "12 3456789  ".length
        for ((from, sent, expected) in listOf(
            Triple(TextRange(second + 5), TextRange(second), TextRange(2)),
            Triple(TextRange(second), TextRange(0), TextRange(0)),
            Triple(TextRange(1), TextRange(0), TextRange(0)),
            Triple(TextRange(fourth + 5), TextRange(fourth), TextRange(fourth - 1)),
            Triple(TextRange(second + 5), TextRange(second, second + 5), TextRange(2, second + 5)),
            Triple(TextRange(second + 5, second + 7), TextRange(second, second + 5), TextRange(2, second + 5))
        )) {
            assertEquals(expected, sentByIos(Key.DirectionUp, from, sent, state, input), "$from")
        }
        assertEquals(TextRange(second), sentByIos(Key.MoveHome, TextRange(second + 5), TextRange(second), state, input))
    }

    @Test
    fun ios_moves_down_stop_before_the_next_line() = editing("<p>12345</p><p>12</p><p></p>", ios = true) { state, input ->
        val second = "12345 ".length
        val last = "12345 12 ".length
        for ((from, sent, expected) in listOf(
            Triple(TextRange(4), TextRange(last), TextRange(last - 1)),
            Triple(TextRange(1), TextRange(second + 1), TextRange(second + 1)),
            Triple(TextRange(0), TextRange(second), TextRange(second)),
            Triple(TextRange(second + 1), TextRange(last), TextRange(last)),
            Triple(TextRange(2, 4), TextRange(2, last), TextRange(2, last - 1))
        )) {
            assertEquals(expected, sentByIos(Key.DirectionDown, from, sent, state, input), "$from")
        }
    }

    /** 메뉴의 [전체 선택]은 키 없이 선택만 바꿈 */
    @Test
    fun ios_select_all_after_an_arrow_key_keeps_every_line() = editing("<p>1</p><p>2</p><p>3</p><p>4</p>", ios = true) { state, input ->
        val all = TextRange(0, "1 2 3 4".length)
        assertEquals(all, sentByIos(Key.DirectionDown, TextRange(0), all, state, input))
        assertEquals(all, sentByIos(Key.DirectionUp, TextRange(all.end), all, state, input))
    }

    private fun ComposeUiTest.sentByIos(key: Key, from: TextRange, sent: TextRange, state: RichTextState, input: EditorInput): TextRange {
        runOnIdle { state.selection = from }
        // 빨리 치면 키를 뗀 뒤에 커서를 옮김
        keys { pressKey(key) }
        runOnIdle { state.selection = from }
        runOnIdle { input.apply(TextFieldValue(state.annotatedString.text, sent)) }
        waitForIdle()
        assertEquals(state.selection, input.field.selection)
        return state.selection
    }

    private fun editing(body: String, ios: Boolean = false, block: ComposeUiTest.(RichTextState, EditorInput) -> Unit) = runComposeUiTest {
        val state = RichTextState().apply { setHtml(body) }
        val input = EditorInput(state, fixKeyboard = ios) { it() }
        setContent {
            DiaryRichEditor(
                input = input,
                readOnly = false,
                textStyle = TextStyle(fontSize = 24.sp),
                cursorBrush = SolidColor(Color.Black),
                onTextLayout = {},
                modifier = Modifier.width(200.dp).testTag(EDITOR)
            )
        }
        onNodeWithTag(EDITOR).performClick()
        waitForIdle()
        block(state, input)
    }

    private fun ComposeUiTest.caret(state: RichTextState, at: Int) {
        runOnIdle { state.selection = TextRange(at) }
        waitForIdle()
    }

    private fun ComposeUiTest.keys(press: KeyInjectionScope.() -> Unit) {
        onNodeWithTag(EDITOR).performKeyInput(press)
        waitForIdle()
    }

    private fun EditorInput.lineOf(offset: Int) = checkNotNull(layout()).getLineForOffset(offset)

    private companion object {
        const val EDITOR = "editor"
    }
}
