package org.sjhstudio.diary.core.designsystem.icon

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class MoodFaceLineTest {
    @Test
    fun small_face_has_a_relatively_thicker_line() {
        assertEquals(1.13f, moodFaceLine(18.dp).value, TOLERANCE)
        assertEquals(1.31f, moodFaceLine(28.dp).value, TOLERANCE)
        assertEquals(1.6f, moodFaceLine(44.dp).value, TOLERANCE)
    }

    @Test
    fun face_larger_than_a_cell_keeps_the_proportion_of_the_cell() {
        assertEquals(1.6f / 44, moodFaceLine(150.dp).value / 150, TOLERANCE)
    }

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
