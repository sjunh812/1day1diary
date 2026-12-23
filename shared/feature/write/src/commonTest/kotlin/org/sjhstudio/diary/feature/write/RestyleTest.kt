@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.model.Checklist

/** 도구로 서식을 바꿔도 고르지 않은 글자의 자리와 서식은 그대로인지 */
class RestyleTest {
    private val inks = listOf(Color.Red, Color.Blue, Color.Green).map { SpanStyle(color = it) }
    private val red = inks[0]
    private val blue = inks[1]
    private val bold = SpanStyle(fontWeight = FontWeight.Bold)
    private val underline = SpanStyle(textDecoration = TextDecoration.Underline)

    /** 빨강 `ab` 뒤에 굵은 빨강 `cd` */
    private fun redThenBold() = RichTextState().apply {
        restyle(inks, red)
        write("ab")
        restyle(add = bold)
        write("cd")
    }

    @Test
    fun clearing_a_color_leaves_the_bold_text_after_it() {
        val state = redThenBold()
        state.selection = TextRange(0, 2)
        state.restyle(inks)

        assertEquals("a:- b:- c:Rb d:Rb", state.letters())
    }

    @Test
    fun a_letter_typed_without_the_color_stays_at_the_caret() {
        val state = redThenBold()
        state.selection = TextRange(2)
        state.restyle(inks)
        state.write("y")

        assertEquals("a:R b:R y:- c:Rb d:Rb", state.letters())
    }

    @Test
    fun composing_a_bold_syllable_keeps_the_color_after_it() {
        val state = RichTextState()
        state.restyle(inks, red)
        state.write("abcd")
        state.selection = TextRange(2)
        state.toggleStyle(bold)
        for (syllable in listOf("ㄱ", "가", "간")) state.compose(2, syllable)

        assertEquals("a:R b:R 간:Rb c:R d:R", state.letters())
    }

    @Test
    fun the_default_color_picked_after_another_color_is_used() {
        val state = RichTextState()
        state.restyle(inks, red)
        state.write("a")
        state.restyle(inks, blue)
        state.restyle(inks)
        state.write("b")

        assertEquals("a:R b:-", state.letters())
    }

    @Test
    fun a_loaded_diary_with_nested_styles_is_edited_in_place() {
        val state = RichTextState()
        state.loadBody("""<p><span style="color: rgba(255, 0, 0, 1.0);">ab<b>cd</b>ef</span></p>""", caret = 0, writing = false)
        val before = state.letters()
        state.selection = TextRange(0, 2)
        state.restyle(add = bold)
        state.restyle(remove = listOf(bold))

        assertEquals("abcdef", state.annotatedString.text)
        assertEquals(before, state.letters())
    }

    /** 색을 바꾸는 일은 되돌리기 한 번 */
    @Test
    fun one_undo_takes_back_a_color() {
        for (first in listOf(null, blue)) {
            val state = RichTextState()
            state.restyle(inks, first)
            state.write("ab")
            state.selection = TextRange(0, 2)
            val before = state.letters()

            state.restyle(inks, red)
            assertEquals("a:R b:R", state.letters())
            state.history.undo()
            state.normalize()

            assertEquals(before, state.letters())
        }
    }

    /** 표시까지 통째로 고르고 체크리스트나 글머리 목록을 눌러도 낱말의 색은 그대로 */
    @Test
    fun a_list_tool_on_a_picked_line_keeps_the_color() {
        val tools =
            listOf<RichTextState.() -> Unit>(
                { changeChecklistLines(Checklist::toggleLines) },
                { toggleList() }
            )
        for (tool in tools) {
            val state = RichTextState()
            state.write("ab c")
            state.changeChecklistLines(Checklist::toggleLines)
            state.selection = TextRange(2, 4)
            state.restyle(inks, red)
            state.selection = TextRange(0, state.annotatedString.text.length)
            state.tool()

            assertEquals("a:R b:R  :- c:-", state.letters().removePrefix("•:-  :- "))
        }
    }

    /** 체크 표시를 눌러도 고른 범위와 서식은 그대로 */
    @Test
    fun checking_an_item_keeps_the_selection_and_the_color() {
        val state = RichTextState()
        state.write("ab c")
        state.changeChecklistLines(Checklist::toggleLines)
        state.selection = TextRange(2, 4)
        state.restyle(inks, red)
        state.selection = TextRange(0, 6)
        state.applyEdit(Checklist.toggle(state.toText(), 0))

        assertEquals(TextRange(0, 6), state.selection)
        assertEquals("${Checklist.DONE}:-  :- a:R b:R  :- c:-", state.letters())
    }

    /** 무작위로 쓰고 지우고 서식을 바꿈. 바뀐 글자 말고는 모두 그대로이고, 새 글자는 도구 줄에 보이는 서식을 따름 */
    @Test
    fun random_edits_only_change_what_was_edited() {
        repeat(ROUNDS) { seed ->
            val random = Random(seed)
            val state = RichTextState()
            val log = mutableListOf<String>()
            repeat(STEPS) { step(state, random, log) }
        }
    }

