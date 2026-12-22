package org.sjhstudio.diary.feature.badge

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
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
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_count
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_entries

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

    @Test
    fun nearby_badge_opens_from_sheet_at_double_text_size() = runComposeUiTest {
        val target = Badge.PHOTO_ENTRIES
        val book = BadgeBook(listOf(BadgeView(BadgeStatus(target, emptyList(), 9, 10), emptyList(), false)))
        var opened: Badge? = null
        var label = ""
        var remaining = ""
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DiaryTheme(darkTheme = true) {
                    label = pluralStringResource(Res.plurals.badges_nearby_count, 1, 1)
                    remaining = pluralStringResource(Res.plurals.badges_nearby_entries, 1, 1)
                    BadgesScreen(book, onBack = {}, onOpen = { opened = it })
                }
            }
        }
        onNode(hasText(label)).assertIsDisplayed().performClick()
        onNode(
            hasText("9/10") and hasAnyAncestor(hasContentDescription(remaining, substring = true)),
            useUnmergedTree = true
        ).assertIsDisplayed()
        onNode(hasContentDescription(remaining, substring = true)).assertIsDisplayed().performClick()
        assertEquals(target, opened)
        onNode(hasContentDescription(remaining, substring = true)).assertDoesNotExist()
    }

    @Test
    fun card_counts_all_four_and_sheet_opens_the_fourth_badge() = runComposeUiTest {
        val candidates = listOf(Badge.PLACES, Badge.ENTRY_COUNT, Badge.FAVORITES, Badge.PHOTO_ENTRIES)
        val book = BadgeBook(candidates.map { BadgeView(BadgeStatus(it, emptyList(), 9, 10), emptyList(), false) })
        var label = ""
        var name = ""
        var left = ""
        var opened: Badge? = null
        setContent {
            DiaryTheme(darkTheme = false) {
                label = pluralStringResource(Res.plurals.badges_nearby_count, 4, 4)
                name = badgeName(Badge.ENTRY_COUNT)
                left = pluralStringResource(Res.plurals.badges_nearby_entries, 1, 1)
                BadgesScreen(book, onBack = {}, onOpen = { opened = it })
            }
        }
        onNode(hasText(label)).assertIsDisplayed().performClick()
        val fourth = hasContentDescription(name, substring = true) and hasContentDescription(left, substring = true)
        onNode(fourth).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(Badge.ENTRY_COUNT, opened)
    }

    @Test
    fun long_sheet_scrolls_to_the_last_badge() = runComposeUiTest {
        // 실제 후보는 네 종류다. 같은 그림을 반복해 긴 목록의 마지막 줄을 확인한다.
        val views = List(10) { index ->
            val badge = if (index == 9) Badge.PLACES else Badge.PHOTO_ENTRIES
            BadgeView(BadgeStatus(badge, emptyList(), 9, 10), emptyList(), false)
        }
        var opened: Badge? = null
        var name = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                name = badgeName(Badge.PLACES)
                NearbyBadgeSheet(views, onDismiss = {}, onOpen = { opened = it })
            }
        }
        onNode(hasContentDescription(name, substring = true)).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(Badge.PLACES, opened)
    }

    @Test
    fun sheet_left_inset_opens_the_badge() = checkRowInset(left = true)

    @Test
    fun sheet_right_inset_opens_the_badge() = checkRowInset(left = false)

    private fun checkRowInset(left: Boolean) = runComposeUiTest {
        val views = listOf(Badge.PHOTO_ENTRIES, Badge.PLACES).map { badge ->
            BadgeView(BadgeStatus(badge, emptyList(), 9, 10), emptyList(), false)
        }
        var opened: Badge? = null
        var name = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                name = badgeName(Badge.PLACES)
                NearbyBadgeSheet(views, onDismiss = {}, onOpen = { opened = it })
            }
        }
        onNode(hasContentDescription(name, substring = true)).assertIsDisplayed().performTouchInput {
            val inset = 6.dp.toPx()
            click(Offset(if (left) inset else width - inset, center.y))
        }
        assertEquals(Badge.PLACES, opened)
    }
}
