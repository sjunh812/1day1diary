package org.sjhstudio.diary.widget

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class NextDayTest {
    /** 자정이 없는 날(칠레의 서머타임 시작)에는 그날의 첫 시각 */
    @Test
    fun a_day_without_midnight_starts_at_its_first_hour() {
        val santiago = ZoneId.of("America/Santiago")
        val saturdayNight = ZonedDateTime.of(2026, 9, 5, 23, 30, 0, 0, santiago)
        assertEquals(ZonedDateTime.of(2026, 9, 6, 1, 0, 0, 0, santiago), nextDay(saturdayNight))
    }

    @Test
    fun an_ordinary_day_starts_at_midnight() {
        val seoul = ZoneId.of("Asia/Seoul")
        val evening = ZonedDateTime.of(2026, 12, 31, 21, 5, 0, 0, seoul)
        assertEquals(ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, seoul), nextDay(evening))
    }
}
