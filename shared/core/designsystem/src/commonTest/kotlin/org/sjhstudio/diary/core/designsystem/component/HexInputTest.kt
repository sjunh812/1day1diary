package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class HexInputTest {
    private fun typed(before: String, at: Int, text: String): TextFieldState = TextFieldState(before).apply {
        edit {
            insert(at, text)
            placeCursorBeforeCharAt(at + text.length)
            with(HexInput as InputTransformation) { transformInput() }
        }
    }

    @Test
    fun keeps_the_cursor_when_a_lowercase_letter_is_typed_in_the_middle() {
        val field = typed("12345", at = 2, text = "a")
        assertEquals("12A345", field.text.toString())
        assertEquals(TextRange(3), field.selection)
    }

    @Test
    fun drops_other_letters_and_keeps_six() {
        assertEquals("6E56CF", typed("", at = 0, text = "#6e56cf").text.toString())
        assertEquals("ABCDEF", typed("", at = 0, text = "abcdefab").text.toString())
    }
}
