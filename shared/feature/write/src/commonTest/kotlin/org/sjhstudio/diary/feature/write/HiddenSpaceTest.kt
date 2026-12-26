package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.ui.NO_WIDTH

/** 항목 맨 앞에 넣는 폭이 없는 공백은 입력칸에만 있어야 함. 일기와 클립보드에는 들어가지 않음 */
class HiddenSpaceTest {
    private class Screen(html: String) {
        val state = RichTextState().apply { setHtml(html) }
        val input = EditorInput(state, fixKeyboard = false)
        val text get() = input.field.text.toString()

        fun pick(range: TextRange) = change { selection = range }

        fun replace(range: TextRange, with: String) = change {
            replace(range.min, range.max, with)
            selection = TextRange(range.min + with.length)
        }

        private fun change(edit: TextFieldBuffer.() -> Unit) {
            input.field.edit {
                edit()
                input.accept(this)
            }
            input.show(state.keyboardValue)
        }

        /** 입력칸은 글을 먼저 지우고 클립보드에 넣음 */
        fun cut(): ClipboardText? {
            val range = input.field.selection
            val picked = text.substring(range.min, range.max)
            replace(range, "")
            return input.clipboard.copy(picked)
        }
    }

    @Test
    fun cutting_after_a_tap_before_an_item_keeps_every_mark() {
        for ((body, plain) in listOf(
            "<ul><li>가</li><li>나</li></ul>" to "• 가\n• 나",
            "<p>☐ 가<br>☑ 나</p>" to "☐ 가\n☑ 나"
        )) {
            with(Screen(body)) {
                pick(TextRange(text.indexOf('나')))
                assertTrue(NO_WIDTH in text, body)
                pick(TextRange(0, text.length))
                assertEquals(plain, cut()?.plain, body)
            }
        }
    }

    /** 첫 줄의 표시는 글에 있어 커서가 표시 뒤에서 시작함. 줄째 고르면 둘째 줄부터처럼 표시도 함께 옮김 */
    @Test
    fun the_first_line_moves_with_its_mark() {
        for ((body, left) in listOf(
            "<p>☐ 가<br>☐ 나<br>☑ 다</p>" to "☐ 나\n☐ 가\n☑ 다",
            "<ul><li>가</li><li>나</li><li>다</li></ul>" to "• 나\n• 가\n• 다"
        )) {
            for (reversed in listOf(false, true)) {
                with(Screen(body)) {
                    val first = TextRange(text.indexOf('가'), text.indexOf('나'))
                    pick(if (reversed) TextRange(first.end, first.start) else first)
                    val line = assertNotNull(cut(), body)
                    pick(TextRange(text.indexOf('다')))
                    input.clipboard.preparePaste(line)
                    replace(input.field.selection, line.plain)
                    assertEquals(left, state.toText(), "$body $reversed")
                }
            }
        }
    }

    /** Shift+↓로 고른 줄을 Shift+↑로 풀면 커서가 처음 자리로 돌아옴. 시작점이 옮겨지면 표시가 골라진 채 남음 */
    @Test
    fun picking_a_line_keeps_where_it_started() {
        for (body in listOf("<p>☐ 가<br>☐ 나<br>☐ 다</p>", "<ul><li>가</li><li>나</li><li>다</li></ul>")) {
            with(Screen(body)) {
                val first = text.indexOf('가')
                pick(TextRange(first))
                for (end in listOf(text.indexOf('나'), text.indexOf('다'), text.indexOf('나'))) {
                    pick(TextRange(first, end))
                    assertEquals(TextRange(first, end), input.field.selection, body)
                }
                pick(TextRange(first))
                replace(input.field.selection, "하")
                assertEquals(body.replace("가", "하가"), state.toHtml(), body)
            }
        }
    }

    @Test
    fun copying_after_a_tap_before_an_item_keeps_every_mark() = with(Screen("<ul><li>가</li><li>나</li></ul>")) {
        pick(TextRange(text.indexOf('나')))
        pick(TextRange(0, text.length))
        assertEquals("• 가\n• 나", input.clipboard.copy(text)?.plain)
    }

    /** 줄을 붙이면 커서가 다음 줄 표시 바로 앞에 섬. 화면에서는 표시 뒤와 같은 자리임 */
    @Test
    fun a_caret_before_a_mark_is_before_the_item() {
        for ((body, left) in listOf(
            "<p>☐ 가<br>☐ 나<br>☐ 다</p>" to "☐ 나\n☐ 가\n다",
            "<ul><li>가</li><li>나</li><li>다</li></ul>" to "• 나\n• 가\n다"
        )) {
            with(Screen(body)) {
                pick(TextRange(0, text.indexOf('\n') + 1))
                val line = assertNotNull(cut(), body)
                pick(TextRange(text.indexOf('\n') + 1))
                input.clipboard.preparePaste(line)
                replace(input.field.selection, line.plain)
                val caret = input.field.selection.min
                assertEquals(NO_WIDTH + "다", text.substring(caret - 1, caret + 1), body)
                replace(TextRange(caret - 1, caret), "")
                assertEquals(left, state.toText(), body)
            }
        }
    }

    /** 누르고, 쓰고, 지우고, 고르고, 잘라내기를 섞어도 일기와 클립보드에는 없고 입력칸은 편집기와 같음 */
    @Test
    fun the_space_never_enters_the_diary() = repeat(ROUNDS) { seed ->
        val random = Random(seed)
        with(Screen(BODIES.random(random))) {
            val log = ArrayList<String>()
            repeat(EDITS) {
                step(random, log)
                assertFalse(NO_WIDTH in state.annotatedString.text, "$seed $log")
                assertFalse(NO_WIDTH in state.toHtml(), "$seed $log")
                assertEquals(input.shown(state.keyboardValue).text, text, "$seed $log")
            }
        }
    }

    private fun Screen.step(random: Random, log: MutableList<String>) {
        val at = random.nextInt(text.length + 1)
        val caret = input.field.selection
        when (random.nextInt(8)) {
            0, 1 -> pick(TextRange(at)).also { log += "누름 $at" }

            2 -> pick(TextRange(text.indexOf('\n', at) + 1)).also { log += "$at 다음 줄 앞" }

            3 -> pick(TextRange(random.nextInt(text.length + 1), at)).also { log += "$at 까지 고름" }

            4 -> replace(caret, "\n").also { log += "$caret 줄바꿈" }

            5 -> if (caret.collapsed && caret.min > 0) replace(TextRange(caret.min - 1, caret.min), "").also { log += "$caret 지움" }

            6 -> if (!caret.collapsed) {
                log += "$caret 잘라냄"
                val copied = assertNotNull(cut(), "$log")
                assertFalse(NO_WIDTH in copied.plain + copied.html, "$log")
            }

            else -> replace(caret, "가").also { log += "$caret 글자" }
        }
    }

    private companion object {
        const val ROUNDS = 1000
        const val EDITS = 12
        val BODIES = listOf(
            "<ul><li>가</li><li>나 다</li><li>라</li></ul>",
            "<p>글</p><ul><li>가</li><li></li><li>나</li></ul><p>끝</p>",
            "<p>☐ 가<br>☑ 나 다<br>☐ 라</p>",
            "<p>글<br>☐ 가</p><ul><li><b>나</b></li></ul>"
        )
    }
}
