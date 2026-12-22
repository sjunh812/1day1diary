package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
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
    private data class Copy(
        val badge: Badge,
        val title: StringResource,
        val one: StringResource,
        val two: StringResource
    )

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
        val index = mutableStateOf(0)
        var title = ""
        var body = ""
        var close = ""
        var opens = 0
        var closes = 0
        setContent {
            val (copy, view) = cases[index.value]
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
            index.value = i
            waitForIdle()
            onNode(hasText(title) and hasText(body)).assertIsDisplayed().performClick()
            assertEquals(i + 1, opens)
            assertEquals(i, closes)
            onNode(hasContentDescription(close)).assertIsDisplayed().performClick()
            assertEquals(i + 1, closes)
            assertEquals(i + 1, opens)
        }
    }
}
