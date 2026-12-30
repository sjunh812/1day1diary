package org.sjhstudio.diary.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.model.Checklist

class MarkIndentTest {
    private val indent = MarkIndent(
        check = 20.sp,
        bullet = 10.sp,
        fit = { if (it == Checklist.DONE) SpanStyle(letterSpacing = (-4).sp) else null }
    )
    private val open = Checklist.OPEN
    private val done = Checklist.DONE

    /** 읽기 글은 표시가 있는 줄에만 둘째 줄 들여쓰기를 둠. 글은 그대로 */
    @Test
    fun reading_text_indents_only_marked_lines() {
        val text = AnnotatedString("오늘\n$open 우유\n$done 달걀\n• 빵")

        val shown = text.withMarkIndent(indent)

        // 글자 수와 자리는 그대로. 문단 끝 줄바꿈만 공백으로 바뀌어 빈 줄이 생기지 않음
        assertEquals(text.text.replace('\n', ' '), shown.text)
        assertEquals(
            listOf(null, TextIndent(restLine = 20.sp), TextIndent(restLine = 20.sp), TextIndent(restLine = 10.sp)),
            shown.paragraphStyles.map { it.item.textIndent }
        )
        // 끝낸 표시만 자간을 줄여 빈 표시와 폭을 맞춤
        val doneAt = text.text.indexOf(done)
        assertEquals(listOf(doneAt to (-4).sp), shown.spanStyles.map { it.start to it.item.letterSpacing })
        assertEquals(listOf("오늘\n", "$open 우유\n", "$done 달걀\n", "• 빵"), shown.paragraphStyles.map { text.text.substring(it.start, it.end) })
    }

    /** 표시가 없는 글은 손대지 않음 */
    @Test
    fun text_without_marks_is_unchanged() {
        val text = AnnotatedString("오늘\n\n내일")

        assertEquals(text, text.withMarkIndent(indent))
    }

    /** 편집기 글은 들여쓰기만 바꾸고 나머지 문단 스타일은 그대로. 목록도 읽기 화면처럼 왼쪽 선에서 시작함 */
    @Test
    fun editor_paragraphs_keep_their_own_style() {
        val list = ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp, restLine = 16.sp))
        val text =
            buildAnnotatedString {
                withStyle(list) { append("• 하나 ") }
                withStyle(ParagraphStyle(lineHeight = 28.sp)) { append("$open 우유") }
            }

        val styles = text.withMarkIndent(indent).paragraphStyles.map { it.item }

        assertEquals(TextIndent(firstLine = 0.sp, restLine = 10.sp), styles[0].textIndent)
        assertEquals(TextIndent(firstLine = 0.sp, restLine = 20.sp), styles[1].textIndent)
        assertEquals(28.sp, styles[1].lineHeight)
    }

    /** 라이브러리는 첫 글자의 서식을 글머리에도 줌. 읽기 화면의 글머리는 늘 보통 글자 */
    @Test
    fun a_bullet_does_not_take_the_style_of_the_first_letter() {
        val bold = SpanStyle(fontWeight = FontWeight.Bold)
        val text = buildAnnotatedString {
            withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp))) { withStyle(bold) { append("• 하나 ") } }
            withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp))) { withStyle(bold) { append("• ") } }
            withStyle(ParagraphStyle(lineHeight = 28.sp)) { withStyle(bold) { append("• 셋") } }
        }

        val drawn = text.withMarkIndent(indent).spanStyles.map { text.text.substring(it.start, it.end) }

        // 목록이 아닌 줄에 글자로 쓴 기호는 그대로
        assertEquals(listOf("하나 ", "• 셋"), drawn)
    }

    /** 글꼴에 없는 글머리는 줄 앞에 있을 때만 꾸밈. 글 가운데나 목록이 아닌 하위 글머리는 그대로 */
    @Test
    fun only_bullets_at_the_start_of_a_line_are_fitted() {
        val fit = SpanStyle(fontSize = 9.sp)
        val fitted = indent.copy(nested = mapOf("◦ " to 12.sp), fit = { fit })
        val list = ParagraphStyle(textIndent = TextIndent(firstLine = 76.sp, restLine = 76.sp))
        val editor = buildAnnotatedString { withStyle(list) { append("◦ 하나 ") } }

        assertEquals(listOf(0 to 1), editor.withMarkIndent(fitted).spanStyles.map { it.start to it.end })
        assertEquals(listOf(0 to 1), AnnotatedString("• 가 • 나\n◦ 다").withMarkIndent(fitted).spanStyles.map { it.start to it.end })
    }

    /** 하위 목록은 라이브러리가 민 자리에 글머리를 두고 둘째 줄을 글 시작에 맞춤. 글로 친 기호는 그대로 */
    @Test
    fun nested_items_stay_indented() {
        val nested = indent.copy(nested = mapOf("◦ " to 12.sp))
        val list = ParagraphStyle(textIndent = TextIndent(firstLine = 76.sp, restLine = 76.sp))
        val text = buildAnnotatedString {
            withStyle(list) { append("◦ 하나 ") }
            withStyle(ParagraphStyle(lineHeight = 28.sp)) { append("◦ 둘") }
        }

        assertEquals(
            listOf(TextIndent(firstLine = 76.sp, restLine = 88.sp), null),
            text.withMarkIndent(nested).paragraphStyles.map { it.item.textIndent }
        )
    }

    /** 첫 줄 들여쓰기가 있는 문단은 둘째 줄도 그만큼 더 들여 씀 */
    @Test
    fun indented_paragraphs_keep_the_second_line_under_the_text() {
        val text = buildAnnotatedString { withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp))) { append("$open 우유") } }

        assertEquals(
            TextIndent(firstLine = 8.sp, restLine = 28.sp),
            text.withMarkIndent(indent).paragraphStyles.single().item.textIndent
        )
    }

    /** 여러 줄 형광펜과 밑줄은 문단 끝 공백에서 끊겨 줄 끝까지 그려지지 않음. 굵게 같은 꾸밈은 그대로 */
    @Test
    fun marks_skip_the_paragraph_ends() {
        val text =
            buildAnnotatedString {
                append("$open 우유\n달걀")
                addStyle(SpanStyle(background = Color.Yellow), 0, length)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, length)
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), 0, length)
            }
        val end = text.text.indexOf('\n')

        val styles = text.withMarkIndent(indent).spanStyles

        assertEquals(
            listOf(0 to end, end + 1 to text.length),
            styles.filter {
                it.item.background == Color.Yellow
            }.map { it.start to it.end }
        )
        assertEquals(listOf(0 to end, end + 1 to text.length), styles.filter { it.item.textDecoration != null }.map { it.start to it.end })
        assertEquals(listOf(0 to text.length), styles.filter { it.item.fontWeight == FontWeight.Bold }.map { it.start to it.end })
    }
}
