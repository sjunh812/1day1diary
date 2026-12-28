package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import org.sjhstudio.diary.core.model.Mood

class WidgetDayBuilderTest {
    private suspend fun WidgetDiary.on(date: String, locked: Boolean = false) = WidgetDayBuilder(this, KoreanWords, locked).build(day(date))

    private fun run(from: String, count: Int, mood: Mood? = Mood.GOOD): Array<Pair<String, List<Mood?>>> =
        Array(count) { day(from).plus(DatePeriod(days = it)).toString() to listOf(mood) }

    @Test
    fun before_writing_today_asks_and_marks_only_today_as_waiting() = runTest {
        val shown = diaryOf("2026-12-26" to listOf(Mood.LAUGH)).on("2026-12-28")
        val today = assertIs<WidgetToday.Before>(shown.today)
        assertEquals("12월 28일 월요일", today.date)
        assertEquals("오늘 기분은 어땠나요?", today.question)
        assertEquals(listOf("화", "수", "목", "금", "토", "일", "오늘"), shown.streak.days.map { it.label })
        assertEquals(WidgetCell("토", WidgetCellState.MOOD, Mood.LAUGH), shown.streak.days[4])
        assertEquals(WidgetCellState.EMPTY, shown.streak.days[5].state)
        assertEquals(WidgetCellState.TODAY, shown.streak.days[6].state)
    }

    @Test
    fun after_writing_today_says_the_mood_and_keeps_the_text_out() = runTest {
        val details = mapOf("2026-12-28" to WidgetEntry("비밀 글", "/thumbs/a.jpg"))
        val day = diaryOf("2026-12-28" to listOf(Mood.GOOD), details = details).on("2026-12-28")
        val today = assertIs<WidgetToday.Written>(day.today)
        assertEquals("good", today.title)
        assertEquals("오늘은 good", today.sentence)
        assertEquals(WidgetCell("오늘", WidgetCellState.MOOD, Mood.GOOD), today.days.last())
        val all = SnapshotJson.encodeToString(WidgetDay.serializer(), day)
        assertFalse("비밀" in all || "/thumbs" in all)
    }

    @Test
    fun fingerprint_changes_only_with_what_is_shown() = runTest {
        val waiting = diaryOf("2026-12-27" to listOf(Mood.GOOD))
        val before = waiting.on("2026-12-28").fingerprint()
        assertEquals(before, waiting.on("2026-12-28").fingerprint())
        val written = diaryOf("2026-12-27" to listOf(Mood.GOOD), "2026-12-28" to listOf(Mood.LAUGH)).on("2026-12-28")
        assertNotEquals(before, written.fingerprint())
    }

    @Test
    fun entry_without_mood_only_says_written() = runTest {
        val today = assertIs<WidgetToday.Written>(diaryOf("2026-12-28" to listOf(null)).on("2026-12-28").today)
        assertEquals("오늘 하루를 기록했어요", today.title)
        assertEquals("오늘 하루를 기록했어요", today.sentence)
        assertEquals(WidgetCell("오늘", WidgetCellState.WRITTEN), today.days.last())
    }

    @Test
    fun streak_shows_from_three_days_and_dims_until_today_is_written() = runTest {
        val written = diaryOf(*run("2026-12-24", 5)).on("2026-12-28").streak
        assertEquals("5일째", written.headline)
        assertEquals(true, written.lit)
        assertEquals("연속 기록", written.caption)

        val waiting = diaryOf(*run("2026-12-25", 3)).on("2026-12-28").streak
        assertEquals("3일째", waiting.headline)
        assertEquals(false, waiting.lit)
        assertEquals("오늘 쓰면 4일째", waiting.caption)
    }

    @Test
    fun shorter_or_broken_streak_shows_entries_of_the_month_without_flame() = runTest {
        val short = diaryOf(*run("2026-12-27", 2), "2026-12-01" to listOf(Mood.SAD, Mood.GOOD)).on("2026-12-28").streak
        assertEquals("4편", short.headline)
        assertNull(short.lit)
        assertEquals("이번 달 일기", short.caption)

        val broken = diaryOf(*run("2026-12-10", 9)).on("2026-12-28").streak
        assertEquals("9편", broken.headline)
        assertNull(broken.lit)
    }

