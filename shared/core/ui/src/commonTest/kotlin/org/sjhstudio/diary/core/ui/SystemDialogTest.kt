package org.sjhstudio.diary.core.ui

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.model.ExpectedLeave

class SystemDialogTest {
    @AfterTest
    fun reset() = ExpectedLeave.clear()

    @Test
    fun a_second_tap_before_the_result_opens_no_second_window() {
        val dialog = SystemDialog()
        var launched = 0

        dialog.open { launched++ }
        dialog.open { launched++ }

        assertEquals(1, launched)
        assertTrue(ExpectedLeave.marked)
    }

    @Test
    fun the_window_opens_again_after_it_returns() {
        val dialog = SystemDialog()
        var launched = 0

        dialog.open { launched++ }
        dialog.closed()

        assertFalse(ExpectedLeave.marked)
        dialog.open { launched++ }
        assertEquals(2, launched)
    }
}
