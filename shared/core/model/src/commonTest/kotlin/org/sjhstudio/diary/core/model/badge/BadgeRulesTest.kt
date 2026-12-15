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

    @Test
    fun years_together_grows_each_year() {
        val s = status(listOf(entry(LocalDate(2024, 12, 13))), Badge.YEARS_TOGETHER)
        assertEquals(listOf(LocalDate(2025, 12, 13), LocalDate(2026, 12, 13)), s.achieved)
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
}
