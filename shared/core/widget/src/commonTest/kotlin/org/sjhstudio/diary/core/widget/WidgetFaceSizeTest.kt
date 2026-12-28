package org.sjhstudio.diary.core.widget

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetFaceSizeTest {
    @Test
    fun nearest_drawn_size_is_used() {
        val used = listOf(15, 21, 22, 24, 34, 36, 38, 44, 60)
        assertEquals(listOf(16, 23, 23, 23, 36, 36, 36, 44, 44), used.map { WidgetFaceSize.nearest(it.dp).value.toInt() })
    }
}
