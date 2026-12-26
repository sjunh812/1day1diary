package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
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

    /** 항목에 붙여넣은 줄은 모두 항목이 됨. 서식 없이 글자만 복사해 온 글도 같음 */
    @Test
    fun lines_pasted_into_an_item_become_items() {
        for ((copied, atStart, inside) in listOf(
            Triple("빵", "☑ 빵우유", "☑ 우빵유"),
            Triple("• 빵", "☑ 빵우유", "☑ 우• 빵유"),
            Triple("☐ 빵", "☐ 빵우유", "☑ 우☐ 빵유"),
            Triple("빵/잼", "☐ 빵/☑ 잼우유", "☑ 우빵/☐ 잼유"),
            Triple("• 빵/• 잼", "☐ 빵/☑ 잼우유", "☑ 우빵/☐ 잼유"),
            Triple("☑ 빵/☐ 잼", "☑ 빵/☐ 잼우유", "☑ 우빵/☐ 잼유"),
            Triple("빵//잼", "☐ 빵//☑ 잼우유", "☑ 우빵//☐ 잼유"),
            // 줄째 붙이면 원래 항목은 표시까지 그대로 아랫줄로 감
            Triple("빵/", "☐ 빵/☑ 우유", "☑ 우빵/☐ 유"),
            Triple("• 빵/", "☐ 빵/☑ 우유", "☑ 우빵/☐ 유")
        )) {
            for ((caret, expected) in listOf(2 to atStart, 3 to inside)) {
                pasting(copied, "<p>☑ 우유</p>", caret, expected)
            }
        }
    }

    /** 목록 칸에 붙여넣은 체크리스트는 목록 칸이 됨. 글머리와 표시가 겹쳐 보이지 않음 */
    @Test
    fun items_pasted_into_a_bullet_become_bullets() {
        for ((copied, atStart, inside) in listOf(
            Triple("☐ 빵", "• 빵우유", "• 우☐ 빵유"),
            Triple("• 빵", "• 빵우유", "• 우• 빵유"),
            Triple("☐ ", "• 우유", "• 우☐ 유"),
            Triple("• ", "• 우유", "• 우• 유"),
            Triple("☐ 빵/☑ 잼", "• 빵/• 잼우유", "• 우빵/• 잼유"),
            Triple("• 빵/• 잼", "• 빵/• 잼우유", "• 우빵/• 잼유")
        )) {
            for ((caret, expected) in listOf(2 to atStart, 3 to inside)) {
                pasting(copied, "<ul><li>우유</li></ul>", caret, expected)
            }
        }
    }

    private fun pasting(copied: String, body: String, caret: Int, expected: String) {
        val text = copied.replace("/", "\n")
        for (html in listOf(copied.replace("/", "<br>"), null)) {
            typing(body, expected) {
                val old = text()
                pick(caret)
                if (html == null) type(text) else paste(ClipboardText(text, html))
                state.history.undo()
                assertEquals(old, text())
                state.history.redo()
            }
        }
    }

    /** 표시만 붙여넣으면 고른 글만 지움 */
    @Test
    fun a_mark_pasted_over_a_bullet_only_removes_the_picked_text() {
        for (mark in listOf("☐ ", "☑ ", "• ")) {
            typing("<ul><li>우유</li></ul>", "• ") {
                pick(2, 4)
                type(mark)
            }
        }
    }

    /** 고른 글을 덮어쓴 글은 고른 글의 서식을 이어받음. 표시가 붙어 와도 같음 */
    @Test
    fun text_pasted_over_bold_text_stays_bold() {
        for ((body, expected) in listOf(
            "<p><b>우유</b></p>" to "☐ 빵",
            "<p>☑ <b>우유</b></p>" to "☐ 빵",
            "<ul><li><b>우유</b></li></ul>" to "• 빵"
        )) {
            typing(body, expected) {
                pickText("우유")
                type("☐ 빵")
                val letter = text().lastIndex
                assertEquals(FontWeight.Bold, state.getSpanStyle(TextRange(letter, letter + 1)).fontWeight, body)
            }
        }
    }

    /** Windows에서 온 글의 줄바꿈 */
    @Test
    fun carriage_returns_are_not_kept() {
        for ((body, expected) in listOf("<p></p>" to "가//나", "<p>☐ </p>" to "☐ 가//☐ 나", "<ul><li></li></ul>" to "• 가/• /• 나")) {
            typing(body, expected) {
                pick(text().length)
                type("가\r\n\r\n나")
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