    /** 목록 도구와 줄바꿈은 어디에서 눌러도 글자와 서식을 바꾸지 않음 */
    @Test
    fun random_list_edits_keep_every_letter_and_style() {
        repeat(ROUNDS) { seed ->
            val random = Random(seed)
            val state = RichTextState()
            val log = mutableListOf<String>()
            repeat(STEPS / 2) { step(state, random, log) }
            repeat(STEPS) {
                val before = state.marks().filter { it.first.isLetter() }
                val size = state.annotatedString.text.length
                val at = random.nextInt(size + 1)
                state.selection = TextRange(at, if (random.nextBoolean()) at else random.nextInt(at, size + 1))
                log += "${state.selection} ${state.letters()}"
                when (random.nextInt(3)) {
                    0 -> state.changeChecklistLines(Checklist::toggleLines)

                    1 -> state.toggleList()

                    else -> {
                        state.selection = TextRange(state.selection.min)
                        state.write("\n")
                    }
                }
                val after = state.marks().filter { it.first.isLetter() }
                assertEquals(before, after, (log.takeLast(3) + state.letters()).joinToString("\n"))
            }
        }
    }

    private fun step(state: RichTextState, random: Random, log: MutableList<String>) {
        val before = state.marks()
        val size = before.size
        val at = random.nextInt(size + 1)
        val end = random.nextInt(at, size + 1)
        val expected = when (random.nextInt(6)) {
            0 -> before.also { state.selection = TextRange(at) }

            1, 2 -> {
                val caret = state.selection
                val shown = state.currentSpanStyle.mark()
                val typed = LETTERS.random(random)
                state.write(typed.toString())
                val style = when {
                    caret.collapsed -> shown

                    // 줄바꿈부터 골라 덮어쓰면 따를 글자가 없어 편집기가 정한 서식을 그대로 받음
                    before[caret.min].first == ' ' -> state.marks()[caret.min].second

                    else -> before[caret.min].second
                }
                before.take(caret.min) + mark(typed, style) + before.drop(caret.max)
            }

            3 -> {
                state.selection = TextRange(at, end)
                state.write("")
                before.take(at) + before.drop(end)
            }

            4 -> {
                val syllables = listOf("ㄱ", "가", "간")
                val caret = state.selection.max
                state.selection = TextRange(caret)
                if (random.nextBoolean()) state.pick(random)
                val style = state.currentSpanStyle.mark()
                syllables.forEach { state.compose(caret, it) }
                state.commitComposition()
                before.take(caret) + ('간' to style) + before.drop(caret)
            }

            else -> {
                state.selection = TextRange(at, end)
                val change = state.pick(random)
                before.mapIndexed { i, (letter, style) -> mark(letter, if (i in at until end) change(style) else style) }
            }
        }
        log += "${state.selection} ${state.letters()}"
        assertEquals(expected, state.marks(), log.takeLast(4).joinToString("\n"))
    }

    /** 도구 하나를 누름. 고른 글자의 서식이 어떻게 바뀌어야 하는지를 돌려줌 */
    private fun RichTextState.pick(random: Random): (String) -> String = when (random.nextInt(3)) {
        0 -> {
            val on = currentSpanStyle.fontWeight == FontWeight.Bold
            toggleStyle(bold);
            { style -> style.with("b", !on) }
        }

        1 -> {
            val on = currentSpanStyle.textDecoration == TextDecoration.Underline
            toggleStyle(underline);
            { style -> style.with("u", !on) }
        }

        else -> {
            val ink = (inks + null).random(random)
            restyle(inks, ink);
            { style -> (ink?.mark() ?: "") + style.filter { it.isLowerCase() } }
        }
    }

    private fun String.with(mark: String, on: Boolean): String {
        val kept = replace(mark, "")
        val marks = if (on) kept + mark else kept
        return marks.filter { it.isUpperCase() } + marks.filter { it.isLowerCase() }.toList().sorted().joinToString("")
    }

    private fun RichTextState.write(text: String) {
        val value = textFieldValue
        val start = value.selection.min
        val body = value.text.substring(0, start) + text + value.text.substring(value.selection.max)
        input(TextFieldValue(body, TextRange(start + text.length)))
    }

    /** 안드로이드 키보드처럼 [start]의 조합 글자를 통째로 바꿈 */
    private fun RichTextState.compose(start: Int, syllable: String) {
        val value = textFieldValue
        val end = value.composition?.max ?: start
        val body = value.text.substring(0, start) + syllable + value.text.substring(end)
        input(TextFieldValue(body, TextRange(start + 1), TextRange(start, start + 1)))
    }

    private fun RichTextState.marks(): List<Pair<Char, String>> =
        annotatedString.text.mapIndexed { i, letter -> mark(letter, getSpanStyle(TextRange(i, i + 1)).mark()) }

    /** 편집기는 줄바꿈을 공백으로 들고 있고 그 자리에는 서식이 없음 */
    private fun mark(letter: Char, style: String) = if (letter == '\n' || letter == ' ') ' ' to "" else letter to style

    private fun RichTextState.letters() = marks().joinToString(" ") { (letter, style) -> "$letter:${style.ifEmpty { "-" }}" }

    private fun SpanStyle.mark(): String {
        val ink = when (color) {
            Color.Red -> "R"
            Color.Blue -> "B"
            Color.Green -> "G"
            else -> ""
        }
        val weight = if (fontWeight == FontWeight.Bold) "b" else ""
        val line = if (textDecoration == TextDecoration.Underline) "u" else ""
        return ink + weight + line
    }

    private companion object {
        const val ROUNDS = 200
        const val STEPS = 40
        const val LETTERS = "abcdefgh\n"
    }
}