    @Test
    fun new_month_without_entries_explains_instead_of_counting_zero() = runTest {
        val shown = diaryOf("2026-12-31" to listOf(Mood.GOOD)).on("2027-01-05")
        assertNull(shown.streak.headline)
        assertEquals("3일 연속으로 쓰면 며칠째인지 보여줘요", shown.streak.caption)
        assertNull(shown.month.count)
        assertEquals("이번 달 첫 일기를 써보세요", shown.month.note)
        assertFalse("0" in shown.streak.speech)
    }

    @Test
    fun streak_goes_on_over_month_end_even_when_the_new_month_is_empty() = runTest {
        val streak = diaryOf(*run("2026-12-28", 4)).on("2027-01-01").streak
        assertEquals("4일째", streak.headline)
        assertEquals("오늘 쓰면 5일째", streak.caption)
    }

    @Test
    fun future_entry_counts_only_when_its_day_comes() = runTest {
        val diary = diaryOf(*run("2026-12-26", 3), "2026-12-29" to listOf(Mood.COOL))
        assertEquals("3일째", diary.on("2026-12-28").streak.headline)
        assertIs<WidgetToday.Before>(diary.on("2026-12-30").today)
        val tomorrow = diary.on("2026-12-29")
        assertEquals("4일째", tomorrow.streak.headline)
        assertEquals(Mood.COOL, assertIs<WidgetToday.Written>(tomorrow.today).mood)
    }

    @Test
    fun month_starts_on_sunday_and_counts_every_entry() = runTest {
        val month =
            diaryOf(
                "2026-11-30" to listOf(Mood.BAD),
                "2026-12-01" to listOf(Mood.GOOD, Mood.SAD),
                "2026-12-02" to listOf(Mood.GOOD),
                "2026-12-03" to listOf(Mood.SAD),
                "2026-12-04" to listOf(null)
            ).on("2026-12-28").month
        assertEquals(listOf("일", "월", "화", "수", "목", "금", "토"), month.weekdays)
        assertEquals(2, month.leading)
        assertEquals(31, month.days.size)
        assertEquals(5, month.weeks)
        assertEquals("5편", month.count)
        // 같은 수면 더 최근에 고른 기분
        assertEquals(WidgetTopMood(Mood.SAD, "sad", "2편"), month.top)
        assertEquals(WidgetCell("4", WidgetCellState.WRITTEN), month.days[3])
        assertEquals(WidgetCellState.TODAY, month.days[27].state)
    }

    @Test
    fun month_that_starts_on_saturday_takes_six_weeks() = runTest {
        val may = diaryOf().on("2027-05-10").month
        assertEquals(6, may.leading)
        assertEquals(6, may.weeks)
        assertEquals(0, diaryOf().on("2026-11-02").month.leading)
        assertEquals(4, diaryOf().on("2026-02-10").month.weeks)
    }

    @Test
    fun memory_is_the_entry_written_a_year_ago_today() = runTest {
        val diary = diaryOf("2025-12-28" to listOf(Mood.CALM), "2026-11-28" to listOf(Mood.GOOD))
        val year = assertIs<WidgetMemory.Entry>(diary.on("2026-12-28").memory)
        assertEquals("1년 전 오늘", year.title)
        assertEquals("2025년 12월 28일", year.date)
        assertEquals("2025-12-28", year.entry)

        // 지난달 같은 날은 "지난 오늘"이 아님
        val none = assertIs<WidgetMemory.None>(diaryOf("2026-11-28" to listOf(Mood.GOOD)).on("2026-12-28").memory)
        assertEquals("12월 28일", none.date)
    }

