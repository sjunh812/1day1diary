package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.InkColor
import org.sjhstudio.diary.core.model.MarkColor
import org.sjhstudio.diary.core.model.RichStyle
import org.sjhstudio.diary.core.model.parseRichText
import org.sjhstudio.diary.core.model.richtext.RichTextSanitizer

/** 저장된 일기를 열고, 쓰고, 저장하고, 다시 열어도 글과 서식이 그대로인지. 저장 형식으로 쓸 수 있는 글을 무작위로 만듦 */
class SavedBodyRandomTest {
    /** 고치지 않고 저장해도 글자와 글자마다의 서식이 같음 */
    @Test
    fun opening_and_saving_keeps_every_letter_and_style() = rounds { random, colors ->
        val body = randomBody(random)
        val saved = colors.save(colors.open(body))
        assertEquals(body.letters(), saved.letters(), "$body\n$saved")
    }

    /** 저장한 글을 다시 열어 저장해도 더 바뀌지 않음 */
    @Test
    fun saving_again_changes_nothing() = rounds { random, colors ->
        val body = randomBody(random)
        val first = colors.save(colors.open(body))
        assertEquals(first.letters(), colors.save(colors.open(first)).letters(), "$body\n$first")
    }

    /** 이어 쓰고 지운 뒤 저장하면, 다시 연 편집기의 글이 닫을 때와 같음 */
    @Test
    fun edited_text_reopens_as_it_was() {
        for (ios in listOf(false, true)) {
            rounds { random, colors ->
                val body = randomBody(random)
                val state = colors.open(body)
                val input = EditorInput(state, fixKeyboard = ios) {}
                val log = ArrayList<String>()
                repeat(EDITS) { input.edit(random, log) }
                val saved = colors.save(state)
                assertEquals(
                    state.letters(colors),
                    saved.letters().filterNot {
                        it.first.isWhitespace() || it.first == BULLET
                    },
                    "iOS $ios\n$body\n$log\n$saved"
                )
                val reopened = colors.open(saved)
                assertEquals(state.lines(), reopened.lines(), "iOS $ios\n$body\n$log\n$saved")
                assertEquals(saved.letters(), colors.save(reopened).letters(), "iOS $ios\n$body\n$log\n$saved")
            }
        }
    }

    /** 글자 하나를 넣어도 다른 글자와 서식은 그대로 */
    @Test
    fun one_letter_changes_only_its_place() {
        for (ios in listOf(false, true)) {
            rounds { random, colors ->
                val body = randomBody(random)
                val state = colors.open(body)
                val input = EditorInput(state, fixKeyboard = ios) {}
                val at = random.nextInt(state.annotatedString.length + 1)
                input.replace(TextRange(at), "가")
                val saved = colors.save(state).letters()
                val index = saved.indexOfFirst { it.first == '가' }
                assertEquals(body.letters(), saved.filterIndexed { i, _ -> i != index }, "iOS $ios $at\n$body")
            }
        }
    }

    /** 연 뒤 끝까지 되돌려도 불러온 글이 남음 */
    @Test
    fun undo_does_not_go_past_the_opened_diary() = rounds { random, colors ->
        val body = randomBody(random)
        val state = colors.open(body)
        val input = EditorInput(state, fixKeyboard = false) {}
        val before = colors.save(state)
        val log = ArrayList<String>()
        repeat(EDITS) { input.edit(random, log) }
        repeat(EDITS * 4) { state.history.undo() }
        assertEquals(before, colors.save(state), "$body\n$log")
    }

    private fun EditorInput.edit(random: Random, log: MutableList<String>) {
        val size = state.annotatedString.length
        val at = random.nextInt(size + 1)
        when (random.nextInt(6)) {
            0 -> replace(TextRange(at), "\n").also { log += "$at 줄바꿈" }

            1 -> if (at < size) replace(TextRange(at, at + 1), "").also { log += "$at 지움" }

            2 -> {
                val end = random.nextInt(at, size + 1)
                state.selection = TextRange(at, end)
                replace(TextRange(at, end), "나").also { log += "$at~$end 덮어씀" }
            }

            else -> {
                val text = listOf("가", "나 ", "x").random(random)
                replace(TextRange(at), text).also { log += "$at '$text'" }
            }
        }
    }

