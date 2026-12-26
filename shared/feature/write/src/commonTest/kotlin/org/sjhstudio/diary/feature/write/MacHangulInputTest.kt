package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals

/** 하드웨어 키보드는 한 번 그리는 사이 선택과 확정을 연달아 보냄 */
class MacHangulInputTest {
    private class Field {
        private val state = RichTextState()
        private val input = EditorInput(state, fixKeyboard = true)
        val value get() = state.keyboardValue

        fun select(start: Int, end: Int) = input.field.edit {
            selection = TextRange(start, end)
            input.accept(this)
        }

        fun insert(text: String) {
            input.field.edit {
                val picked = selection
                replace(picked.min, picked.max, text)
                selection = TextRange(picked.min + text.length)
                input.accept(this)
            }
            assertEquals(value.text, input.field.text.toString())
            assertEquals(value.selection, input.field.selection)
        }
    }

    /** "안"까지 친 뒤 ㄴ: 음절 선택, 같은 음절로 확정, 새 자모 */
    private fun Field.typeAnN() {
        insert("ㅇ")
        select(0, 1)
        insert("아")
        select(0, 1)
        insert("안")
        select(0, 1)
        insert("안")
        insert("ㄴ")
    }

    @Test
    fun the_previous_syllable_stays_when_the_next_one_starts() {
        val field = Field()
        field.typeAnN()
        assertEquals("안ㄴ", field.value.text)
        assertEquals(TextRange(2), field.value.selection)
    }

    @Test
    fun committing_identical_text_collapses_the_selection_before_the_next_key() {
        val field = Field()
        field.insert("안")
        field.select(0, 1)
        field.insert("안")
        assertEquals(TextRange(1), field.value.selection)
        field.insert("녕")
        assertEquals("안녕", field.value.text)
    }
}
