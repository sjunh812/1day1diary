package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.resources.Res as DesignRes
import org.sjhstudio.diary.core.designsystem.resources.ds_language
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage

/**
 * 날짜와 시각을 화면 언어의 형식으로 씀(`docs/design.md` 여러 언어)
 * "%1$s월"처럼 문자열로 조립하지 않고 플랫폼의 언어별 형식을 씀
 * 달력은 기기 설정과 상관없이 양력
 */
@Stable
@Suppress("TooManyFunctions") // 날짜 꼴마다 함수 하나
interface DiaryDateFormat {
    /** 11월, November, 11月 */
    fun month(date: LocalDate): String

    /** 2026년 11월, November 2026, 2026年11月 */
    fun yearMonth(date: LocalDate): String

    /** 2026년 11월, Nov 2026, 2026年11月. 버튼 옆 작은 제목에. 낱말이 긴 언어만 줄임 */
    fun yearMonthCompact(date: LocalDate): String

    /** 11월, Nov, 11月 */
    fun monthShort(date: LocalDate): String

    /** 2026년, 2026, 2026年 */
    fun year(date: LocalDate): String

    /** 11월 1일, November 1, 11月1日 */
    fun monthDay(date: LocalDate): String

    /** 11월 1일, Nov 1, 11月1日. 좁은 칸에. 낱말이 긴 언어만 줄임 */
    fun monthDayCompact(date: LocalDate): String

    /** 2026년 11월 1일, November 1, 2026, 2026年11月1日 */
    fun fullDate(date: LocalDate): String

    /** 2026년 11월 1일, Nov 1, 2026, 2026年11月1日. 버튼 옆 제목에. 낱말이 긴 언어만 줄임 */
    fun fullDateCompact(date: LocalDate): String

    /** 2026. 11. 1., 11/1/2026, 2026/11/01. 좁은 칸에 */
    fun numericDate(date: LocalDate): String

    /**
     * 2026년 11월 22일~28일, November 22 – 28, 2026, 2026年11月22日～28日. 겹치는 해·달은 한 번만
     * [withYear]가 거짓이면 11월 22일~28일. 해가 바뀌는 기간은 그래도 양쪽에 연도
     */
    fun dateRange(start: LocalDate, end: LocalDate, withYear: Boolean = true): String

    /** 10월 31일 토요일, Saturday, October 31, 10月31日土曜日 */
    fun dayWithWeekday(date: LocalDate): String

    /** 10월 31일 토요일, Sat, Oct 31, 10月31日土曜日. 좁은 단추에. 낱말이 긴 언어만 줄임 */
    fun dayWithWeekdayCompact(date: LocalDate): String

    /** 일요일, Sunday, 日曜日 */
    fun weekday(date: LocalDate): String

    /** 일, Sun, 日 */
    fun weekdayShort(date: LocalDate): String

    /** 오후 3:05, 3:05 PM, 午後3:05. 기기가 24시간 표기면 15:05 */
    fun time(time: LocalTime): String

    /**
     * 기기가 24시간 표기를 쓰는지
     * 시각 휠이 오전·오후 열을 뺄지 정함
     */
    val is24Hour: Boolean
}

/**
 * 일기 목록의 달 머리글
 * 올해면 달만 적음. 다른 해거나 앞 줄([previous])과 해가 바뀌는 자리면 연도까지 적음
 * 내년 일기 밑에 올해 일기가 이어질 때 어느 해인지 알 수 있음
 */
fun DiaryDateFormat.monthHeader(date: LocalDate, thisYear: Int, previous: LocalDate?): String =
    if (date.year == thisYear && (previous == null || previous.year == date.year)) month(date) else yearMonth(date)

@Composable
fun rememberDiaryDateFormat(): DiaryDateFormat = rememberPlatformDateFormat(diaryLanguage())

@Composable
internal expect fun rememberPlatformDateFormat(language: String): DiaryDateFormat

/** 위젯처럼 화면 밖에서 만드는 글. 날짜만 쓰고 시각은 쓰지 않음 */
suspend fun offScreenDateFormat(): DiaryDateFormat =
    platformDateFormat(getString(DesignRes.string.ds_language), systemLocaleTag(), is24Hour = true)

internal expect fun platformDateFormat(language: String, device: String, is24Hour: Boolean): DiaryDateFormat

/**
 * 플랫폼 형식에 넘기는 틀(Unicode 날짜 틀 기호)
 * 순서와 낱말은 플랫폼이 언어에 맞춰 정함
 */
internal object DateSkeleton {
    const val MONTH = "MMMM"
    const val MONTH_SHORT = "MMM"
    const val YEAR = "y"
    const val MONTH_DAY = "MMMMd"
    private const val MONTH_DAY_SHORT = "MMMd"
    const val YEAR_MONTH = "yMMMM"
    private const val YEAR_MONTH_SHORT = "yMMM"
    const val FULL_DATE = "yMMMMd"
    private const val FULL_DATE_SHORT = "yMMMd"
    const val NUMERIC_DATE = "yMd"
    const val DAY_WITH_WEEKDAY = "MMMMEEEEd"
    private const val DAY_WITH_WEEKDAY_SHORT = "MMMEEEd"
    const val WEEKDAY = "EEEE"
    const val WEEKDAY_SHORT = "EEE"
    const val TIME_12 = "hm"
    const val TIME_24 = "Hm"