    private fun rounds(block: (Random, EditorColors) -> Unit) {
        for (dark in listOf(false, true)) {
            val colors = EditorColors(diaryColors(dark))
            repeat(ROUNDS) { block(Random(it), colors) }
        }
    }

    private fun EditorColors.open(body: String) = RichTextState().apply { loadBody(toEditor(body), -1, writing = true) }

    private fun EditorColors.save(state: RichTextState) = RichTextSanitizer.sanitize(fromEditor(state.toHtml()))

    private fun RichTextState.lines() = toText().split('\n')

    /** 편집기에 보이는 글자와 서식. 저장한 글과 견주려고 공백과 글머리는 뺌 */
    private fun RichTextState.letters(colors: EditorColors): List<Pair<Char, Set<RichStyle>>> {
        val text = annotatedString
        return text.text.indices.filterNot { text.text[it].isWhitespace() || text.text[it] == BULLET }.map { at ->
            val style = text.spanStyles.filter { at in it.start until it.end }.fold(SpanStyle()) { all, span -> all.merge(span.item) }
            val styles = listOfNotNull(
                RichStyle.Bold.takeIf { style.fontWeight == FontWeight.Bold },
                RichStyle.Underline.takeIf { style.textDecoration == TextDecoration.Underline },
                colors.ink.entries.firstOrNull { it.value == style.color }?.let { RichStyle.Ink(it.key) },
                colors.mark.entries.firstOrNull { it.value == style.background }?.let { RichStyle.Mark(it.key) }
            )
            text.text[at] to styles.toSet()
        }
    }

    /** 글자와 그 글자에 보이는 서식. 색이 겹치면 나중에 그린 색만 보임 */
    private fun String.letters(): List<Pair<Char, Set<RichStyle>>> {
        val text = parseRichText(this)
        return text.text.mapIndexed { at, letter ->
            val styles = text.spans.filter { at in it.start until it.end }.map { it.style }
            letter to if (letter.isWhitespace()) emptySet() else styles.associateBy { it::class }.values.toSet()
        }
    }

    private fun randomBody(random: Random): String = buildString {
        repeat(random.nextInt(1, 5)) {
            if (random.nextInt(3) == 0) {
                append("<ul>")
                repeat(random.nextInt(1, 4)) { append("<li>").append(randomLine(random)).append("</li>") }
                append("</ul>")
            } else {
                val lines = List(random.nextInt(1, 4)) {
                    val mark = listOf("", "", "☐ ", "☑ ", "1. ", "- ").random(random)
                    mark + randomLine(random)
                }
                append("<p>").append(lines.joinToString("<br>")).append("</p>")
            }
        }
    }

    private fun randomLine(random: Random): String = buildString {
        repeat(random.nextInt(0, 4)) {
            val word = WORDS.random(random)
            append(
                when (random.nextInt(7)) {
                    0 -> "<b>$word</b>"
                    1 -> "<u>$word</u>"
                    2 -> """<span style="color:${InkColor.entries.random(random).hex}">$word</span>"""
                    3 -> """<span style="background-color:${MarkColor.entries.random(random).hex}">$word</span>"""
                    4 -> """<b><span style="color:${InkColor.entries.random(random).hex}">$word</span></b>"""
                    else -> word
                }
            )
        }
    }

    private companion object {
        const val ROUNDS = 400
        const val EDITS = 6
        const val BULLET = '•'
        val WORDS = listOf("하나", "둘 ", " 셋", "a", "b  c", "&lt;", "&amp;", "😀", "👨‍👩‍👧", "!", "ㄱ")
    }
}
