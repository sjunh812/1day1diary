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
import org.sjhstudio.diary.core.designsystem.theme.diaryColors

/**
 * iOS 한글 키보드가 음절을 바꿔 넣는 동안 고른 서식이 이어지는지 확인
 * 순서는 iPhone 시뮬레이터의 키보드 호출(`setSelectedTextRange`, `deleteBackward`, `insertText`)을 그대로 옮김
 */
class HangulStyleTest {
    private val red = SpanStyle(color = INK_RED)
    private val blue = SpanStyle(color = INK_BLUE)
    private val bold = SpanStyle(fontWeight = FontWeight.Bold)
    private val underline = SpanStyle(textDecoration = TextDecoration.Underline)

    private class Keyboard(val state: RichTextState = RichTextState()) {
        private val endings = mutableListOf<() -> Unit>()
        private val input = EditorInput(state, fixKeyboard = true) { endings += it }
        val text get() = state.annotatedString.text

        /** 키 한 번. 그 안의 호출([calls])이 모두 끝난 뒤에 끝을 알림 */
        private fun key(calls: () -> Unit) {
            calls()
            endings.forEach { it() }
            endings.clear()
        }

        fun type(text: String) = key { insert(text) }

        fun select(start: Int, end: Int = start) = key { pick(start, end) }

        fun delete() = key { erase() }

        fun replaceAll(text: String) = key { input.apply(TextFieldValue(text, TextRange(text.length))) }

        private fun insert(text: String) {
            val value = input.draw(state)
            val (start, end) = value.selection.min to value.selection.max
            input.apply(TextFieldValue(value.text.replaceRange(start, end, text), TextRange(start + text.length)))
        }

        /** 편집기는 클립보드를 읽을 때 서식 있는 글을 들고 있다가 이어서 들어온 같은 글에 입힘 */
        fun paste(html: String, text: String) {
            input.clipboard.preparePaste(ClipboardText(text, html))
            type(text)
        }

        private fun pick(start: Int, end: Int) = input.apply(input.draw(state).copy(selection = TextRange(start, end)))

        private fun erase() {
            val value = input.draw(state)
            val (start, end) = value.selection.min to value.selection.max
            input.apply(TextFieldValue(value.text.removeRange(start, end), TextRange(start)))
        }

        /** 자모 하나만 남은 글자를 지움. 키보드는 그 글자만 골라 지우고 아무것도 다시 넣지 않음 */
        fun backspace(before: String = "") = key {
            val caret = state.selection.min
            pick(caret - 1 - before.length, caret)
            erase()
        }

        /** `하나`에서 자모를 지우면 `한`. 두 글자를 앞 글자만 남겼다가, 그 글자를 받침 있는 글자로 바꿈 */
        fun pullBack(first: String, syllable: String) = key {
            val caret = state.selection.min
            pick(caret - 2, caret)
            erase()
            insert(first)
            swap(syllable)
        }

        /** 앞 글자([before])와 쓰던 음절을 골라 지우고, 앞 글자와 [syllables]를 차례로 다시 넣음 */
        fun recompose(syllables: String, before: String = letterBefore()) = key { swap(syllables, before) }

        private fun letterBefore() = input.readByKeyboard(input.draw(state).text, 0).take(state.selection.min - 1).takeLast(1)

        private fun swap(syllables: String, before: String = letterBefore()) {
            val caret = state.selection.min
            pick(caret - 1 - before.length, caret)
            erase()
            if (before.isNotEmpty()) insert(before)
            insert(syllables)
        }

        /** 하드웨어 키보드는 다음 음절로 넘어갈 때 앞 음절을 골라 그대로 다시 넣음 */
        fun commitAndType(letter: String) = key {
            val caret = state.selection.min
            val syllable = text.substring(caret - 1, caret)
            pick(caret - 1, caret)
            insert(syllable)
            insert(letter)
        }

        /** 글자마다 화면에 보이는 서식을 봄. 서식이 겹치면 나중 것이 보임 */
        fun styled(has: (SpanStyle) -> Boolean): String {
            val shown = state.annotatedString
            return shown.text.indices.joinToString("") { at ->
                val styles = shown.spanStyles.filter { at in it.start until it.end }
                if (has(styles.fold(SpanStyle()) { style, span -> style.merge(span.item) })) "o" else "-"
            }
        }

        fun reds() = styled { it.color == INK_RED }

        fun blues() = styled { it.color == INK_BLUE }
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
        state.restyle(add = red)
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
        state.toggleStyle(bold)
        state.toggleStyle(underline)
        state.restyle(add = red)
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
        state.restyle(add = red)
        type("ㅎ")
        recompose("하")
        recompose("한")
        state.restyle(add = blue)
        recompose("않")
        assertEquals("o", reds())
        assertEquals(INK_BLUE, state.currentSpanStyle.color)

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
        state.restyle(add = red)
        type("가")
        state.restyle(remove = listOf(red))
        type("ㄴ")
        recompose("나")
        recompose("난")

