package org.sjhstudio.diary.core.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class TimePassedTest {
    private val now = Instant.parse("2026-11-01T00:00:00Z")

    @Test
    fun never_written_counts_as_passed() = assertTrue(null.passed(1.hours, now))

    @Test
    fun it_passes_exactly_at_the_interval() {
        assertFalse(now.passed(1.hours, now))
        assertFalse((now - 1.hours + 1.seconds).passed(1.hours, now))
        assertTrue((now - 1.hours).passed(1.hours, now))
    }

    /** 앞당겼던 기기 시각을 되돌리면 지난 기록이 앞날이 됨 */
    @Test
    fun a_record_from_the_future_counts_as_passed() = assertTrue((now + 1.seconds).passed(1.hours, now))
}
