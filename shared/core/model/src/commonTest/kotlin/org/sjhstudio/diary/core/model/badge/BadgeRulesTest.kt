package org.sjhstudio.diary.core.model.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather

class BadgeRulesTest {
    private val start = LocalDate(2025, 1, 6) // 월요일
    private val today = LocalDate(2026, 12, 13)

    private fun at(day: LocalDate, hour: Int = 20, minute: Int = 30) = day.atTime(LocalTime(hour, minute))

    private fun entry(
        day: LocalDate,
        written: LocalDateTime = at(day),
        weather: Weather? = null,
        place: String? = null,
        photos: Int = 0,
        text: TextCount = TextCount(20, 0, 0, highlighted = false),
        mood: Mood? = null
    ) = BadgeEntry(day, written, mood, weather, place, photoCount = photos, text = text)

    private fun run(from: LocalDate, days: Int) = (0 until days).map { entry(from.plus(DatePeriod(days = it))) }

    private fun status(entries: List<BadgeEntry>, badge: Badge, progress: BadgeProgress = BadgeProgress(), southern: Boolean = false) =
        BadgeRules.evaluate(entries, progress, today, southern).single { it.badge == badge }

    @Test
    fun every_badge_has_one_status() {
        assertEquals(61, Badge.entries.size)
        assertEquals(14, Badge.entries.count { it.hidden })
        assertEquals(Badge.entries.size, BadgeRules.evaluate(emptyList(), BadgeProgress(), today).size)
        assertTrue(BadgeRules.evaluate(emptyList(), BadgeProgress(), today).none { it.earned })
    }

    @Test
    fun streak_tiers_record_the_day_each_was_reached() {
        val s = status(run(start, 30), Badge.DAILY_STREAK)
        assertEquals(listOf(start.plus(DatePeriod(days = 6)), start.plus(DatePeriod(days = 29))), s.achieved)
        assertEquals(100, s.goal)
    }

    @Test
    fun six_days_is_not_a_week_streak() {
        assertFalse(status(run(start, 6), Badge.DAILY_STREAK).earned)
    }

    @Test
    fun entry_count_counts_entries_not_days() {
        val two = (0 until 5).flatMap {
            listOf(
                entry(start.plus(DatePeriod(days = it))),
                entry(start.plus(DatePeriod(days = it)), at(start.plus(DatePeriod(days = it)), 21))
            )
        }
        val s = status(two, Badge.ENTRY_COUNT)
        assertEquals(1, s.achieved.size)
        assertEquals(start.plus(DatePeriod(days = 4)), s.achieved.single())
    }

    @Test
    fun full_week_needs_monday_to_sunday() {
        assertTrue(status(run(start, 7), Badge.FULL_WEEK).earned)
        assertFalse(status(run(start.plus(DatePeriod(days = 1)), 7), Badge.FULL_WEEK).earned)
    }

    @Test
    fun full_month_needs_every_day() {
        val feb = LocalDate(2026, 2, 1)
        assertTrue(status(run(feb, 28), Badge.FULL_MONTH).earned)
        assertFalse(status(run(feb, 27), Badge.FULL_MONTH).earned)
    }

    @Test
    fun new_year_counts_the_save_time_not_the_diary_date() {
        val jan1 = LocalDate(2026, 1, 1)
        assertTrue(status(listOf(entry(jan1)), Badge.NEW_YEAR).earned)
        // 1월 1일 일기를 나중에 씀
        assertFalse(status(listOf(entry(jan1, at(LocalDate(2026, 1, 3)))), Badge.NEW_YEAR).earned)
    }

    @Test
    fun morning_is_before_seven_and_night_is_after_eleven() {
        val mornings = (0 until 5).map { entry(start.plus(DatePeriod(days = it)), at(start.plus(DatePeriod(days = it)), 6, 59)) }
        assertTrue(status(mornings, Badge.MORNING).earned)
        val sevens = (0 until 5).map { entry(start.plus(DatePeriod(days = it)), at(start.plus(DatePeriod(days = it)), 7, 0)) }
        assertFalse(status(sevens, Badge.MORNING).earned)
        val nights = (0 until 5).map { entry(start.plus(DatePeriod(days = it)), at(start.plus(DatePeriod(days = it)), 23, 0)) }
        assertTrue(status(nights, Badge.NIGHT).earned)
    }

