package org.sjhstudio.diary.feature.write

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

// Gboard 한글은 낱말 전체를 조합 중으로 잡음. 서식 버튼은 조합을 먼저 확정해야 누른 뒤 글자부터 바뀜
class CommitCompositionTest {
    @Test
    fun committing_keeps_the_text_selection_and_style() {
        val state = RichTextState().apply { setText("밑줄") }
        val input = EditorInput(state)
        val selection = state.selection
        val style = SpanStyle(textDecoration = TextDecoration.Underline)
        state.addSpanStyle(style)
        input.commitComposition(TextRange(0, 2))
        assertEquals("밑줄", input.field.text.toString())
        assertEquals(selection, input.field.selection)
        assertNull(input.field.composition)
        assertEquals(TextDecoration.Underline, state.currentSpanStyle.textDecoration)
    }

    /** 밑줄을 켜고 조합 중에 끈 뒤 이어 쓰면 뒤 글자에는 밑줄이 없음 */
    @Test
    fun underline_turned_off_mid_word_stays_off_for_the_next_letters() {
        val state = RichTextState()
        val input = EditorInput(state, fixKeyboard = false)
        state.toggleStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        input.apply(TextFieldValue("밑줄", TextRange(2), composition = TextRange(0, 2)))

        input.commitComposition()
        state.toggleStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        input.apply(TextFieldValue("밑줄 끝", TextRange(4), composition = TextRange(3, 4)))

        assertFalse(state.currentSpanStyle.textDecoration?.contains(TextDecoration.Underline) == true)
    }

    /** 삼성 키보드는 확정한 낱말을 다시 조합으로 잡은 뒤 이어 씀. 글은 그대로라 고른 서식도 그대로여야 함(S25에서 찍은 순서) */
    @Test
    fun a_keyboard_taking_the_word_back_keeps_the_picked_style() {
        val state = RichTextState()
        val input = EditorInput(state, fixKeyboard = false) {}
        fun compose(text: String, from: Int) = input.apply(TextFieldValue(text, TextRange(text.length), TextRange(from, text.length)))
        val red = SpanStyle(color = Color.Red)
        val blue = SpanStyle(color = Color.Blue)
        val bold = SpanStyle(fontWeight = FontWeight.Bold)

        state.restyle(add = red)
        listOf("ㅎ", "하", "한").forEach { compose(it, 0) }
        input.commitComposition()
        state.restyle(add = blue + bold)
        listOf("한", "한ㅎ", "한하", "한한", "한하나").forEach { compose(it, 0) }
        input.commitComposition()
        state.restyle(remove = listOf(bold))
        listOf("한하나", "한하나ㄷ", "한하나두", "한하나둘").forEach { compose(it, 0) }

        assertEquals("한하나둘", state.keyboardValue.text)
        assertEquals(listOf(Color.Red, Color.Blue, Color.Blue, Color.Blue), state.shown { it.color })
        assertEquals(listOf(null, FontWeight.Bold, FontWeight.Bold, null), state.shown { it.fontWeight })
    }

    /** 글자마다 화면에 보이는 서식. 겹치면 나중 것이 보임 */
    private fun <T> RichTextState.shown(value: (SpanStyle) -> T): List<T> = annotatedString.text.indices.map { at ->
        val styles = annotatedString.spanStyles.filter { at in it.start until it.end }
        value(styles.fold(SpanStyle()) { style, span -> style.merge(span.item) })
    }
}
