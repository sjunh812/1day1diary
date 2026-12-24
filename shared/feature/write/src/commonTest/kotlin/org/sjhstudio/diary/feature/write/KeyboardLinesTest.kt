package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** 안드로이드 키보드가 보는 글. 줄을 바꿔도 키보드가 든 글과 입력칸이 넘기는 글이 같아야 키보드를 다시 연결하지 않음 */
class KeyboardLinesTest {
    /** 안드로이드 입력칸처럼 글을 따로 들고 바꿔 넘김. 편집기가 바꾼 글은 [draw]해야 알게 됨 */
    private class Field(body: String) {
        val state = RichTextState().apply { setHtml(body) }
        val input = EditorInput(state, fixKeyboard = false) {}
        var held = input.draw(state)
            private set

        val shown get() = input.shown(state.keyboardValue)
        val result get() = "${state.toHtml()} ${state.selection}"

        fun draw() {
            held = input.draw(state)
        }

        fun type(text: String) = replace(held.selection.min, held.selection.max, text)

        fun delete() {
            val picked = held.selection
            if (picked.max > 0) replace(if (picked.collapsed) picked.min - 1 else picked.min, picked.max, "")
        }

        fun pick(range: TextRange) = send(held.copy(selection = range))

        fun replace(start: Int, end: Int, text: String) =
            send(TextFieldValue(held.text.replaceRange(start, end, text), TextRange(start + text.length)))

        private fun send(new: TextFieldValue) {
            input.apply(new)
            held = new
        }
    }

    @Test
    fun lines_are_split_by_line_breaks() {
        assertEquals("하나 둘\n셋\n\n넷", Field("<p>하나 둘</p><p>셋</p><p></p><p>넷</p>").shown.text)
        assertEquals("• 하나\n\n셋", Field("<ul><li>하나</li><li></li></ul><p>셋</p>").shown.text)
        assertEquals("", Field("").shown.text)
    }

    @Test
    fun a_new_line_leaves_the_keyboard_as_it_is() {
        val field = Field("")
        "a\nb c\n\nd\n".forEach {
            field.type(it.toString())
            assertEquals(field.held, field.shown)
        }
        assertEquals("a\nb c\n\nd\n", field.state.toText())
    }

    @Test
    fun a_line_break_goes_where_the_caret_is() {
        val field = Field("<p>하나</p><p>둘</p>")
        field.pick(TextRange(2))
        field.type("\n")
        field.type("a")
        assertEquals("하나\na\n둘", field.state.toText())
    }

    @Test
    fun a_line_break_before_a_line_leaves_an_empty_line() {
        val field = Field("<p>하나</p><p>둘</p>")
        field.pick(TextRange(3))
        field.type("\n")
        field.type("a")
        assertEquals("하나\n\na둘", field.state.toText())
    }

    @Test
    fun replacing_text_over_lines_keeps_the_others() {
        val field = Field("<p>하나</p><p>둘</p><p>셋</p>")
        field.pick(TextRange(1, 4))
        field.type("a\nb")
        assertEquals("하a\nb\n셋", field.state.toText())
    }

    @Test
    fun a_word_changed_away_from_the_caret_keeps_the_lines() {
        val field = Field("<p>teh</p><p>둘</p><p>셋</p>")
        field.replace(0, 3, "the")
        assertEquals("the\n둘\n셋", field.state.toText())
    }

    /** 음성·손글씨 입력처럼 커서와 떨어진 줄에 글자가 들어와도 사이의 서식은 그대로 */
    @Test
    fun a_letter_added_away_from_the_caret_keeps_the_styles_between() {
        val field = Field("<p>하나</p><p><b>둘</b></p><p>셋</p>")
        field.pick(TextRange(field.state.annotatedString.length))
        field.replace(0, 0, "가")
        assertEquals(Field("<p>가하나</p><p><b>둘</b></p><p>셋</p>").state.toHtml(), field.state.toHtml())
    }

