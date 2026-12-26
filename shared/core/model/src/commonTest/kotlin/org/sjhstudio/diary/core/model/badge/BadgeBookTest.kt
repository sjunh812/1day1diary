package org.sjhstudio.diary.core.model.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

// 돌아보기 칩에 그릴 배지 고르기
class BadgeBookTest {
    private val early = LocalDate(2026, 12, 1)
    private val late = LocalDate(2026, 12, 13)

    private fun view(badge: Badge, vararg days: LocalDate, fresh: Boolean = false) =
        BadgeView(BadgeStatus(badge, days.toList(), progress = days.size, goal = 1), days.toList(), fresh)

    private fun progress(badge: Badge, count: Int, earned: Int = 0): BadgeView {
        val days = List(earned) { early }
        return BadgeView(BadgeStatus(badge, emptyList(), count, 10), days, fresh = false)
    }

    @Test
    fun nearby_orders_four_candidates_by_remaining_then_priority() {
        val entry = progress(Badge.ENTRY_COUNT, 49, 1)
        val places = progress(Badge.PLACES, 8)
        val photos = progress(Badge.PHOTO_ENTRIES, 9)
        val favorites = progress(Badge.FAVORITES, 8)
        val book = BadgeBook(listOf(entry, places, favorites, photos, progress(Badge.RAINY, 9)))
        assertEquals(1, entry.remaining)
        assertEquals(listOf(photos, entry, favorites, places), book.nearby)
    }

    @Test
    fun nearby_excludes_completed_distant_and_already_earned_goals_after_deletion() {
        val entries = listOf(
            progress(Badge.ENTRY_COUNT, 9, 1),
            progress(Badge.ENTRY_COUNT, 999, 5),
            progress(Badge.PHOTO_ENTRIES, 9, 1),
            progress(Badge.FAVORITES, 10),
            progress(Badge.PLACES, 7)
        )
        assertEquals(emptyList(), BadgeBook(entries).nearby)
    }

    private fun latest(vararg views: BadgeView) = BadgeBook(views.toList()).latest?.badge

    @Test
    fun nothing_earned_has_no_latest() = assertNull(latest(view(Badge.FIRST_ENTRY), view(Badge.SAME_NUMBER)))

    @Test
    fun the_most_recent_day_wins_over_fresh() = assertEquals(
        Badge.SAME_NUMBER,
        latest(view(Badge.FIRST_ENTRY, early, fresh = true), view(Badge.SAME_NUMBER, late))
    )

    @Test
    fun a_new_tier_counts_as_the_latest_day() = assertEquals(
        Badge.YEARS_TOGETHER,
        latest(view(Badge.YEARS_TOGETHER, early, late), view(Badge.FIRST_ENTRY, early))
    )

    @Test
    fun the_same_day_prefers_an_unseen_badge() = assertEquals(
        Badge.SAME_NUMBER,
        latest(view(Badge.FIRST_ENTRY, late), view(Badge.SAME_NUMBER, late, fresh = true))
    )
}
