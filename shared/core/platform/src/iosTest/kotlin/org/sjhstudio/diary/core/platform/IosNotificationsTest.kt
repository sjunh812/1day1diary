package org.sjhstudio.diary.core.platform

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import platform.Foundation.NSTimeZone
import platform.Foundation.defaultTimeZone
import platform.Foundation.setDefaultTimeZone
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneWithName

private val EVENING = LocalDateTime(2030, 5, 3, 21, 30)

class IosNotificationsTest {
    private val original = NSTimeZone.defaultTimeZone

    @AfterTest
    fun restore() = NSTimeZone.setDefaultTimeZone(original)

    /** 알림을 맞춘 뒤 앱을 열지 않고 다른 시간대로 감 */
    @Test
    fun a_reminder_comes_at_the_same_hour_in_another_time_zone() {
        moveTo("Asia/Seoul")
        val trigger = onceAt(EVENING.at("Asia/Seoul"))
        assertEquals(EVENING.at("Asia/Seoul").epochSeconds, trigger.nextTriggerDate()?.timeIntervalSince1970?.toLong())

        moveTo("America/New_York")
        assertEquals(EVENING.at("America/New_York").epochSeconds, trigger.nextTriggerDate()?.timeIntervalSince1970?.toLong())
    }

    private fun moveTo(zone: String) = NSTimeZone.setDefaultTimeZone(checkNotNull(NSTimeZone.timeZoneWithName(zone)))

    private fun LocalDateTime.at(zone: String): Instant = toInstant(TimeZone.of(zone))
}
