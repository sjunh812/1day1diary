package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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
    private var keyboard by mutableStateOf(0.dp)
    private var insets = 0
    private var barHeight by mutableStateOf(0.dp)
    private var covered by mutableStateOf(0.dp)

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

    // 키보드가 멈춘 뒤에도 글이 따로 움직이지 않게, 본문 칸이 준 프레임에 줄도 함께 올라감
    @Test
    fun the_line_rises_with_the_keyboard() = editing {
        val line = lastVisibleLine() - 3
        select(startOf(line))
        mainClock.autoAdvance = false
        for (height in 20..200 step 20) {
            raise(height)
            assertNear(maxOf(layout.getLineBottom(line) + margin - visibleHeight(), 0f), scroll.value)
        }
    }

    // 도구 줄 바로 위 줄은 키보드에 붙어 올라가며 여백을 마저 벌림
    @Test
    fun a_line_near_the_bar_never_goes_under_it_and_gets_room() = editing {
        val line = lastVisibleLine()
        select(startOf(line))
        mainClock.autoAdvance = false
        for (height in 20..200 step 20) {
            raise(height)
            assertTrue(layout.getLineBottom(line) <= scroll.value + visibleHeight() + 1, "$height")
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertNear(layout.getLineBottom(line) + margin - visibleHeight(), scroll.value)
    }

    // 휴대폰 가로. 도구 줄 위에 한 줄 남짓만 남음
    @Test
    fun the_line_stays_whole_when_little_room_is_left() = editing {
        for (line in listOf(1, lastVisibleLine())) {
            select(startOf(line))
            raise(HEIGHT.value.toInt() - BAR.value.toInt() - 50)
            waitForIdle()
            val top = layout.getLineTop(line) - scroll.value
            assertTrue(top >= -1 && top + layout.getLineBottom(line) - layout.getLineTop(line) <= visibleHeight() + 1, "$line $top")
            raise(0)
            waitForIdle()
        }
    }

    // 분할 화면에서는 창이 한 번에 줄어, 스크롤이 끝난 뒤에 상단 바가 접힘
    @Test
    fun the_line_stays_whole_while_the_bar_folds() = editing {
        for (line in LINES_TO_CHECK) {
            openAt(line)
            foldBar()
            assertWhole(line)
        }
    }

    // 키보드가 내려가 스크롤이 글 끝에 걸린 뒤에 바가 펴지며 글을 밀어 내림
    @Test
    fun the_line_stays_whole_while_the_bar_unfolds() = editing {
        for (line in LINES_TO_CHECK) {
            openAt(line)
            foldBar()
            raise(0)
            waitForIdle()
            covered = TOP
            moveBar { TOP * it }
            assertWhole(line)
        }
    }

    // 기기에서는 키보드가 내려가는 동안 바가 펴짐
    @Test
    fun the_line_stays_whole_while_the_bar_unfolds_with_the_keyboard() = editing {
        for (line in LINES_TO_CHECK) {
            openAt(line)
            foldBar()
            unfoldWithKeyboard()
            assertWhole(line)
        }
    }

    @Test
    fun an_unfolding_bar_with_the_keyboard_does_not_chase_a_caret_out_of_sight() = editing {
        openAt(LINES - 1)
        foldBar()
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(1) - scroll.value) }
        waitForIdle()
        val seen = scroll.value
        unfoldWithKeyboard()
        assertEquals(seen, scroll.value)
    }

    // 외장 키보드를 연결하면 얇은 도구 막대가 남은 채로 바가 펴짐
    @Test
    fun an_unfolding_bar_over_a_thin_keyboard_does_not_chase_a_caret_out_of_sight() = editing {
        openAt(LINES - 1)
        foldBar()
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(1) - scroll.value) }
        waitForIdle()
        val seen = scroll.value
        unfoldWithKeyboard(left = 64)
        assertEquals(seen, scroll.value)
    }

    // 쓰던 줄이 화면 밖이면 보던 글이 바와 함께 내려옴. 글만 멈추면 맨 윗줄이 바에 가려짐
    @Test
    fun an_unfolding_bar_does_not_chase_a_caret_out_of_sight() = editing {
        openAt(LINES - 1)
        foldBar()
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(1) - scroll.value) }
        waitForIdle()
        val seen = scroll.value
        raise(0)
        waitForIdle()
        covered = TOP
        moveBar { TOP * it }
        assertEquals(seen, scroll.value)
    }

    /** 바를 편 채 [line]을 바 아래에 두고 키보드를 올림. 도구 줄 위에 한 줄 남짓만 남음 */
    private fun ComposeUiTest.openAt(line: Int) {
        barHeight = TOP
        covered = TOP
        select(startOf(line))
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(line) - scroll.value) }
        waitForIdle()
        covered = 0.dp
        raise(HEIGHT.value.toInt() - BAR.value.toInt() - 50)
        waitForIdle()
    }

    private fun ComposeUiTest.foldBar() = moveBar { TOP * (1 - it) }

    /** [left]는 바가 펴진 뒤에도 남는 키보드 높이 */
    private fun ComposeUiTest.unfoldWithKeyboard(left: Int = 0) {
        val raised = keyboard
        insets = left
        covered = TOP
        moveBar {
            keyboard = raised * (1 - it)
            TOP * it
        }
    }

    private fun ComposeUiTest.moveBar(height: (Float) -> Dp) {
        mainClock.autoAdvance = false
        for (frame in 1..10) {
            barHeight = height(frame / 10f)
            mainClock.advanceTimeByFrame()
        }
        mainClock.autoAdvance = true
        waitForIdle()
    }

    private fun ComposeUiTest.assertWhole(line: Int) {
        val top = with(density) { barHeight.toPx() }
        val offset = top - scroll.value
        assertTrue(offset + layout.getLineTop(line) >= top - 1, "$line 위")
        assertTrue(offset + layout.getLineBottom(line) <= visibleHeight() + 1, "$line 아래")
    }

    @Test
    fun closing_the_keyboard_keeps_the_place() = editing {
        select(startOf(lastVisibleLine()))
        raise(200)
        waitForIdle()
        val seen = scroll.value
        assertTrue(seen > 0)
        raise(0)
        waitForIdle()
        assertEquals(seen, scroll.value)
    }

    @Test
    fun a_line_the_keyboard_does_not_reach_stays() = editing {
        select(startOf(1))
        raise(200)
        waitForIdle()
        assertEquals(0, scroll.value)
    }

    @Test
    fun a_caret_out_of_sight_comes_into_view_when_the_keyboard_opens() = editing(focused = false) {
        select(startOf(LINES / 2))
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(0, scroll.value)
        raise(200)
        waitForIdle()
        assertNear(layout.getLineBottom(LINES / 2) + margin - visibleHeight(), scroll.value)
    }

    // 저장 실패 안내가 본문 아래에 붙으면 키보드는 그대로인데 본문 칸만 줄어듦
    @Test
    fun a_notice_below_the_text_does_not_pull_back_to_a_caret_out_of_sight() = editing {
        select(startOf(LINES - 1))
        raise(150)
        waitForIdle()
        runOnIdle { scroll.dispatchRawDelta(layout.getLineTop(1) - scroll.value) }
        waitForIdle()
        val seen = scroll.value
        raise(200, insets = 150)
        waitForIdle()
        assertEquals(seen, scroll.value)
    }

    @Test
    fun a_notice_below_the_text_does_not_cover_the_line() = editing {
        raise(150)
        waitForIdle()
        val line = lastVisibleLine()
        select(startOf(line))
        raise(200, insets = 150)
        waitForIdle()
        assertTrue(layout.getLineBottom(line) <= scroll.value + visibleHeight() + 1)
    }

    // 창 크기만 바뀌면 줄이 가려지지 않을 만큼만 움직임
    @Test
    fun a_smaller_area_without_a_keyboard_shows_the_line_without_room() = editing {
        val line = lastVisibleLine()
        select(startOf(line))
        raise(200, insets = 0)
        waitForIdle()
        val below = scroll.value + visibleHeight() - layout.getLineBottom(line)
        assertTrue(below >= -1 && below < margin / 2, "$below")
    }

    /** 키보드 높이를 바꾸고 한 프레임만 그림 */
    private fun ComposeUiTest.raise(height: Int, insets: Int = height) {
        this@EditorFollowUiTest.insets = insets
        keyboard = height.dp
        mainClock.advanceTimeByFrame()
    }

    private class Keyboard(private val height: () -> Int) : WindowInsets {
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

        override fun getTop(density: Density) = 0

        override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

        override fun getBottom(density: Density) = height()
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
                val viewport = rememberEditorViewport(scroll, 56.dp, top = { covered }, bottom = BAR, bar = { barHeight })
                val ime = remember { Keyboard { insets } }
                val geometry = remember { EditorGeometry() }
                val scope = rememberCoroutineScope()
                startWriting = { scope.launch { reveal.showCaret(input, viewport) } }
                EditorScrollArea(viewport, geometry, Modifier.fillMaxWidth().height(HEIGHT - keyboard), ime) {
                    DiaryRichEditor(
                        input = input,
                        readOnly = false,
                        textStyle = TextStyle(color = color, fontSize = 20.sp, lineHeight = 30.sp),
                        cursorBrush = SolidColor(Color.Black),
                        onTextLayout = { drawn = it },
                        modifier = Modifier.below {
                            barHeight
                        }.padding(bottom = BAR).followCaret(viewport, geometry, input, reveal, ime).testTag(EDITOR)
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
        val TOP = 56.dp
        val LINES_TO_CHECK = listOf(1, LINES / 2) + (LINES - 10 until LINES)
        val HEIGHT = 400.dp
    }
}
