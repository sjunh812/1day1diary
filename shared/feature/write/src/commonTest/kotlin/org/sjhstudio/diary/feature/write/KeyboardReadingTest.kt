package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals

/** 화면에는 줄 사이를 공백으로 그려도 키보드는 줄바꿈으로 읽음 */
class KeyboardReadingTest {
    private fun input(body: String) = EditorInput(RichTextState().apply { setHtml(body) }, fixKeyboard = false) {}

    /** 줄 끝에서 고른 추천 단어가 공백을 건너뛰어 다음 줄로 내려가지 않음 */
    @Test
    fun the_end_of_a_line_is_not_a_space() {
        val input = input("<p>오늘은 맑음</p><p>내일은</p>")

        assertEquals("오늘은 맑음\n내일은", input.readByKeyboard("오늘은 맑음 내일은", 0))
        assertEquals("\n내일은", input.readByKeyboard(" 내일은", "오늘은 맑음".length))
        assertEquals("맑음\n", input.readByKeyboard("맑음 ", "오늘은 ".length))
    }

    @Test
    fun an_empty_line_in_the_middle_is_a_line_break() {
        assertEquals("가\n\n나", input("<p>가</p><p></p><p>나</p>").readByKeyboard("가  나", 0))
    }

    /** 둘째 줄부터의 글머리와 체크 표시는 입력칸의 글에 없음 */
    @Test
    fun lines_with_marks_are_split_too() {
        assertEquals("• 오늘\n내일", input("<ul><li>오늘</li><li>내일</li></ul>").readByKeyboard("• 오늘 내일", 0))
        assertEquals("☐ 오늘\n내일", input("<p>☐ 오늘</p><p>☐ 내일</p>").readByKeyboard("☐ 오늘 내일", 0))
    }

    /** 표시만 있는 마지막 줄에서 커서 뒤에 그린 공백은 띄어 쓴 것이 아님 */
    @Test
    fun a_space_drawn_after_the_last_mark_is_not_read() {
        val input = input("<p>☐ 오늘</p><p>☐ </p>")
        input.state.selection = TextRange(input.state.annotatedString.length)
        val end = input.shown(input.state.keyboardValue).text.length

        assertEquals("", input.readByKeyboard(" ", end))
        assertEquals("☐ 오늘\n", input.readByKeyboard("☐ 오늘  ", 0))
    }

    /** 다시 그리기 전에는 그린 글과 편집기의 글이 잠깐 다를 수 있음 */
    @Test
    fun text_out_of_place_is_read_as_drawn() {
        val input = input("<p>가</p>")

        assertEquals("나 다", input.readByKeyboard("나 다", -5))
        assertEquals("", input.readByKeyboard("나", 9))
    }

    /** iOS 입력칸은 줄 사이를 공백으로, 모든 줄의 표시를 글로 들고 있음 */
    @Test
    fun ios_reads_line_breaks_too() {
        fun read(body: String) = EditorInput(RichTextState().apply { setHtml(body) }, fixKeyboard = true) {}
            .let { it.readByKeyboard(it.field.text, 0) }

        assertEquals("오늘은 맑음\n내일은", read("<p>오늘은 맑음</p><p>내일은</p>"))
        assertEquals("• 오늘\n• 내일", read("<ul><li>오늘</li><li>내일</li></ul>"))
    }
}
