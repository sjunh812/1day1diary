package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_share

/** 태블릿에서 배지 화면이 화면 끝까지 퍼지지 않음 */
@OptIn(ExperimentalTestApi::class)
class BadgeWideScreenUiTest {
    private val book =
        BadgeBook(
            Badge.entries.map {
                val days = listOf(LocalDate(2026, 12, 19))
                BadgeView(BadgeStatus(it, days, progress = 1, goal = 1), days, fresh = false)
            }
        )

    @Test
    fun the_share_button_keeps_the_reading_width() = runComposeUiTest {
        var share = ""
        wide {
            share = stringResource(Res.string.badge_share)
            BadgeDetailScreen(BadgeDetailState(book, Badge.FIRST_ENTRY, null), {}, {}, {}, {})
        }

        val button = onNode(hasText(share) and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue(button.width <= DiaryWriteSize.bodyMax, "버튼 폭 ${button.width}")
        assertCentered(button)
    }

    @Test
    fun the_grid_stays_in_the_reading_column() = runComposeUiTest {
        val first = Badge.entries.filter { it.group == Badge.entries.first().group }
        var names = emptyList<String>()
        wide {
            names = first.map { badgeName(it) }
            BadgesScreen(book, onBack = {}, onOpen = {})
        }

        val cells = names.map { onNode(hasContentDescription(it, substring = true)).getUnclippedBoundsInRoot() }
        val row = DpRect(cells.minOf { it.left }, cells[0].top, cells.maxOf { it.right }, cells[0].bottom)
        assertTrue(row.width <= DiaryWriteSize.bodyMax, "격자 폭 ${row.width}")
        assertCentered(row)
    }

    private fun ComposeUiTest.wide(content: @Composable () -> Unit) {
        setContent {
            DiaryTheme(darkTheme = false) { Box(Modifier.requiredSize(1280.dp, 900.dp).testTag(SCREEN)) { content() } }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.assertCentered(bounds: DpRect) {
        val screen = onNodeWithTag(SCREEN).getUnclippedBoundsInRoot()
        val offCenter = (bounds.left + bounds.right - screen.left - screen.right) / 2
        assertTrue(abs(offCenter.value) < 1f, "가운데에서 $offCenter 벗어남")
    }

    private companion object {
        const val SCREEN = "screen"
    }
}