        assertEquals("가난", text)
        assertEquals("o-", reds())
    }

    @Test
    fun the_letter_before_stays_plain_when_the_new_one_is_colored() = with(Keyboard()) {
        type("가")
        state.restyle(add = red)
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
            state.restyle(add = red)
            type("ㅎ")
            recompose("하", before = emoji)
            recompose("한", before = emoji)
            state.restyle(remove = listOf(red))
        }

        assertEquals("❤️한😀한👩‍💻한", text)
        assertEquals("--o--o-----o", reds())
    }

    /** 줄 끝 공백은 그대로 두고 글자만 바꿈([EditorInput]) */
    @Test
    fun color_stays_on_a_new_line() = with(Keyboard()) {
        type("가")
        type("\n")
        state.restyle(add = red)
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
        state.restyle(add = red)
        type("ㅎ")
        backspace()
        assertEquals(INK_RED, state.currentSpanStyle.color)

        state.restyle(add = blue)
        type("ㄴ")
        recompose("나")
        type("ㄷ")

        assertEquals("가나ㄷ", text)
        assertEquals("---", reds())
        assertEquals("-oo", blues())
    }

    /** 자모를 친 뒤 서식을 바꾸고 그 자모를 지우면, 다음 글자부터 바꾼 서식을 따름 */
    @Test
    fun a_style_picked_before_deleting_a_letter_starts_right_away() {
        for (first in listOf("", "가", "가 ", "가\n")) {
            with(Keyboard()) {
                if (first.isNotEmpty()) type(first)
                type("ㅎ")
                state.restyle(add = red)
                backspace()
                assertEquals(INK_RED, state.currentSpanStyle.color)

                type("ㄴ")
                recompose("나", before = if (first.isEmpty()) "" else text.takeLast(2).take(1))
                type("ㄷ")

                assertEquals("-".repeat(first.length) + "oo", reds())
            }
        }
    }

    @Test
    fun a_style_turned_off_before_deleting_a_letter_stays_off() {
        for (first in listOf("", "가", "가 ")) {
            with(Keyboard()) {
                if (first.isNotEmpty()) type(first)
                state.restyle(add = red)
                type("ㅎ")
                state.restyle(remove = listOf(red))
                backspace()
                type(" ")
                type("a")

                assertEquals("-".repeat(first.length + 2), reds())
            }
        }
    }

    /** 받침을 되돌리는 동안에도 앞 글자와 받침은 제 서식을, 그다음 글자는 고른 서식을 따름 */
    @Test
    fun styles_stay_when_a_deleted_vowel_pulls_the_consonant_back() {
        for (first in listOf("", "가", "가 ")) {
            with(Keyboard()) {
                if (first.isNotEmpty()) type(first)
                state.restyle(add = red)
                type("ㅎ")
                recompose("하")
                recompose("한")
                recompose("하나")
                state.restyle(add = blue)
                pullBack("하", "한")
                type("ㄱ")

                assertEquals(first + "한ㄱ", text)
                assertEquals("-".repeat(first.length) + "o-", reds())
                assertEquals("-".repeat(first.length) + "-o", blues())
            }
        }
    }

    /** 추천에서 고른 이모지는 한 글자가 두 칸이라 나누면 깨짐 */
    @Test
    fun an_emoji_picked_from_suggestions_has_one_style() {
        for (first in listOf("", "가")) {
            with(Keyboard()) {
                state.restyle(add = blue)
                if (first.isNotEmpty()) type(first)
                type("꽃")
                state.restyle(listOf(blue), red)
                recompose("🌸", first)

                assertEquals("$first🌸", text)
                assertEquals("-".repeat(first.length) + "oo", reds())
            }
        }
    }

    /** 지운 글자의 색, 고른 색, 커서 앞 글자의 색이 모두 다른 경우 */
    @Test
    fun the_default_color_picked_before_deleting_a_letter_stays() = with(Keyboard()) {
        state.restyle(add = red)
        type("가")
        state.restyle(listOf(red), blue)
        type("ㅎ")
        state.restyle(listOf(blue))
        backspace()
        type("ㅎ")

        assertEquals("가ㅎ", text)
        assertEquals("o-", reds())
        assertEquals("--", blues())
    }

    /** 공백과 글자를 골라 지운 뒤 새로 친 공백은 키보드가 다시 넣는 공백이 아님 */
    @Test
    fun a_space_typed_after_deleting_a_letter_with_its_space_is_kept() {
        val deletes = listOf<Keyboard.() -> Unit>({ backspace(before = " ") }, {
            select(1, 3)
            delete()
        })
        for (deleteLetter in deletes) {
            with(Keyboard()) {
                type("가 나")
                deleteLetter()
                val rest = text
                type(" ")

                assertEquals("$rest ", text)
            }
        }
    }

    /** 사람이 두 글자를 골라 지운 뒤 같은 글자를 쳐도 지운 글자의 서식이 돌아오지 않음 */
    @Test
    fun the_same_letter_typed_after_deleting_a_picked_word_is_plain() = with(Keyboard()) {
        type("a")
        state.restyle(add = red)
        type("3")
        type("시")
        state.restyle(remove = listOf(red))
        select(1, 3)
        delete()
        type("3")

        assertEquals("a3", text)
        assertEquals("--", reds())
    }

    @Test
    fun color_stays_when_a_hardware_keyboard_commits_the_same_syllable() = with(Keyboard()) {
        type("안")
        state.restyle(add = red)
        commitAndType("ㄴ")

        assertEquals("안ㄴ", text)
        assertEquals("-o", reds())
    }

    /** 고른 음절을 두고 다른 곳을 누르면 그 자리의 서식을 따름 */
    @Test
    fun moving_the_caret_drops_the_waiting_style() = with(Keyboard()) {
        type("가나")
        state.restyle(add = red)
        select(1, 2)
        select(1)

        assertEquals(Color.Unspecified, state.currentSpanStyle.color)
    }

    /** 사람이 낱말을 골라 지우고 다른 글을 쓸 때는 끼어들지 않음 */
    @Test
    fun a_word_deleted_by_hand_leaves_nothing_behind() = with(Keyboard()) {
        type("가 ")
        state.restyle(add = red)
        type("하")
        state.restyle(remove = listOf(red))
        type("나")
        select(2, 4)
        delete()
        type("ㄷ")
        recompose("다")
        type("ㄹ")

        assertEquals("가 다ㄹ", text)
        assertEquals("----", reds())
    }

    /** 긴 글을 골라 잘라내는 것은 키보드가 음절을 바꾸는 동작이 아님 */
    @Test
    fun text_cut_and_pasted_back_keeps_each_style() = with(Keyboard()) {
        state.restyle(add = red)
        type("어제")
        state.restyle(remove = listOf(red))
        type(" 본 ")
        state.restyle(add = bold)
        type("책")
        val html = state.toHtml()
        select(0, 6)
        delete()
        paste(html, "어제 본 책")

        assertEquals("어제 본 책", text)
        assertEquals("oo----", reds())
        assertEquals("-----o", styled { it.fontWeight == FontWeight.Bold })
    }

    @Test
    fun text_pasted_right_after_deleting_a_syllable_keeps_its_style() {
        val html = RichTextState().apply { setText("하루 기록") }.apply { addSpanStyle(bold, TextRange(0, 2)) }.toHtml()
        for (pasted in listOf("하루 기록" to html, "하루" to "<p><b>하루</b></p>")) {
            with(Keyboard()) {
                type("가")
                type("ㅎ")
                backspace()
                paste(pasted.second, pasted.first)

                assertEquals("가" + pasted.first, text)
                assertEquals("-oo", styled { it.fontWeight == FontWeight.Bold }.take(3))
                assertEquals(pasted.first.length - 2, styled { it.fontWeight == FontWeight.Bold }.drop(3).count { it == '-' })
            }
        }
    }

    /** 서식 없는 글은 커서의 서식 하나로 들어감 */
    @Test
    fun plain_text_pasted_after_deleting_a_syllable_has_one_style() = with(Keyboard()) {
        type("가")
        state.restyle(add = red)
        type("하")
        backspace()
        type("하루 기록")

        assertEquals("가하루 기록", text)
        assertEquals("-ooooo", reds())
    }

    /** 짧은 낱말을 골라 서식을 바꾸고 이어 쓰면 바꾼 서식을 따름 */
    @Test
    fun a_style_given_to_a_picked_word_goes_on() = with(Keyboard()) {
        type("오늘")
        select(0, 2)
        state.restyle(add = red)
        select(2)
        type("ㅇ")
        recompose("은")

        assertEquals("오늘은", text)
        assertEquals("ooo", reds())
    }

    /** 한자는 한글 키보드가 바꿔 넣는 글자가 아니라 고른 공백까지 지움 */
    @Test
    fun a_picked_space_and_chinese_character_are_both_deleted() = with(Keyboard()) {
        type("가 字")
        select(1, 3)
        delete()

        assertEquals("가", text)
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
        val input = EditorInput(state, fixKeyboard = true) {}
        input.apply(TextFieldValue("あ", TextRange(1)))
        state.restyle(add = red)
        input.apply(TextFieldValue("あk", TextRange(2), composition = TextRange(1, 2)))
        input.apply(TextFieldValue("あか", TextRange(2), composition = TextRange(1, 2)))

        assertEquals("-o", Keyboard(state).reds())
    }
}

// 저장하는 색만 붙여넣을 때 남음
private val INK_RED = diaryColors(dark = false).ink.red
private val INK_BLUE = diaryColors(dark = false).ink.blue
