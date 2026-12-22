package org.sjhstudio.diary.feature.badge

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.koin.compose.KoinApplication
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinConfiguration
import org.koin.dsl.module
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.ui.badge.badgeName

@OptIn(ExperimentalTestApi::class)
class BadgeGridUiTest {
    @Test
    fun received_badge_at_the_end_is_visible_without_scrolling() = runComposeUiTest {
        val target = Badge.STREAK_SHARED
        val book = BadgeBook(
            Badge.entries.map {
                val days = if (it == target) listOf(LocalDate(2026, 12, 19)) else emptyList()
                BadgeView(BadgeStatus(it, days, progress = days.size, goal = 1), days, fresh = it == target)
            }
        )
        var opened: Badge? = null
        var name = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                name = badgeName(target)
                BadgesScreen(book, onBack = {}, onOpen = { opened = it }, initialBadge = target)
            }
        }
        onNode(hasContentDescription(name, substring = true)).assertIsDisplayed().performClick()
        assertEquals(target, opened)
    }

    /** 모음을 보는 동안 새로 받아도 다시 알리지 않음 */
    @Test
    fun news_is_cleared_when_the_collection_opens_and_while_it_stays_open() = runComposeUiTest {
        val quiet =
            BadgeBook(Badge.entries.map { BadgeView(BadgeStatus(it, emptyList(), progress = 0, goal = 1), emptyList(), fresh = false) })
        val badges = FakeBadgeRepository(quiet.copy(hasNews = true))
        setContent {
            KoinApplication(configuration = koinConfiguration { modules(module { viewModel { BadgesViewModel(badges) } }) }) {
                DiaryTheme(darkTheme = false) { BadgesRoute(onBack = {}, onOpen = {}) }
            }
        }
        waitForIdle()
        assertEquals(1, badges.collectionOpens)
        badges.book.value = quiet
        waitForIdle()
        assertEquals(1, badges.collectionOpens)
        badges.book.value = quiet.copy(hasNews = true)
        waitForIdle()
        assertEquals(2, badges.collectionOpens)
    }
}
