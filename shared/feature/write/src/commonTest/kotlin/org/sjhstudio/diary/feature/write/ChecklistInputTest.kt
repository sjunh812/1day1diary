package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

/** 체크리스트에 글을 쓰는 동안 표시가 깨지거나 사라지지 않는지. 화면을 다시 그리기 전에 이어 친 글자도 새 항목에 들어감 */
class ChecklistInputTest {
    @Test
    fun a_line_break_continues_the_checklist() {
        typing("<p>☑ 우유</p>", "☑ 우유/☐ a/☐ b") {
            pick(4)
            "\na\nb".forEach { type("$it") }
        }
        typing("<p>☐ 우유</p><p>둘</p>", "☐ 우/☐ a유/둘") {
            pick(3)
            "\na".forEach { type("$it") }
        }
    }

    @Test
    fun a_line_break_in_an_empty_item_ends_the_checklist() = typing("<p>☐ 우유</p>", "☐ 우유/a") {
        pick(4)
        "\n\na".forEach { type("$it") }
    }

    @Test
    fun a_line_break_over_picked_text_continues_the_checklist() {
        for ((letters, expected) in listOf("유" to "☐ 우/☐ a/☑ 달걀", "유/☑ 달" to "☐ 우/☐ a걀")) {
            typing(ITEMS, expected) {
                pickText(letters)
                "\na".forEach { type("$it") }
            }
        }
    }

    @Test
    fun a_joined_item_loses_its_mark() {
        for ((letters, typed, expected) in listOf(
            Triple("유/", "", "☐ 우달걀"),
            Triple("유/", "a", "☐ 우a달걀"),
            Triple("유/", "\n", "☐ 우/☐ 달걀"),
            Triple("☐ 우유/", "", "☑ 달걀"),
            Triple("☐ 우유/", "a", "☑ a달걀")
        )) {
            typing(ITEMS, expected) {
                pickText(letters)
                if (typed.isEmpty()) backspace() else type(typed)
            }
        }
    }

    /** 줄 앞의 표시에 닿은 커서는 표시 뒤에 있는 것으로 봄 */
    @Test
    fun a_mark_stays_whole_when_the_caret_touches_it() {
        for (caret in 2..4) {
            typing("<p>빵</p><p>☑ 달걀</p>", "빵/☑ a달걀") {
                pick(caret)
                type("a")
            }
            typing("<p>빵</p><p>☑ 달걀</p>", "빵/☐ /☑ a달걀") {
                pick(caret)
                "\na".forEach { type("$it") }
            }
        }
    }

    @Test
    fun backspace_after_the_mark_removes_the_whole_mark() {
        for (body in listOf("<p>☑ 달걀</p>", "<p>빵</p><p>☐ 달걀</p>", "<p>☐ </p>", "<p>빵</p><p>☑ </p>")) {
            val old = TestKeyboard(body, false).text()
            typing(body, old.replace("☑ ", "").replace("☐ ", "")) {
                pick(old.indexOfAny(charArrayOf('☑', '☐')) + 2)
                backspace()
                state.history.undo()
                assertEquals(old, text())
                state.history.redo()
            }
        }
    }

    /** 안드로이드 키보드는 고르지 않고 커서 앞 낱말을 지움 */
    @Test
    fun a_word_erased_over_the_line_break_takes_the_mark() = typing("<p>하나 둘</p><p>☐ 셋</p>", "하나 셋") {
        pick(7)
        replace(TextRange(3, 7), "")
        assertEquals(TextRange(3), state.selection)
    }

    /** 항목을 잘라 다른 자리에 붙이면 표시가 두 개 생기거나 원래 항목의 표시가 사라지지 않음 */
    @Test
    fun a_pasted_item_brings_its_own_mark() {
        for ((copied, body, expected) in listOf(
            Triple("☑ 빵/", "<p>☐ 우유</p>", "☑ 빵/☐ 우유"),
            Triple("☑ 빵/☐ 잼", "<p>하나</p><p>☐ </p>", "하나/☑ 빵/☐ 잼"),
            Triple("☑ 빵", "<p>하나</p><p>☐ 우유</p>", "하나/☑ 빵우유"),
            Triple("빵", "<p>하나</p><p>☐ 우유</p>", "하나/☐ 빵우유")
        )) {
            val source = TestKeyboard(copied.split("/").joinToString("") { "<p>$it</p>" }, false)
            typing(body, expected) {
                val old = text()
                pick(old.lastIndexOf("☐ ") + 2)
                paste(source.state.textIn(TextRange(0, copied.length)))
                val pasted = text()
                state.history.undo()
                assertEquals(old, text())
                state.history.redo()
                assertEquals(pasted, text())
            }
        }
    }

    @Test
    fun a_whole_line_pasted_over_a_line_keeps_the_next_item() {
        val line = TestKeyboard("<p>글</p><p></p>", false).state.textIn(TextRange(0, 2))
        typing("<p>하나</p><p>둘</p><p>☐ 셋</p>", "하나/글/☐ a셋") {
            pick(3, 5)
            paste(line)
            type("a")
        }
    }

    @Test
    fun a_letter_typed_like_the_mark_stays() = typing("<p>가</p>", "가☐ 나") {
        pick(1)
        type("☐ 나")
    }

    @Test
    fun undo_goes_back_a_line_at_a_time() = typing("<p>☐ 우유</p><p>둘</p>", "☐ 우유/☐ /둘") {
        pick(4)
        "\na".forEach { type("$it") }
        for (expected in listOf("☐ 우유/☐ /둘", "☐ 우유/둘")) {
            state.history.undo()
            assertEquals(expected, text())
        }
        state.history.redo()
        assertEquals(TextRange(7), state.selection)
    }

    private fun TestKeyboard.pickText(letters: String) {
        val start = text().indexOf(letters)
        pick(start, start + letters.length)
    }

    private companion object {
        const val ITEMS = "<p>☐ 우유</p><p>☑ 달걀</p>"
    }
}
