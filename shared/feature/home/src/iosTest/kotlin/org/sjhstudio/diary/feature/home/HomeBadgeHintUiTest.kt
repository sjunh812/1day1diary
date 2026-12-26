package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.feedback_card_close
import org.sjhstudio.diary.feature.home.resources.home_badge_entries
import org.sjhstudio.diary.feature.home.resources.home_badge_entries_one
import org.sjhstudio.diary.feature.home.resources.home_badge_entries_two
import org.sjhstudio.diary.feature.home.resources.home_badge_favorites
import org.sjhstudio.diary.feature.home.resources.home_badge_favorites_one
import org.sjhstudio.diary.feature.home.resources.home_badge_favorites_two
import org.sjhstudio.diary.feature.home.resources.home_badge_photos
import org.sjhstudio.diary.feature.home.resources.home_badge_photos_one
import org.sjhstudio.diary.feature.home.resources.home_badge_photos_two
import org.sjhstudio.diary.feature.home.resources.home_badge_places
import org.sjhstudio.diary.feature.home.resources.home_badge_places_one
import org.sjhstudio.diary.feature.home.resources.home_badge_places_two

@OptIn(ExperimentalTestApi::class)
class HomeBadgeHintUiTest {
    private data class Copy(val badge: Badge, val title: StringResource, val one: StringResource, val two: StringResource)

    @Test
    fun every_goal_and_remaining_count_has_the_right_copy_and_separate_actions() = runComposeUiTest {
        val cases = with(Res.string) {
            listOf(
                Copy(Badge.PHOTO_ENTRIES, home_badge_photos, home_badge_photos_one, home_badge_photos_two),
                Copy(Badge.FAVORITES, home_badge_favorites, home_badge_favorites_one, home_badge_favorites_two),
                Copy(Badge.PLACES, home_badge_places, home_badge_places_one, home_badge_places_two),
                Copy(Badge.ENTRY_COUNT, home_badge_entries, home_badge_entries_one, home_badge_entries_two)
            )
        }.flatMap { copy ->
            copy.badge.tiers.flatMapIndexed { tier, goal ->
                val days = List(tier) { LocalDate(2026, 1, it + 1) }
                listOf(1, 2).map { left ->
                    val status = BadgeStatus(copy.badge, days, goal - left, goal)
                    copy to BadgeView(status, days, false)
                }
            }
        }
        val index = mutableIntStateOf(0)
        var title = ""
        var body = ""
        var close = ""
        var opens = 0
        var closes = 0
        setContent {
            val (copy, view) = cases[index.intValue]
            val status = view.status
            val sentence = if (status.goal - status.progress == 1) copy.one else copy.two
            title = stringResource(copy.title, status.progress.grouped())
            body = if (copy.badge == Badge.ENTRY_COUNT) stringResource(sentence, status.goal.grouped()) else stringResource(sentence)
            close = stringResource(Res.string.feedback_card_close)
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DiaryTheme(darkTheme = true) {
                    Box(Modifier.width(280.dp)) {
                        HomeBadgeHint(view, onOpen = { opens++ }, onDismiss = { closes++ })
                    }
                }
            }
        }
        assertEquals(16, cases.size)
        for (i in cases.indices) {
            index.intValue = i
            waitForIdle()
            onNode(hasText(title) and hasText(body)).assertIsDisplayed().performClick()
            assertEquals(i + 1, opens)
            assertEquals(i, closes)
            onNode(hasContentDescription(close)).assertIsDisplayed().performClick()
            assertEquals(i + 1, closes)
            assertEquals(i + 1, opens)
        }
    }

    /** 목록을 읽은 뒤 생긴 안내는 목록을 한 번에 밀지 않고 자리를 열며 들어오고, 닫으면 접힘 */
    @Test
    fun a_late_hint_opens_its_place_and_folds_when_closed() = runComposeUiTest {
        val days = emptyList<LocalDate>()
        val hint = BadgeView(BadgeStatus(Badge.FAVORITES, days, 9, 10), days, false)
        var view by mutableStateOf<BadgeView?>(null)
        var shows = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(360.dp)) {
                    HomeBadgeHintSlot(view, listRead = true, onShow = { shows++ }, onOpen = {}, onDismiss = { view = null })
                    Box(Modifier.size(10.dp).testTag(BELOW))
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        fun top() = onNodeWithTag(BELOW).getBoundsInRoot().top

        view = hint
        mainClock.advanceTimeBy(50)
        assertEquals(0.dp, top(), "자리가 열리기 전")
        mainClock.advanceTimeBy(1_000)
        val opened = top()
        assertTrue(opened > 0.dp && shows > 0, "열린 뒤 $opened, $shows")

        view = null
        mainClock.advanceTimeBy(100)
        assertEquals(opened, top(), "흐려지는 중")
        mainClock.advanceTimeBy(1_000)
        assertEquals(0.dp, top(), "접힌 뒤")
    }

    /** 목록과 함께 처음 정해진 안내는 움직이지 않음 */
    @Test
    fun a_hint_read_with_the_list_shows_at_once() = runComposeUiTest {
        val days = emptyList<LocalDate>()
        val hint = BadgeView(BadgeStatus(Badge.FAVORITES, days, 9, 10), days, false)
        var read by mutableStateOf(false)
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(360.dp)) {
                    HomeBadgeHintSlot(hint.takeIf { read }, listRead = read, onShow = {}, onOpen = {}, onDismiss = {})
                    Box(Modifier.size(10.dp).testTag(BELOW))
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false

        read = true
        mainClock.advanceTimeBy(50)
        val first = onNodeWithTag(BELOW).getBoundsInRoot().top
        mainClock.advanceTimeBy(1_000)

        assertTrue(first > 0.dp)
        assertEquals(first, onNodeWithTag(BELOW).getBoundsInRoot().top)
    }

    private companion object {
        const val BELOW = "below"
    }
}
