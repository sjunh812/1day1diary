package org.sjhstudio.diary.app.dev

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.app.navigation.DeveloperKey
import org.sjhstudio.diary.app.navigation.FULL_SCREEN
import org.sjhstudio.diary.app.settings.settingsEntries

class DeveloperEntryTest {
    @Test
    fun developer_screen_uses_the_window_width_without_a_navigation_rail() {
        val entries = entryProvider<NavKey> {
            settingsEntries(push = {}, pop = {}, home = {})
        }
        assertEquals(true, entries(DeveloperKey).metadata[FULL_SCREEN])
    }
}