    @Test
    fun memory_looks_back_until_the_closest_year() = runTest {
        val old = listOf(Mood.CALM)
        suspend fun titleOf(vararg days: String) = assertIs<WidgetMemory.Entry>(
            diaryOf(
                *days.map {
                    it to old
                }.toTypedArray()
            ).on("2026-12-28").memory
        ).let { it.title to it.entry }

        assertEquals("1년 전 오늘" to "2025-12-28", titleOf("2023-12-28", "2025-12-28"))
        // 하루 차이 나는 해는 건너뜀
        assertEquals("3년 전 오늘" to "2023-12-28", titleOf("2019-12-28", "2023-12-28", "2025-12-27"))
        assertEquals("12년 전 오늘" to "2014-12-28", titleOf("2014-12-28"))
        assertIs<WidgetMemory.None>(diaryOf().on("2026-12-28").memory)
        // 앞날짜로 쓴 일기는 지난 오늘이 아님
        assertIs<WidgetMemory.None>(diaryOf("2027-12-28" to old).on("2026-12-28").memory)
    }

    @Test
    fun memory_text_cut_short_says_so() = runTest {
        suspend fun textOf(body: String) = assertIs<WidgetMemory.Entry>(
            diaryOf("2025-12-28" to listOf(Mood.CALM), details = mapOf("2025-12-28" to WidgetEntry(body, null))).on("2026-12-28").memory
        ).text

        assertEquals("첫 줄 둘째 줄", textOf("첫 줄\n\n둘째 줄\n"))
        assertEquals("가".repeat(200), textOf("가".repeat(200)))
        assertEquals("가".repeat(200) + "…", textOf("가".repeat(201)))
        assertNull(textOf(" \n "))
    }

    @Test
    fun leap_day_looks_at_the_last_day_of_february() = runTest {
        val leap = assertIs<WidgetMemory.Entry>(diaryOf("2027-02-28" to listOf(Mood.GOOD)).on("2028-02-29").memory)
        assertEquals("1년 전 오늘", leap.title)

        val four = assertIs<WidgetMemory.Entry>(diaryOf("2024-02-29" to listOf(Mood.GOOD)).on("2028-02-29").memory)
        assertEquals("4년 전 오늘", four.title)
    }

    @Test
    fun locked_widget_never_holds_mood_text_photo_or_entry_id() = runTest {
        val secret = WidgetEntry("비밀", "/thumbs/secret.jpg")
        val diary =
            diaryOf(
                *run("2026-12-24", 5),
                "2025-12-28" to listOf(Mood.SAD),
                details = mapOf("2026-12-28" to secret, "2025-12-28" to secret)
            )
        val shown = diary.on("2026-12-28", locked = true)
        assertEquals("오늘 하루를 기록했어요", assertIs<WidgetToday.Written>(shown.today).title)
        assertEquals(WidgetMemory.Hidden("1년 전 오늘", "일기가 있어요", "1년 전 오늘, 일기가 있어요"), shown.memory)
        assertEquals("5일째", shown.streak.headline)
        assertEquals("5편", shown.month.count)
        val json = SnapshotJson.encodeToString(WidgetDay.serializer(), shown)
        for (word in listOf("비밀", "secret", "21:40", "2025-12-28", "\"mood\"", "good", "sad")) assertFalse(word in json, word)
    }

    @Test
    fun sample_shows_every_widget_filled() = runTest {
        val sample = widgetSample(KoreanWords).chooser
        assertIs<WidgetToday.Before>(sample.today)
        assertEquals("5일째", sample.streak.headline)
        assertEquals(true, sample.streak.lit)
        assertEquals("21편", sample.month.count)
        assertEquals(Mood.GOOD, sample.month.top?.mood)
        assertEquals("처음으로 혼자 등산했다.", assertIs<WidgetMemory.Entry>(sample.memory).text)
    }

    @Test
    fun every_mood_can_be_chosen_once() {
        assertEquals(Mood.entries.toSet(), WIDGET_MOODS.toSet())
        assertEquals(Mood.entries.size, WIDGET_MOODS.size)
    }
}
