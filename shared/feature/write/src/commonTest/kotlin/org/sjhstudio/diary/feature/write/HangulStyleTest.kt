@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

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

/**
 * iOS 한글 키보드가 음절을 바꿔 넣는 동안 고른 서식이 이어지는지 확인
 * 순서는 iPhone 시뮬레이터의 키보드 호출(`setSelectedTextRange`, `deleteBackward`, `insertText`)을 그대로 옮김
 */
class HangulStyleTest {
    private val red = SpanStyle(color = Color.Red)
    private val blue = SpanStyle(color = Color.Blue)
    private val bold = SpanStyle(fontWeight = FontWeight.Bold)
    private val underline = SpanStyle(textDecoration = TextDecoration.Underline)

    private class Keyboard(val state: RichTextState = RichTextState()) {
        private val input = EditorInput(state, fixKeyboard = true)
        val text get() = state.annotatedString.text

        fun type(text: String) {
            val value = state.textFieldValue
            val (start, end) = value.selection.min to value.selection.max
            input.apply(TextFieldValue(value.text.replaceRange(start, end, text), TextRange(start + text.length)))
        }

        fun replaceAll(text: String) = input.apply(TextFieldValue(text, TextRange(text.length)))

        fun select(start: Int, end: Int = start) = input.apply(state.textFieldValue.copy(selection = TextRange(start, end)))

        fun delete() {
            val value = state.textFieldValue
            val (start, end) = value.selection.min to value.selection.max
            input.apply(TextFieldValue(value.text.removeRange(start, end), TextRange(start)))
        }

        /** 앞 글자([before])와 쓰던 음절을 골라 지우고, 앞 글자와 [syllables]를 차례로 다시 넣음 */
        fun recompose(syllables: String, before: String = state.textFieldValue.text.take(state.selection.min - 1).takeLast(1)) {
            val caret = state.selection.min
            select(caret - 1 - before.length, caret)
            delete()
            if (before.isNotEmpty()) type(before)
            if (syllables.isNotEmpty()) type(syllables)
        }

        /** 하드웨어 키보드는 다음 음절로 넘어갈 때 앞 음절을 골라 그대로 다시 넣음 */
        fun commit() {
            val caret = state.selection.min
            val syllable = text.substring(caret - 1, caret)
            select(caret - 1, caret)
            type(syllable)
        }

        /** 글자마다 화면에 보이는 서식을 봄. 서식이 겹치면 나중 것이 보임 */
        fun styled(has: (SpanStyle) -> Boolean): String {
            val shown = state.annotatedString
            return shown.text.indices.joinToString("") { at ->
                val styles = shown.spanStyles.filter { at in it.start until it.end }
                if (has(styles.fold(SpanStyle()) { style, span -> style.merge(span.item) })) "o" else "-"
            }
        }

        fun reds() = styled { it.color == Color.Red }

        fun blues() = styled { it.color == Color.Blue }
    }

    /** 자동 수정은 고르지 않고 낱말을 한 번에 바꿈. 짧아지면 커서도 앞으로 옴 */
    @Test
    fun a_word_replaced_by_a_shorter_one_is_taken_as_it_is() = with(Keyboard()) {
        for ((before, after) in listOf("오늘은" to "오늘", "한" to "", "helllo" to "hello")) {
            state.setText(before)
            replaceAll(after)
            assertEquals(after, text)
            assertEquals(TextRange(after.length), state.selection)
        }
    }

    @Test
    fun color_picked_after_a_space_stays_on_the_whole_word() = with(Keyboard()) {
        type("가")
        type(" ")
        state.addSpanStyle(red)
        type("ㅎ")
        recompose("하")
        recompose("한")
        type("ㄱ")
        recompose("그")
        recompose("글")

        assertEquals("가 한글", text)
        assertEquals("--oo", reds())
    }

    /** `한`에 `ㅏ`를 치면 `하나`가 한 번에 들어오고, 그다음 자모는 두 글자를 골라 바꿈 */
    @Test
    fun styles_stay_when_the_final_consonant_moves_to_the_next_syllable() = with(Keyboard()) {
        type("가")
        type(" ")
        state.toggleSpanStyle(bold)
        state.toggleSpanStyle(underline)
        state.addSpanStyle(red)
        type("ㅎ")
        recompose("하")
        recompose("한")
        recompose("하나")
        recompose("난")

        assertEquals("가 하난", text)
        assertEquals("--oo", reds())
        assertEquals("--oo", styled { it.fontWeight == FontWeight.Bold })
        assertEquals("--oo", styled { it.textDecoration?.contains(TextDecoration.Underline) == true })
    }

