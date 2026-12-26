package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.model.Checklist

/** 체크리스트를 한 번 바꾼 것은 되돌리기도 한 번. 나뉘면 표시가 빠진 줄이 남음 */
class ChecklistUndoTest {
    @Test
    fun a_check_is_undone_at_once() {
        for ((body, line) in listOf("<p>☐ 가</p>" to 0, "<p>☑ 가<br>나</p>" to 0, "<p>가<br>☐ 나<br>☑ 다</p>" to 1, "<p>☐ <b>가</b></p>" to 0)) {
            undone(body) {
                val text = toText()
                val start = text.split("\n").take(line).sumOf { it.length + 1 }
                applyEdit(Checklist.toggle(text, start))
            }
        }
    }

    @Test
    fun turning_lines_into_a_checklist_is_undone_at_once() {
        for (body in listOf("<p>가</p>", "<p>가<br>나<br>다</p>", "<p>☐ 가<br>나</p>", "<p>☐ 가<br>☑ 나</p>", "<ul><li>가</li><li>나</li></ul>")) {
            undone(body, picksAll = true) { toggleChecklist() }
        }
    }

    @Test
    fun the_list_tool_is_undone_at_once() {
        for (body in listOf("<p>가</p>", "<p>가<br>나</p>", "<p>☐ 가<br>☑ 나</p>", "<p>☐ 가<br>나</p>", "<ul><li>가</li></ul><p>☐ 나</p>")) {
            undone(body, picksAll = true) { toggleList() }
        }
    }

    private fun undone(body: String, picksAll: Boolean = false, change: RichTextState.() -> Unit) {
        val state = RichTextState().apply { setHtml(body) }
        if (picksAll) state.selection = TextRange(0, state.annotatedString.length)
        state.history.clear()
        val before = state.toHtml() to state.toText()
        val picked = state.selection
        state.change()
        val after = state.toHtml() to state.toText()
        state.history.undo()
        assertEquals(before, state.toHtml() to state.toText(), "되돌리기 $body")
        assertEquals(picked, state.selection, "커서 $body")
        assertEquals(false, state.history.canUndo, "한 번에 $body")
        state.history.redo()
        assertEquals(after, state.toHtml() to state.toText(), "다시 하기 $body")
    }
}
