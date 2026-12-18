package org.sjhstudio.diary.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class ColorPadTest {
    @Test
    fun full_color_range_is_available_inside_the_handle_radius() {
        for (length in listOf(120f, 292f, 322f)) {
            assertEquals(0f, colorFraction(0f, length, 14f))
            assertEquals(0f, colorFraction(14f, length, 14f))
            assertEquals(0.5f, colorFraction(length / 2, length, 14f))
            assertEquals(1f, colorFraction(length - 14f, length, 14f))
            assertEquals(1f, colorFraction(length, length, 14f))
        }
    }
}
