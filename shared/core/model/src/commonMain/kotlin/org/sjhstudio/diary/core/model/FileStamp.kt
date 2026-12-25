package org.sjhstudio.diary.core.model

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime

private val FileStampFormat =
    LocalDateTime.Format {
        date(LocalDate.Formats.ISO)
        char('_')
        hour()
        char('-')
        minute()
        char('-')
        second()
    }

/** 백업 파일 이름에 넣는 시각(yyyy-MM-dd_HH-mm-ss). 날짜만 넣으면 하루에 두 번 백업할 때 이름이 겹침 */
fun fileStamp(at: Instant = Clock.System.now(), zone: TimeZone = TimeZone.currentSystemDefault()): String =
    at.toLocalDateTime(zone).format(FileStampFormat)
