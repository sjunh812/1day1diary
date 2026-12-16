package org.sjhstudio.diary.feature.badge

import kotlin.test.Test
import kotlin.test.assertSame
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.testing.FakeBadgeRepository

class BadgesViewModelTest {
    private val book = BadgeBook(
        Badge.entries.map { BadgeView(BadgeStatus(it, emptyList(), progress = 0, goal = 1), emptyList(), fresh = false) }
    )

    /** 한 장면이라도 비면 돌아보기에 들어갈 때 칩이 늦게 나타남 */
    @Test
    fun a_counted_book_is_there_before_the_screen_starts_watching() {
        assertSame(book, BadgesViewModel(FakeBadgeRepository(book)).book.value)
    }
}
