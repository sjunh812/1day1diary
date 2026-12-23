package org.sjhstudio.diary.feature.write

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 줄 오른쪽 빈 곳을 누르면 얼마나 오래 누르든 그 줄 끝에 커서가 놓여야 함 */
@OptIn(ExperimentalTestApi::class)
class PressedLineUiTest {
    private lateinit var layout: TextLayoutResult

    @Test
    fun a_long_press_past_a_line_stays_on_that_line() = editing("<p>하나</p><p>둘</p>") { state ->
        press(LONG) { pastLine(0) }
        assertEquals(TextRange(2), state.selection)
    }

    @Test
    fun a_slow_tap_past_a_line_stays_on_that_line() = editing("<p>하나</p><p>둘</p>") { state ->
        press(SLOW) { pastLine(0) }
        assertEquals(TextRange(2), state.selection)
    }

    @Test
    fun a_long_press_past_a_list_item_stays_before_the_next_bullet() = editing("<ul><li>하나</li><li>둘</li></ul>") { state ->
        press(LONG) { pastLine(0) }
        assertEquals(TextRange("• 하나".length), state.selection)
    }

    @Test
    fun a_long_press_past_an_empty_bullet_stays_on_it() = editing("<ul><li>하나</li><li></li></ul><p>둘</p>") { state ->
        press(LONG) { pastLine(1) }
        assertEquals(TextRange("• 하나 • ".length), state.selection)
    }

    @Test
    fun a_held_finger_moves_the_caret_line_by_line() = editing("<p>하나</p><p>둘</p><p>셋</p>") { state ->
        onNodeWithTag(EDITOR).performTouchInput {
            down(pastLine(0))
            advanceEventTime(LONG)
            moveTo(pastLine(1))
        }
        waitForIdle()
        assertEquals(TextRange("하나 둘".length), state.selection)
        onNodeWithTag(EDITOR).performTouchInput {
            moveTo(pastLine(0))
            up()
        }
        waitForIdle()
        assertEquals(TextRange(2), state.selection)
    }

    @Test
    fun pressing_the_start_of_a_line_puts_the_caret_there() = editing("<p>하나</p><p>둘</p>") { state ->
        press(LONG) { Offset(0f, middleOf(1)) }
        assertEquals(TextRange("하나 ".length), state.selection)
    }

    @Test
    fun a_caret_moved_without_a_finger_reaches_the_next_line() = editing("<p>하나</p><p>둘</p>") { state ->
        press(LONG) { pastLine(0) }
        val next = "하나 ".length
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.SetSelection) { assertTrue(it(next, next, false)) }
        waitForIdle()
        assertEquals(TextRange(next), state.selection)
    }

    private fun editing(body: String, block: ComposeUiTest.(RichTextState) -> Unit) = runComposeUiTest {
        val state = RichTextState()
        state.setHtml(body)
        val input = EditorInput(state)
        setContent {
            DiaryRichEditor(
                input = input,
                readOnly = false,
                textStyle = TextStyle(fontSize = 24.sp),
                cursorBrush = SolidColor(Color.Black),
                onTextLayout = { layout = it },
                modifier = Modifier.testTag(EDITOR)
            )
        }
        onNodeWithTag(EDITOR).performClick()
        waitForIdle()
        runOnIdle { state.selection = TextRange(0) }
        mainClock.advanceTimeBy(LONG)
        waitForIdle()
        block(state)
    }

    private fun ComposeUiTest.press(millis: Long, at: TouchInjectionScope.() -> Offset) {
        onNodeWithTag(EDITOR).performTouchInput {
            down(at())
            advanceEventTime(millis)
            up()
        }
        waitForIdle()
    }

    private fun TouchInjectionScope.pastLine(line: Int) = Offset(right - 1f, middleOf(line))

    private fun middleOf(line: Int) = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2

    private companion object {
        const val EDITOR = "editor"

        /** 라이브러리가 커서를 고쳐 주는 0.3초는 지났고 길게 누르기는 아닌 시간 */
        const val SLOW = 350L
        const val LONG = 1_000L
    }
}
