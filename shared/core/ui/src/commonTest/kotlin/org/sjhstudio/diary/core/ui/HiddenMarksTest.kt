package org.sjhstudio.diary.core.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 줄 앞 표시를 빼고 넘긴 글과 편집기 글의 자리를 서로 바르게 바꾸는지 */
class HiddenMarksTest {
    private val text = "가 • 나다 ☐  • 라"
    private val hidden = HiddenMarks(listOf(TextRange(2, 4), TextRange(7, 9), TextRange(10, 12)))

    @Test
    fun marks_are_left_out() {
        assertEquals("가 나다  라", hidden.shown(text))
        assertEquals(text, HiddenMarks.None.shown(text))
    }

    /** 표시 안의 자리는 표시 바로 뒤 */
    @Test
    fun places_in_the_shown_text() {
        assertEquals(listOf(0, 1, 2, 2, 2, 3, 4, 5, 5, 5, 6, 6, 6, 7), (0..text.length).map(hidden::shown))
    }

    @Test
    fun places_in_the_held_text() {
        val length = hidden.shown(text).length
        assertEquals(listOf(0, 1, 4, 5, 6, 9, 12, 13), (0..length).map { hidden.held(it) })
        assertEquals(listOf(0, 1, 2, 5, 6, 7, 10, 13), (0..length).map { hidden.held(it, beforeMark = true) })
        for (at in 0..length) {
            assertEquals(at, hidden.shown(hidden.held(at)))
            assertEquals(at, hidden.shown(hidden.held(at, beforeMark = true)))
        }
    }

    /** 다음 줄 맨 앞까지 골라도 다음 줄의 표시는 고르지 않음 */
    @Test
    fun picked_ranges() {
        assertEquals(TextRange(4, 6), hidden.held(TextRange(2, 4)))
        assertEquals(TextRange(4, 7), hidden.held(TextRange(2, 5)))
        assertEquals(TextRange(7, 4), hidden.held(TextRange(5, 2)))
        assertEquals(TextRange(2, 7), hidden.held(TextRange(2, 5), wholeLines = true))
        assertEquals(TextRange(12), hidden.held(TextRange(6)))
        val ends = HiddenMarks(listOf(TextRange(2, 4)))
        assertEquals(TextRange(0, 2), ends.held(TextRange(0, 2)))
        assertEquals(TextRange(0, 4), ends.held(TextRange(0, 2), toEnd = true))
    }

    /** 폭이 없는 공백은 글에만 있고 편집기에는 없으므로 앞뒤가 같은 자리 */
    @Test
    fun a_space_after_a_mark_has_one_place() {
        val spaced = hidden.copy(spaced = TextRange(2, 4))
        assertEquals("가 ${NO_WIDTH}나다  라", spaced.shown(text))
        assertEquals(2, spaced.space)
        assertEquals(listOf(0, 1, 2, 3, 3, 4, 5, 6, 6, 6, 7, 7, 7, 8), (0..text.length).map(spaced::shown))
        assertEquals(listOf(0, 1, 4, 4, 5, 6, 9, 12, 13), (0..spaced.shown(text).length).map { spaced.held(it) })
        assertEquals(TextRange(4, 6), spaced.held(TextRange(2, 5)))
        val bold = SpanStyle(fontWeight = FontWeight.Bold)
        val shown = spaced.shown(AnnotatedString(text, listOf(AnnotatedString.Range(bold, 5, 6))))
        assertEquals(listOf(AnnotatedString.Range(bold, 4, 5)), shown.spanStyles)
    }

    @Test
    fun marks_are_found_by_where_they_start() {
        assertTrue(hidden.startsAt(2))
        assertTrue(hidden.startsAt(10))
        assertFalse(hidden.startsAt(3))
        assertFalse(hidden.startsAt(text.length))
        assertFalse(HiddenMarks.None.startsAt(0))
    }

    /** 표시를 뺀 문단은 표시 폭만큼 들여 쓰고, 표시에만 입힌 서식은 남지 않음 */
    @Test
    fun styles_move_with_the_text() {
        val indent = ParagraphStyle(textIndent = TextIndent(firstLine = 4.sp, restLine = 10.sp))
        val bold = SpanStyle(fontWeight = FontWeight.Bold)
        val shown = hidden.shown(
            AnnotatedString(
                text,
                listOf(AnnotatedString.Range(bold, 2, 4), AnnotatedString.Range(bold, 3, 6)),
                listOf(AnnotatedString.Range(ParagraphStyle(), 0, 2), AnnotatedString.Range(indent, 2, 7))
            )
        )
        assertEquals(listOf(AnnotatedString.Range(bold, 2, 4)), shown.spanStyles)
        assertEquals(listOf(0 to 2, 2 to 5), shown.paragraphStyles.map { it.start to it.end })
        assertEquals(TextIndent(10.sp, 10.sp), shown.paragraphStyles.last().item.textIndent)
    }
}
