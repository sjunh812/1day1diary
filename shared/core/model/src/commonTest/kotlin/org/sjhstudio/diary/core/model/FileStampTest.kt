package org.sjhstudio.diary.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class FileStampTest {
    private val at = Instant.parse("2026-01-02T18:04:05.678Z")

    /** 이름순이 시간순이 되게 한 자리 수도 두 자리로 */
    @Test
    fun stamp_uses_device_time_and_two_digits() {
        assertEquals("2026-01-02_18-04-05", fileStamp(at, TimeZone.UTC))
        assertEquals("2026-01-03_03-04-05", fileStamp(at, TimeZone.of("Asia/Seoul")))
    }

    /** 같은 날 다시 만들어도 이름이 다름 */
    @Test
    fun backups_on_the_same_day_differ() {
        assertEquals("2026-01-02_18-04-06", fileStamp(at + 1.seconds, TimeZone.UTC))
    }
}
