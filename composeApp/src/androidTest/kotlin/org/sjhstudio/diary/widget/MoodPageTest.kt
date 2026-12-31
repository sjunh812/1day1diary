package org.sjhstudio.diary.widget

import androidx.datastore.preferences.core.emptyPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodPageTest {
    @Test
    fun each_press_moves_one_page() {
        val second = emptyPreferences().nextMoodPage(TODAY)
        assertEquals(1, second.moodPage(TODAY))
        assertEquals(2, second.nextMoodPage(TODAY).moodPage(TODAY))
    }

    @Test
    fun a_new_day_starts_over() {
        val yesterday = emptyPreferences().nextMoodPage(YESTERDAY).nextMoodPage(YESTERDAY)
        assertEquals(0, yesterday.moodPage(TODAY))
        assertEquals(1, yesterday.nextMoodPage(TODAY).moodPage(TODAY))
    }

    private companion object {
        const val YESTERDAY = "2026-12-30"
        const val TODAY = "2026-12-31"
    }
}
