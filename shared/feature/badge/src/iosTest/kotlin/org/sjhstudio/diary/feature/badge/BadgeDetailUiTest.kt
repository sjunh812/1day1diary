package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_flip

@OptIn(ExperimentalTestApi::class)
class BadgeDetailUiTest {
    /** 메달 둘레는 그림 칸의 빈 자리라, 칸을 더 내리면 이름과 값 상자까지 밀려남 */
    @Test
    fun the_medal_starts_right_under_the_top_bar() = runComposeUiTest {
        val days = listOf(LocalDate(2026, 12, 19))
        val book = BadgeBook(Badge.entries.map { BadgeView(BadgeStatus(it, days, progress = 1, goal = 1), days, fresh = false) })
        var flip = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                flip = stringResource(Res.string.badge_flip)
                Box(Modifier.requiredSize(390.dp, 800.dp).testTag("화면")) {
                    BadgeDetailScreen(BadgeDetailState(book, Badge.FIRST_ENTRY, null), {}, {}, {}, {})
                }
            }
        }
        // 메달 그림은 Compose 시계 밖에서 읽음
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(flip)).fetchSemanticsNodes().isNotEmpty() }

        val screen = onNodeWithTag("화면").getUnclippedBoundsInRoot()
        val medal = onNode(hasContentDescription(flip)).getUnclippedBoundsInRoot()
        assertEquals(DiaryBadgeSize.hero, medal.height)
        assertEquals(56.dp, medal.top - screen.top)
    }
}
