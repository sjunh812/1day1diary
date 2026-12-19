package org.sjhstudio.diary.app

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.sjhstudio.diary.app.dev.DevTool

class NotificationTapTest {
    @Test
    fun only_debug_write_alerts_open_the_editor() {
        for (tool in listOf(DevTool.REMINDER, DevTool.REMINDER_WRITTEN, DevTool.STREAK)) {
            assertTrue(opensWriteScreen(tool.notificationId(), debug = true))
            assertFalse(opensWriteScreen(tool.notificationId(), debug = false))
        }
        assertFalse(opensWriteScreen(DevTool.BACKUP.notificationId(), debug = true))
        assertTrue(opensWriteScreen("daily-reminder-1", debug = false))
        assertTrue(opensWriteScreen("streak-reminder", debug = false))
    }
}
