package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 라이브러리는 글만 비교해 바뀐 자리를 찾고 줄 사이도 공백으로 셈
 * 같은 글자나 공백이 이어져도 고른 자리만 바뀌고 줄과 글머리는 그대로인지
 */
class RepeatedLetterTest {
    @Test
    fun deleting_a_space_at_the_end_keeps_the_next_line() = typing("<p>가</p><p>나</p>", "가/나") {
        pick(1)
        type(" ")
        backspace()
    }

    @Test
    fun deleting_a_space_at_the_end_keeps_the_next_item() = typing("<ul><li>가</li><li>나</li></ul>", "• 가/• 나") {
        pick(3)
        type(" ")
        backspace()
    }

    @Test
    fun deleting_a_picked_word_and_its_space_keeps_the_empty_line() = typing("<p>가 가</p><p></p>", "가/") {
        pick(0, 2)
        backspace()
    }

    @Test
    fun a_space_in_an_empty_item_keeps_its_bullet() = typing("<ul><li></li><li>가</li></ul>", "•  /• 가") {
        pick(2)
        type(" ")
    }

    @Test
    fun a_dash_starts_a_list_above_other_lines() = typing("<p>가</p><p></p><p>나</p>", "가/• 다/나") {
        pick(2)
        type("-")
        type(" ")
        type("다")
    }

    @Test
    fun a_letter_with_another_style_keeps_the_bullet() = typing("<ul><li><b>가</b>나</li></ul>", "• 가가나") {
        pick(2)
        state.toggleStyle(SpanStyle(fontWeight = FontWeight.Bold))
        type("가")
        assertEquals(SpanStyle(), state.getSpanStyle(TextRange(2, 3)))
        assertEquals(FontWeight.Bold, state.getSpanStyle(TextRange(3, 4)).fontWeight)
    }

    @Test
    fun only_the_picked_place_changes_in_any_lines() {
        val words = listOf("", "가", "가 ", " 가", "가 가")
        for (list in listOf(false, true)) {
            for (first in words) {
                for (second in words) {
                    for (last in listOf("", "가")) {
                        checkEveryPlace(listOf(first, second, last), list)
                    }
                }
            }
        }
    }

    private fun checkEveryPlace(lines: List<String>, list: Boolean) {
        val tag = if (list) "li" else "p"
        val body = lines.joinToString("") { "<$tag>${it.replace(" ", "&#32;")}</$tag>" }
        val html = if (list) "<ul>$body</ul>" else body
        val bullet = if (list) "• " else ""
        val text = lines.joinToString("/") { bullet + it }
        var start = 0
        for (line in lines) {
            val from = start + bullet.length
            val end = from + line.length
            for (picked in rangesIn(from, end)) {
                for (typed in listOf("", "가", " ")) checkReplaced(html, text, picked, typed)
            }
            start = end + 1
        }
    }

    private fun rangesIn(from: Int, end: Int) = (from..end).flatMap { min -> (min..end).map { TextRange(min, it) } }

    private fun checkReplaced(html: String, text: String, picked: TextRange, typed: String) {
        if (picked.collapsed && typed.isEmpty()) return
        typing(html, text.replaceRange(picked.min, picked.max, typed)) {
            pick(picked.min, picked.max)
            if (typed.isEmpty()) backspace() else type(typed)
        }
    }
}