    @Test
    fun same_number_uses_twelve_hour_clock() {
        val day = LocalDate(2026, 2, 2)
        assertTrue(status(listOf(entry(day, at(day, 14, 10))), Badge.SAME_NUMBER).earned)
        assertTrue(status(listOf(entry(day, at(day, 2, 59))), Badge.SAME_NUMBER).earned)
        assertFalse(status(listOf(entry(day, at(day, 3, 0))), Badge.SAME_NUMBER).earned)
        val dec = LocalDate(2026, 12, 12)
        assertTrue(status(listOf(entry(dec, at(dec, 0, 5))), Badge.SAME_NUMBER).earned)
    }

    @Test
    fun seasons_flip_in_the_south() {
        val july = (0 until 10).map { entry(LocalDate(2026, 7, 1).plus(DatePeriod(days = it))) }
        assertTrue(status(july, Badge.SUMMER).earned)
        assertTrue(status(july, Badge.WINTER, southern = true).earned)
        assertFalse(status(july, Badge.SUMMER, southern = true).earned)
        assertTrue(status(july, Badge.WINTER, southern = true).flipped)
        assertFalse(status(july, Badge.SUMMER).flipped)
        assertFalse(status(july, Badge.FIRST_ENTRY, southern = true).flipped)
    }

    @Test
    fun weather_all_needs_seven_kinds() {
        val six = Weather.entries.dropLast(1).mapIndexed { i, w -> entry(start.plus(DatePeriod(days = i)), weather = w) }
        assertFalse(status(six, Badge.WEATHER_ALL).earned)
        assertEquals(6, status(six, Badge.WEATHER_ALL).progress)
        val seven = Weather.entries.mapIndexed { i, w -> entry(start.plus(DatePeriod(days = i)), weather = w) }
        assertTrue(status(seven, Badge.WEATHER_ALL).earned)
    }

    @Test
    fun comeback_after_more_than_thirty_days() {
        val gap31 = listOf(entry(start), entry(start.plus(DatePeriod(days = 31))))
        assertTrue(status(gap31, Badge.COMEBACK).earned)
        val gap30 = listOf(entry(start), entry(start.plus(DatePeriod(days = 30))))
        assertFalse(status(gap30, Badge.COMEBACK).earned)
    }

    @Test
    fun best_streak_needs_a_past_best_of_a_week() {
        val first = run(start, 7)
        val second = run(start.plus(DatePeriod(days = 10)), 8)
        val s = status(first + second, Badge.BEST_STREAK)
        assertEquals(listOf(start.plus(DatePeriod(days = 17))), s.achieved)
        assertEquals(listOf(start.plus(DatePeriod(days = 16))), status(first + second, Badge.BEST_AGAIN).achieved)
        assertFalse(status(run(start, 3) + run(start.plus(DatePeriod(days = 5)), 4), Badge.BEST_STREAK).earned)
    }

    /** 끊긴 적이 없으면 넘을 기록이 없어 "7/7"처럼 다 채운 진행이 나오지 않음 */
    @Test
    fun best_streak_shows_no_progress_before_the_first_break() {
        val unbroken = run(today.minus(DatePeriod(days = 29)), 30)
        for (badge in listOf(Badge.BEST_STREAK, Badge.BEST_AGAIN)) {
            val s = status(unbroken, badge)
            assertFalse(s.earned)
            assertEquals(0 to 1, s.progress to s.goal)
        }
        val afterBreak = run(today.minus(DatePeriod(days = 20)), 10) + run(today.minus(DatePeriod(days = 2)), 3)
        val s = status(afterBreak, Badge.BEST_STREAK)
        assertEquals(3 to 11, s.progress to s.goal)
    }

    @Test
    fun years_together_grows_each_year() {
        val s = status(listOf(entry(LocalDate(2024, 12, 13))), Badge.YEARS_TOGETHER)
        assertEquals(listOf(LocalDate(2025, 12, 13), LocalDate(2026, 12, 13)), s.achieved)
    }

