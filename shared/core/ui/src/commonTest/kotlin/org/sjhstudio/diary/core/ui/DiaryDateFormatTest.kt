package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number

class DiaryDateFormatTest {
    @Test
    fun deviceRegionIsKeptWhenLanguageMatches() {
        assertEquals("en-GB", formatLocaleTag("en", "en-GB"))
        assertEquals("ko-KR", formatLocaleTag("ko", "ko_KR"))
        assertEquals("ja-JP", formatLocaleTag("ja", "ja_JP@calendar=japanese"))
        assertEquals("es-MX", formatLocaleTag("es", "es_MX"))
        // 화면 언어 태그에 문자 체계가 붙어도 홍콩 지역을 따름
        assertEquals("zh-Hant-HK", formatLocaleTag("zh-Hant", "zh-Hant-HK"))
        assertEquals("zh-Hans-CN", formatLocaleTag("zh-Hans", "zh-Hans-CN"))
        assertEquals("zh-Hant-TW", formatLocaleTag("zh-Hant", "zh-Hant_TW"))
    }

    // 문자 체계는 화면을 따름. 기기 태그에 문자 체계가 없거나 달라도 지역만 가져옴
    @Test
    fun scriptFollowsTheScreenLanguage() {
        assertEquals("zh-Hant-CN", formatLocaleTag("zh-Hant", "zh-CN"))
        assertEquals("zh-Hant-HK", formatLocaleTag("zh-Hant", "zh-HK"))
        assertEquals("zh-Hans-SG", formatLocaleTag("zh-Hans", "zh-SG"))
        assertEquals("zh-Hant-TW", formatLocaleTag("zh-Hant", "zh-Hans-TW-u-ca-chinese"))
        assertEquals("zh-Hant", formatLocaleTag("zh-Hant", "zh"))
        assertEquals("zh-Hant", formatLocaleTag("zh-Hant", "zh-u-ca-chinese"))
    }

    @Test
    fun screenLanguageWinsWhenDeviceLanguageIsNotSupported() {
        // 이탈리아어 기기는 영어 화면이 보이고 날짜도 영어
        assertEquals("en", formatLocaleTag("en", "it-IT"))
        assertEquals("en", formatLocaleTag("en", "ru-RU"))
    }

    // 문장 안에서 "11월 / 12일"처럼 끊기지 않게 함
    @Test
    fun dateKeepsItsPartsOnOneLine() {
        assertEquals("11월 12일 오후 7:48", "11월 12일 오후 7:48".keepTogether())
    }

    // 큰 글자에서 "24. Dezemb / er"처럼 낱말 중간에서 끊기지 않게 함
    @Test
    fun longDayBreaksOnlyBesideTheWeekday() {
        listOf(
            Triple("12월 24일 목요일", "목요일", "12월\u00a024일 목요일"),
            Triple("Donnerstag, 24. Dezember", "Donnerstag", "Donnerstag, 24.\u00a0Dezember"),
            Triple("jeudi 24 décembre", "jeudi", "jeudi 24\u00a0décembre"),
            Triple("quinta-feira, 24 de dezembro", "quinta-feira", "quinta-feira, 24\u00a0de\u00a0dezembro"),
            Triple("12月24日木曜日", "木曜日", "12月24日木曜日")
        ).forEach { (day, weekday, expected) -> assertEquals(expected, day.keepDayTogether(weekday)) }
    }

    /**
     * 뒤 날짜는 한 덩어리라 이음표 뒤에서 먼저 줄을 바꿈
     * 앞 날짜는 성분 사이에서도 바꿀 수 있어 큰 글자에서 셋째 줄로 밀려 잘리지 않음. 숫자와 단위("27일")는 붙임
     */
    @Test
    fun rangeBreaksAfterTheDashAndKeepsNumbersWithUnits() {
        assertEquals("2026\u2060년 9\u2060월 27\u2060일~\u200B10\u2060월\u00a03\u2060일", "2026년 9월 27일~10월 3일".keepRangeTogether())
        assertEquals(
            "2026\u2060년 11\u2060월 29\u2060일\u00a0~\u00a0\u200B12\u2060월\u00a05\u2060일",
            "2026년 11월 29일 ~ 12월 5일".keepRangeTogether()
        )
        assertEquals(
            "December 28, 2025\u202F\u2013\u202F\u200BJanuary\u00a03,\u00a02026",
            "December 28, 2025\u2009\u2013\u2009January 3, 2026".keepRangeTogether()
        )
        assertEquals("2026\u2060年9\u2060月27\u2060日\uFF5E\u200B10\u2060月3\u2060日", "2026年9月27日\uFF5E10月3日".keepRangeTogether())
        assertEquals("2026\u2060년 11\u2060월 1\u2060일", "2026년 11월 1일".keepRangeTogether())
    }

    private object Labels : DiaryDateFormat {
        override fun month(date: LocalDate) = "${date.month.number}월"

        override fun yearMonth(date: LocalDate) = "${date.year}년 ${date.month.number}월"

        override fun yearMonthCompact(date: LocalDate) = yearMonth(date)

        override fun monthShort(date: LocalDate) = month(date)

        override fun year(date: LocalDate) = "${date.year}년"

        override fun monthDay(date: LocalDate) = month(date)
        override fun monthDayCompact(date: LocalDate) = month(date)

        override fun fullDate(date: LocalDate) = yearMonth(date)
        override fun fullDateCompact(date: LocalDate) = yearMonth(date)

        override fun numericDate(date: LocalDate) = yearMonth(date)

        override fun dateRange(start: LocalDate, end: LocalDate, withYear: Boolean) = ""

        override fun dayWithWeekday(date: LocalDate) = month(date)

        override fun dayWithWeekdayCompact(date: LocalDate) = month(date)

        override fun weekday(date: LocalDate) = ""

        override fun weekdayShort(date: LocalDate) = ""

        override fun time(time: LocalTime) = ""

        override val is24Hour = false
    }

    @Test
    fun aMonthOfThisYearShowsOnlyTheMonth() {
        assertEquals("10월", Labels.monthHeader(LocalDate(2026, 10, 3), 2026, LocalDate(2026, 11, 1)))
        assertEquals("10월", Labels.monthHeader(LocalDate(2026, 10, 3), 2026, previous = null))
    }

    @Test
    fun anotherYearShowsTheYear() {
        assertEquals("2025년 12월", Labels.monthHeader(LocalDate(2025, 12, 30), 2026, LocalDate(2026, 1, 2)))
    }

    // 내년 날짜로 쓴 일기 밑에 올해 일기가 이어지면 어느 해인지 적음
    @Test
    fun thisYearAfterNextYearShowsTheYear() {
        assertEquals("2026년 12월", Labels.monthHeader(LocalDate(2026, 12, 31), 2026, LocalDate(2027, 1, 1)))
    }
}
