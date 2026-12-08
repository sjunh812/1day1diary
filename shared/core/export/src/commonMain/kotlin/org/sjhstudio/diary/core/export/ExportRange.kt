package org.sjhstudio.diary.core.export

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.yearMonth

/** 내보낼 일기 범위. 기간 칩 하나가 하나 */
sealed interface ExportRange {
    data object ThisMonth : ExportRange

    data object LastMonth : ExportRange

    data object ThisYear : ExportRange

    data object All : ExportRange

    /** 직접 선택. [from]과 [to] 둘 다 넣음 */
    data class Custom(val from: LocalDate, val to: LocalDate) : ExportRange

    /** 상세에서 고른 일기 한 편 */
    data class Single(val entryId: String, val date: LocalDate) : ExportRange
}

/** 시작일과 끝날(둘 다 넣음) */
data class ExportPeriod(val from: LocalDate, val to: LocalDate)

/** [today] 기준 날짜 범위. 전체는 저장 형식이 받는 가장 이른 날부터 가장 늦은 날까지 */
fun ExportRange.period(today: LocalDate): ExportPeriod = when (this) {
    ExportRange.ThisMonth -> today.yearMonth.let { ExportPeriod(it.firstDay, it.lastDay) }
    ExportRange.LastMonth -> today.yearMonth.minusMonth().let { ExportPeriod(it.firstDay, it.lastDay) }
    ExportRange.ThisYear -> ExportPeriod(LocalDate(today.year, Month.JANUARY, 1), YearMonth(today.year, Month.DECEMBER).lastDay)
    ExportRange.All -> ExportPeriod(EARLIEST, LATEST)
    is ExportRange.Custom -> if (from <= to) ExportPeriod(from, to) else ExportPeriod(to, from)
    is ExportRange.Single -> ExportPeriod(date, date)
}

/**
 * 파일 이름 `<앞머리>_<기간>.<확장자>`(조사 R6)
 * 날짜를 ISO 숫자로 두어 파일 앱에서 차례로 놓임
 * 전체는 실제로 담은 첫 일기와 마지막 일기 날짜를 씀
 */
fun exportFileName(prefix: String, range: ExportRange, today: LocalDate, written: ExportPeriod?, extension: String): String {
    val label = when (range) {
        ExportRange.ThisMonth, ExportRange.LastMonth -> range.period(today).from.yearMonth.iso()
        ExportRange.ThisYear -> today.year.toString()
        ExportRange.All -> written?.let(::spanLabel) ?: today.toString()
        is ExportRange.Custom -> spanLabel(range.period(today))
        is ExportRange.Single -> range.date.toString()
    }
    val safePrefix = prefix.filterNot { it in FORBIDDEN }.trim().ifEmpty { DEFAULT_PREFIX }
    return "${safePrefix}_$label.$extension"
}

private fun spanLabel(period: ExportPeriod): String =
    if (period.from == period.to) period.from.toString() else "${period.from}_${period.to}"

private fun YearMonth.minusMonth(): YearMonth = firstDay.minus(DatePeriod(months = 1)).yearMonth

private fun YearMonth.iso(): String = "$year-${month.number.toString().padStart(2, '0')}"

private val EARLIEST = LocalDate(1, 1, 1)
private val LATEST = LocalDate(9999, 12, 31)

// 두 플랫폼 파일 이름에 못 쓰는 글자
private const val FORBIDDEN = "/\\:*?\"<>|"
private const val DEFAULT_PREFIX = "diary"