    /** 지난 날짜로 적어도 햇수가 늘지 않음 */
    @Test
    fun years_together_counts_from_the_day_first_saved() {
        val backdated = entry(LocalDate(2020, 5, 1), written = at(LocalDate(2025, 12, 1)))
        assertEquals(listOf(LocalDate(2026, 12, 1)), status(listOf(backdated), Badge.YEARS_TOGETHER).achieved)
    }

    @Test
    fun hidden_text_badges_need_more_than_ten() {
        val ten = TextCount(30, emojis = 10, exclamations = 10, highlighted = false)
        val eleven = TextCount(30, emojis = 11, exclamations = 11, highlighted = false)
        assertFalse(status(listOf(entry(start, text = ten)), Badge.EMOJI_RICH).earned)
        assertTrue(status(listOf(entry(start, text = eleven)), Badge.EMOJI_RICH).earned)
        assertTrue(status(listOf(entry(start, text = eleven)), Badge.EXCLAMATIONS).earned)
    }

    @Test
    fun photo_only_needs_no_text() {
        assertTrue(status(listOf(entry(start, photos = 1, text = TextCount.EMPTY)), Badge.PHOTO_ONLY).earned)
        assertFalse(status(listOf(entry(start, photos = 0, text = TextCount.EMPTY)), Badge.PHOTO_ONLY).earned)
    }

    @Test
    fun same_time_three_days_in_a_row() {
        val three = (0 until 3).map { entry(start.plus(DatePeriod(days = it)), at(start.plus(DatePeriod(days = it)), 21, 7)) }
        assertTrue(status(three, Badge.SAME_TIME).earned)
        val shifted = three.dropLast(1) + entry(start.plus(DatePeriod(days = 2)), at(start.plus(DatePeriod(days = 2)), 21, 8))
        assertFalse(status(shifted, Badge.SAME_TIME).earned)
    }

    @Test
    fun after_rain_is_sunny_the_day_after_rain() {
        val pair = listOf(entry(start, weather = Weather.RAIN), entry(start.plus(DatePeriod(days = 1)), weather = Weather.SUNNY))
        assertTrue(status(pair, Badge.AFTER_RAIN).earned)
    }

    /** 앞날로 적은 일기로 받은 날이 미래가 되지 않음 */
    @Test
    fun entries_dated_ahead_wait_for_their_day() {
        val rain = entry(today, weather = Weather.RAIN)
        val sunny = entry(today.plus(DatePeriod(days = 1)), written = at(today), weather = Weather.SUNNY)
        assertFalse(status(listOf(rain, sunny), Badge.AFTER_RAIN).earned)
        val winter = (0 until 10).map { entry(today.plus(DatePeriod(days = it + 1)), written = at(today)) }
        assertFalse(status(winter, Badge.WINTER).earned)
    }

    /** 옛 앱에서 앞날로 적은 일기는 저장한 날도 앞날. 그날이 와야 셈 */
    @Test
    fun entries_written_ahead_wait_for_their_day() {
        val ahead = (1..10).map { entry(today.plus(DatePeriod(days = it))) }
        listOf(Badge.ENTRY_COUNT, Badge.FIRST_ENTRY, Badge.YEARS_TOGETHER).forEach { badge ->
            val s = status(ahead, badge)
            assertFalse(s.earned, badge.id)
            assertEquals(0, s.progress, badge.id)
        }
    }

    @Test
    fun progress_badges_use_today() {
        val s = status(emptyList(), Badge.EDITS, BadgeProgress(editSaves = 10))
        assertEquals(listOf(today), s.achieved)
        assertFalse(status(emptyList(), Badge.EDITS, BadgeProgress(editSaves = 9)).earned)
    }

    @Test
    fun text_count_counts_emoji_clusters_and_highlight() {
        val count = TextCount.of(" 좋아!! 👨‍👩‍👧 😀😀\n", highlighted = true)
        assertEquals(2, count.exclamations)
        assertEquals(3, count.emojis)
        assertTrue(count.highlighted)
    }

    /** 국기는 글자 두 개로 이어지지만 하나로 셈 */
    @Test
    fun text_count_counts_a_flag_once() {
        assertEquals(1, TextCount.of("🇰🇷", highlighted = false).emojis)
        assertEquals(3, TextCount.of("🇰🇷🇯🇵 😀", highlighted = false).emojis)
    }
}
