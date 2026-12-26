package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class DriveConsentWindowTest {
    private val before = DriveConsentLauncher { null }
    private val after = DriveConsentLauncher { null }
    private val window = DriveConsentWindow()

    /** 화면을 돌리면 새 화면이 먼저 걸고 앞 화면이 늦게 닫힘 */
    @Test
    fun theOldScreenClosingLateLeavesTheNewOne() {
        window.attach(before)
        window.attach(after)

        window.detach(before)

        assertSame(after, window.launcher)
    }

    @Test
    fun theLastScreenTakesItsOwnAway() {
        window.attach(after)

        window.detach(after)

        assertNull(window.launcher)
    }
}
