package org.sjhstudio.diary.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class DiaryCollapsingHeaderStateTest {
    @Test
    fun month_jump_collapses_the_whole_header_even_after_resizing() {
        val header = DiaryCollapsingHeaderState()
        header.measured(80f)
        header.snapToCollapsed()
        assertEquals(-80f, header.offset)
        header.measured(120f)
        assertEquals(-120f, header.offset)
    }

    @Test
    fun jump_before_first_measurement_overrides_restored_position() {
        val header = DiaryCollapsingHeaderState(initialFraction = 0.5f)
        header.snapToCollapsed()
        header.measured(80f)
        assertEquals(-80f, header.offset)
    }
}
