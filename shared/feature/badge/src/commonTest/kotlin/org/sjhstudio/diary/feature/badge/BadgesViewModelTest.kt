package org.sjhstudio.diary.feature.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeGroup
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.testing.FakeBadgeRepository

class BadgesViewModelTest {
    private val book = BadgeBook(
        Badge.entries.map { BadgeView(BadgeStatus(it, emptyList(), progress = 0, goal = 1), emptyList(), fresh = false) }
    )

    @Test
    fun initial_position_counts_the_heading_and_each_group_header() {
        val groups = book.badges.groupBy { it.badge.group }
        assertEquals(0, badgeGridStart(groups, null))
        val cells = BadgeGroup.entries.flatMap { listOf(null) + groups[it].orEmpty() }
        cells.forEachIndexed { index, view ->
            if (view != null) assertEquals(index + 1, badgeGridStart(groups, view.badge))
        }
    }

    @Test
    fun missing_badge_opens_at_the_top_even_when_its_group_is_present() {
        val target = book.badges.last().badge
        val groups = book.badges.dropLast(1).groupBy { it.badge.group }
        assertEquals(0, badgeGridStart(groups, target))
        assertEquals(0, badgeGridStart(emptyMap(), target))
    }

    /** 한 장면이라도 비면 돌아보기에 들어갈 때 칩이 늦게 나타남 */
    @Test
    fun a_counted_book_is_there_before_the_screen_starts_watching() {
        assertSame(book, BadgesViewModel(FakeBadgeRepository(book)).book.value)
    }
}
