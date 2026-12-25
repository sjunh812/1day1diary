package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.launch

/** 커서와 선택을 옮길 때 본문이 필요한 만큼만 움직여야 함. 마흔 줄 가운데 열 줄쯤 보임 */
@OptIn(ExperimentalTestApi::class)
class EditorFollowUiTest {
    private val scroll = ScrollState(0)
    private val state = RichTextState()
    private var drawn by mutableStateOf<TextLayoutResult?>(null)
    private val layout get() = checkNotNull(drawn)
    private val reveal = BringIntoViewRequester()
    private var startWriting = {}
    private var color by mutableStateOf(Color.Black)
    private var margin = 0f
    private var bar = 0f

    @Test
    fun dragging_the_selection_along_visible_lines_does_not_scroll() = editing {
        val last = lastVisibleLine()
        select(startOf(last), startOf(last) + 1)
        select(startOf(last), startOf(last) + 3)
        select(startOf(last - 1), startOf(last) + 3)
        assertEquals(0, scroll.value)
    }

    @Test
    fun moving_the_caret_to_a_visible_line_does_not_scroll() = editing {
        select(startOf(lastVisibleLine()))
        assertEquals(0, scroll.value)
    }

    @Test
    fun select_all_does_not_scroll() = editing {
        for (before in listOf(TextRange(0), TextRange(0, 3), TextRange(6, 9))) {
            select(before.start, before.end)
            select(0, layout.layoutInput.text.length)
            assertEquals(0, scroll.value, "$before")
        }
    }

    @Test
    fun a_selection_reaching_a_hidden_line_shows_just_that_line() = editing {
        val hidden = lastVisibleLine() + 1
        select(0, 3)
        select(0, startOf(hidden) + 1)
        assertNear(layout.getLineBottom(hidden) - visibleHeight(), scroll.value)
    }

    @Test
    fun writing_near_the_bottom_leaves_room() = editing {
        val last = lastVisibleLine()
        select(startOf(last))
        onNodeWithTag(EDITOR).performTextInput("a")
        waitForIdle()
        assertNear(layout.getLineBottom(last) + margin - visibleHeight(), scroll.value)
    }

    // 앞 글자와 폭이 같은 글자를 끼우면 옛 배치의 다음 자리와 새 배치의 커서 자리가 겹침
    @Test
    fun a_letter_as_wide_as_the_next_one_still_leaves_room() = editing {
        val last = lastVisibleLine()
        select(startOf(last))
        onNodeWithTag(EDITOR).performTextInput("l")
        waitForIdle()
        assertNear(layout.getLineBottom(last) + margin - visibleHeight(), scroll.value)
    }

    @Test
    fun pasting_a_long_paragraph_that_fits_does_not_scroll() = editing {
        select(startOf(1))
        onNodeWithTag(EDITOR).performTextInput("가".repeat(110))
        waitForIdle()
        assertTrue(layout.getCursorRect(state.selection.max).bottom + margin < visibleHeight())
        assertEquals(0, scroll.value)
    }

    // 안드로이드는 커서가 항목 맨 앞에 오면 입력칸에만 폭 없는 공백을 넣음
    @Test
    fun moving_the_caret_to_the_start_of_a_list_item_does_not_scroll() = editing(android = true, list = true) {
        val last = lastVisibleLine()
        for (line in listOf(last, last - 1, last)) {
            val old = layout
            onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.SetSelection) {
                assertTrue(it(startOf(line), startOf(line), false))
            }
            waitForIdle()
            assertTrue(layout !== old)
            assertEquals(0, scroll.value)
        }
    }

    // 한글 조합이 끝나면 글은 그대로여도 배치를 새로 만듦
    @Test
    fun moving_the_caret_with_a_new_layout_of_the_same_text_does_not_scroll() = editing {
        val old = layout
        val target = startOf(lastVisibleLine())
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.SetSelection) {
            color = Color.Red
            assertTrue(it(target, target, false))
        }
        waitForIdle()
        assertTrue(layout !== old)
        assertEquals(TextRange(target), state.selection)
        assertEquals(0, scroll.value)
    }

    // iOS는 누른 자리로 커서를 옮기기 전에 초점부터 받음
    @Test
    fun touching_a_line_after_scrolling_away_from_the_caret_does_not_scroll() = editing(focused = false) {
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(LINES / 2)) }
        waitForIdle()
        val seen = scroll.value
        assertTrue(seen > 0)
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(seen, scroll.value)
        select(startOf(LINES / 2 + 2))
        assertEquals(seen, scroll.value)
    }

    @Test
    fun writing_again_shows_a_caret_out_of_sight() = editing(focused = false) {
        select(startOf(LINES / 2))
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(0, scroll.value)
        startWriting()
        waitForIdle()
        assertNear(layout.getLineBottom(LINES / 2) + margin - visibleHeight(), scroll.value)
    }

    @Test
    fun undoing_returns_to_the_changed_line() = editing {
        select(startOf(LINES / 2))
        onNodeWithTag(EDITOR).performTextInput("가")
        select(0)
        assertEquals(0, scroll.value)
        state.history.undo()
        waitForIdle()
        val caret = layout.getCursorRect(state.selection.max)
        assertTrue(caret.top >= scroll.value && caret.bottom <= scroll.value + visibleHeight(), "$caret ${scroll.value}")
    }

    private fun lastVisibleLine() = (0 until layout.lineCount).last { layout.getLineBottom(it) <= visibleHeight() }

    private fun visibleHeight() = scroll.viewportSize - bar

    private fun startOf(line: Int) = layout.getLineStart(line)

    private fun assertNear(expected: Float, actual: Int) = assertTrue(actual - expected in -1f..1f, "$expected 자리여야 하는데 $actual")

    private fun ComposeUiTest.select(start: Int, end: Int = start) {
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.SetSelection) { assertTrue(it(start, end, false)) }
        waitForIdle()
        assertEquals(TextRange(start, end), state.selection)
    }

    private fun editing(focused: Boolean = true, android: Boolean = false, list: Boolean = false, block: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            val lines = (1..LINES).map { "line$it" }
            state.setHtml(if (list) lines.joinToString("", "<ul>", "</ul>") { "<li>$it</li>" } else lines.joinToString("") { "<p>$it</p>" })
            val input = EditorInput(state, fixKeyboard = !android)
            with(density) {
                margin = 56.dp.toPx()
                bar = BAR.toPx()
            }
            setContent {
                val viewport = rememberEditorViewport(scroll, 56.dp, top = 0.dp, bottom = BAR)
                val scope = rememberCoroutineScope()
                startWriting = { scope.launch { reveal.showCaret(input, viewport) } }
                EditorScrollArea(viewport, Modifier.fillMaxWidth().height(400.dp)) {
                    DiaryRichEditor(
                        input = input,
                        readOnly = false,
                        textStyle = TextStyle(color = color, fontSize = 20.sp, lineHeight = 30.sp),
                        cursorBrush = SolidColor(Color.Black),
                        onTextLayout = { drawn = it },
                        modifier = Modifier.followCaret(viewport, input, reveal).testTag(EDITOR)
                    )
                }
            }
            if (focused) onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.RequestFocus)
            if (!list) select(0)
            assertEquals(0, scroll.value)
            block()
        }

    private companion object {
        const val EDITOR = "editor"
        const val LINES = 40
        val BAR = 60.dp
    }
}
