package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UndrawnWidgetsTest {
    private val undrawn = UndrawnWidgets()

    @Test
    fun a_widget_stays_undrawn_until_it_is_drawn() {
        undrawn.drawn(5, complete = false)
        // 다른 위젯은 그렸음
        undrawn.drawn(6, complete = true)
        assertTrue(undrawn.any)
        undrawn.drawn(5, complete = true)
        assertFalse(undrawn.any)
    }

    /** 지운 위젯이 남으면 앱을 열 때마다 모두 다시 그림 */
    @Test
    fun a_removed_widget_is_forgotten() {
        undrawn.drawn(5, complete = false)
        undrawn.drawn(6, complete = false)
        undrawn.keepOnly(setOf(6))
        assertTrue(undrawn.any)
        undrawn.keepOnly(emptySet())
        assertFalse(undrawn.any)
    }
}