    /** 앱이 넣은 글머리를 입력칸이 아직 모를 때도 사용자가 지운 것으로 보지 않음 */
    @Test
    fun letters_after_a_new_bullet_stay_in_the_list() {
        val field = Field("<ul><li>하나</li><li>둘</li></ul><p>셋</p>")
        field.pick(TextRange("• 하나".length))
        "\na\ne\nt".forEach { field.type(it.toString()) }
        assertEquals("• 하나\n• a\n• e\n• t\n• 둘\n셋", field.state.toText())
    }

    @Test
    fun a_new_bullet_is_removed_before_drawing_too() {
        val field = Field("<ul><li>하나</li></ul>")
        field.pick(TextRange("• 하나".length))
        field.type("\n")
        field.delete()
        field.type("a")
        assertEquals("• 하나\na", field.state.toText())
    }

    @Test
    fun picks_before_drawing_stay_where_they_are() {
        val field = Field("<p>하나 둘 셋</p>")
        field.pick(TextRange(0, 2))
        field.state.selection = TextRange(1, 2)
        field.pick(TextRange(3, 4))
        assertEquals(TextRange(3, 4), field.state.selection)
    }

    /** 글머리에 커서를 두고 시작한 것은 뺌. 그 자리의 글머리를 입력칸이 알기 전에 이어서 지우면 무엇을 지웠는지 달라짐 */
    @Test
    fun typing_before_drawing_ends_like_typing_slowly() = repeat(ROUNDS) { seed ->
        val random = Random(seed)
        val body = BODIES[seed % BODIES.size]
        val keys = List(KEYS) { random.nextInt(DELETE + 1) }
        val text = Field(body).held.text
        val caret = (0..text.length).filter { at ->
            '•' !in text.substring((at - 1).coerceAtLeast(0), (at + 1).coerceAtMost(text.length))
        }.random(random)
        fun run(drawsAfterKey: () -> Boolean) = Field(body).apply {
            pick(TextRange(caret))
            draw()
            press(keys, drawsAfterKey)
        }.result
        val slow = run { true }
        assertEquals(slow, run { false }, "$seed: $body $caret $keys")
        assertEquals(slow, run { random.nextBoolean() }, "$seed: $body $caret $keys")
    }

    /** 편집기에 바로 넣은 것과 같음 */
    @Test
    fun the_editor_gets_the_same_input() = repeat(ROUNDS) { seed ->
        val random = Random(seed)
        val body = BODIES[seed % BODIES.size]
        val keys = List(KEYS) { random.nextInt(DELETE + 1) }
        val field = Field(body)
        val direct = RichTextState().apply { setHtml(body) }
        val caret = random.nextInt(field.held.text.length + 1)
        field.pick(TextRange(caret))
        direct.applyKeyboardValue(direct.keyboardValue.copy(selection = field.state.selection))
        field.draw()
        for (key in keys) {
            field.press(listOf(key)) { true }
            val value = direct.keyboardValue
            val at = value.selection.min
            val start = if (key == DELETE) (at - 1).coerceAtLeast(0) else at
            val text = if (key == DELETE) "" else LETTERS[key]
            if (key != DELETE || at > 0) {
                direct.applyKeyboardValue(TextFieldValue(value.text.replaceRange(start, at, text), TextRange(start + text.length)))
            }
            assertEquals("${direct.toHtml()} ${direct.selection}", field.result, "$seed: $body $caret $keys")
        }
    }

    private fun Field.press(keys: List<Int>, drawsAfterKey: () -> Boolean) {
        for (key in keys) {
            if (key == DELETE) delete() else type(LETTERS[key])
            if (drawsAfterKey()) draw()
        }
    }

    private companion object {
        const val ROUNDS = 400
        const val KEYS = 8
        val BODIES = listOf(
            "",
            "<p><b>하나</b> 둘</p><p></p><p>셋</p>",
            "<ul><li>하나</li><li>둘</li></ul><p>셋</p>",
            "<p><b>하나</b> 둘</p><ul><li></li><li>셋</li></ul>"
        )
        val LETTERS = listOf("a", "b", "나", " ", "\n", "\n")
        val DELETE = LETTERS.size
    }
}