    /** 한·중·일은 다 적어도 짧고, 줄이면 요일이 괄호에 들어감 */
    private val shortNames = setOf("ko", "ja", "zh")

    fun compactDay(language: String): String = if (language in shortNames) DAY_WITH_WEEKDAY else DAY_WITH_WEEKDAY_SHORT

    fun compactMonthDay(language: String): String = if (language in shortNames) MONTH_DAY else MONTH_DAY_SHORT

    fun compactFullDate(language: String): String = if (language in shortNames) FULL_DATE else FULL_DATE_SHORT

    fun compactYearMonth(language: String): String = if (language in shortNames) YEAR_MONTH else YEAR_MONTH_SHORT
}

/**
 * 형식에 쓸 언어 태그
 * 기기 언어가 화면 언어와 같으면 기기 지역까지 따르고(영국 영어의 날짜 순서), 다르면 화면 언어만 씀
 * 이탈리아어 기기에서 영어 화면이 보이면 날짜도 영어
 * 문자 체계는 화면 언어를 따르고 지역만 기기에서 가져옴. 번체 화면에 간체 요일(周二)이 섞이지 않게
 */
internal fun formatLocaleTag(language: String, deviceTag: String): String {
    val device = languageTag(deviceTag)
    val deviceParts = device.split('-')
    val screenParts = language.split('-')
    val script = screenParts.getOrNull(1)?.takeIf { it.length == SCRIPT_LENGTH }
    // 확장(-u-ca-chinese) 앞까지에서 지역을 찾음
    val region = deviceParts.drop(1).takeWhile { it.length > 1 }.firstOrNull(::isRegion)
    return when {
        !deviceParts.first().equals(screenParts.first(), ignoreCase = true) -> language
        script == null -> device
        else -> listOfNotNull(screenParts.first(), script, region).joinToString("-")
    }
}

/** 지역 하위 태그: 두 글자(TW)나 세 자리 숫자(419) */
private fun isRegion(part: String): Boolean =
    (part.length == REGION_LETTERS && part.all(Char::isLetter)) || (part.length == REGION_DIGITS && part.all(Char::isDigit))

/** 언어 태그의 문자 체계 길이(Hant, Hans) */
private const val SCRIPT_LENGTH = 4
private const val REGION_LETTERS = 2
private const val REGION_DIGITS = 3

/**
 * 날짜·시각 안에서 줄이 바뀌지 않게 띄어쓰기를 줄바꿈 없는 공백으로 바꿈
 * 문장에 넣으면 "11월 / 12일"처럼 끊겼음
 */
internal fun String.keepTogether(): String = replace(' ', ' ')

/**
 * 요일이 든 날짜는 요일과 날짜 사이에서만 줄을 바꿈
 * 통째로 묶으면 큰 글자의 긴 언어에서 칸을 넘어 "24. Dezemb / er"처럼 낱말 중간에서 끊김
 */
internal fun String.keepDayTogether(weekday: String): String {
    val glued = keepTogether()
    val at = glued.indexOf(weekday)
    if (at < 0) return glued
    val edges = setOf(at - 1, glued.indexOf('\u00a0', at + weekday.length))
    return glued.mapIndexed { index, char -> if (index in edges && char == '\u00a0') ' ' else char }.joinToString("")
}

/**
 * 기간 줄바꿈. 뒤 날짜는 한 덩어리라 이음표 뒤에서 먼저 바꿈
 * 앞 날짜는 성분 사이에서도 바꿀 수 있게 둠. 다 붙이면 큰 글자에서 앞 날짜가 한 줄을 넘어 날짜 한가운데가 끊기고 잘림
 * 숫자와 단위("27일")는 어디서나 붙이고, 이음표는 줄 첫머리에 오지 않게 앞 공백을 붙임
 */
internal fun String.keepRangeTogether(): String {
    val text = replace(NUMBER_THEN_UNIT, "$1\u2060").replace('\u2009', '\u202F')
    val dash = text.indexOfFirst { it in RANGE_DASHES }
    if (dash < 0) return text
    val head = text.substring(0, dash).trimEnd(' ')
    val glue = text.substring(head.length, dash).replace(' ', '\u00a0')
    var after = dash + 1
    while (after < text.length && (text[after] == ' ' || text[after] == '\u202F')) after++
    val gap = text.substring(dash + 1, after).replace(' ', '\u00a0')
    return head + glue + text[dash] + gap + '\u200B' + text.substring(after).keepTogether()
}

/** 숫자 바로 뒤의 글자 단위(년·월·일, 年·月·日) */
private val NUMBER_THEN_UNIT = Regex("(\\d)(?=\\p{L})")

/** 플랫폼 기간 형식이 쓰는 이음표: en dash, 물결표, 전각 물결표, 물결 대시, 하이픈 */
private const val RANGE_DASHES = "\u2013~\uFF5E\u301C-"

/** iOS 로캘 이름(ja_JP@calendar=japanese)을 언어 태그(ja-JP)로 바꿈 */
internal fun languageTag(localeName: String): String = localeName.substringBefore('@').replace('_', '-')

/**
 * 그날 0시(UTC)의 밀리초
 * 형식도 UTC로 읽어서 기기 시간대가 날짜를 바꾸지 않음
 */
internal fun LocalDate.utcMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

internal fun LocalTime.utcMillis(): Long = LocalDate.fromEpochDays(0).atTime(this).toInstant(TimeZone.UTC).toEpochMilliseconds()