    @Test
    fun color_picked_inside_a_word_starts_from_the_next_syllable() = with(Keyboard()) {
        state.addSpanStyle(red)
        type("ㅎ")
        recompose("하")
        recompose("한")
        state.addSpanStyle(blue)
        recompose("않")
        assertEquals("o", reds())
        assertEquals(Color.Blue, state.currentSpanStyle.color)

        recompose("한하")
        recompose("한")
        type(" ")
        type("ㄱ")

        assertEquals("한한 ㄱ", text)
        assertEquals("o---", reds())
        assertEquals("-ooo", blues())
    }

    /** 앞 글자는 지웠다 다시 넣어도 제 서식을 지킴 */
    @Test
    fun the_letter_before_keeps_its_own_color() = with(Keyboard()) {
        state.addSpanStyle(red)
        type("가")
        state.removeSpanStyle(red)
        type("ㄴ")
        recompose("나")
        recompose("난")

        assertEquals("가난", text)
        assertEquals("o-", reds())
    }

    @Test
    fun the_letter_before_stays_plain_when_the_new_one_is_colored() = with(Keyboard()) {
        type("가")
        state.addSpanStyle(red)
        type("ㄴ")
        recompose("나")
        recompose("난")

        assertEquals("가난", text)
        assertEquals("-o", reds())
    }

    /** 이모지는 여러 칸이고 키보드는 통째로 골라 다시 넣음 */
    @Test
    fun color_stays_right_after_an_emoji() = with(Keyboard()) {
        for (emoji in listOf("❤️", "😀", "👩‍💻")) {
            type(emoji)
            state.addSpanStyle(red)
            type("ㅎ")
            recompose("하", before = emoji)
            recompose("한", before = emoji)
            state.removeSpanStyle(red)
        }

        assertEquals("❤️한😀한👩‍💻한", text)
        assertEquals("--o--o-----o", reds())
    }

    /** 줄 끝 공백은 그대로 두고 글자만 바꿈([EditorInput]) */
    @Test
    fun color_stays_on_a_new_line() = with(Keyboard()) {
        type("가")
        type("\n")
        state.addSpanStyle(red)
        type("ㅎ")
        recompose("하")
        recompose("한")
        recompose("하나")
        recompose("난")

        assertEquals("가\n하난", state.toText())
        assertEquals("--oo", reds())
    }

    /** 쓰던 글자를 지우고 색을 다시 고르면 새로 고른 색을 따름 */
    @Test
    fun color_picked_after_deleting_the_syllable_wins() = with(Keyboard()) {
        type("가")
        state.addSpanStyle(red)
        type("ㅎ")
        recompose("")
        assertEquals(Color.Red, state.currentSpanStyle.color)

        state.addSpanStyle(blue)
        type("ㄴ")
        recompose("나")
        type("ㄷ")

        assertEquals("가나ㄷ", text)
        assertEquals("---", reds())
        assertEquals("-oo", blues())
    }

    @Test
    fun color_stays_when_a_hardware_keyboard_commits_the_same_syllable() = with(Keyboard()) {
        type("안")
        state.addSpanStyle(red)
        commit()
        type("ㄴ")

        assertEquals("안ㄴ", text)
        assertEquals("-o", reds())
    }

    /** 고른 음절을 두고 다른 곳을 누르면 그 자리의 서식을 따름 */
    @Test
    fun moving_the_caret_drops_the_waiting_style() = with(Keyboard()) {
        type("가나")
        state.addSpanStyle(red)
        select(1, 2)
        select(1)

        assertEquals(Color.Unspecified, state.currentSpanStyle.color)
    }

    /** 사람이 낱말을 골라 지우고 다른 글을 쓸 때는 끼어들지 않음 */
    @Test
    fun a_word_deleted_by_hand_leaves_nothing_behind() = with(Keyboard()) {
        type("가 ")
        state.addSpanStyle(red)
        type("하")
        state.removeSpanStyle(red)
        type("나")
        select(2, 4)
        delete()
        type("ㄷ")
        recompose("다")
        type("ㄹ")

        assertEquals("가 다ㄹ", text)
        assertEquals("----", reds())
    }

    @Test
    fun plain_text_stays_plain() = with(Keyboard()) {
        type("ㅎ")
        recompose("하")
        recompose("한")
        recompose("하나")
        type(" ")
        type("ㄷ")

        assertEquals("하나 ㄷ", text)
        assertEquals(emptyList(), state.annotatedString.spanStyles.filter { it.item != SpanStyle() })
    }

    /** 일본어·중국어 키보드는 조합 범위를 통째로 바꿔 넣음 */
    @Test
    fun color_stays_when_marked_text_is_replaced() {
        val state = RichTextState()
        val input = EditorInput(state, fixKeyboard = true)
        input.apply(TextFieldValue("あ", TextRange(1)))
        state.addSpanStyle(red)
        input.apply(TextFieldValue("あk", TextRange(2), composition = TextRange(1, 2)))
        input.apply(TextFieldValue("あか", TextRange(2), composition = TextRange(1, 2)))

        assertEquals("-o", Keyboard(state).reds())
    }
}
