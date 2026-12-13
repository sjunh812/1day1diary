package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.ui.badge.LOCKED_BADGE_ALPHA
import org.sjhstudio.diary.core.ui.badge.LockedBadgeFilter
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_card_count
import org.sjhstudio.diary.feature.badge.resources.badges_card_empty
import org.sjhstudio.diary.feature.badge.resources.badges_card_label
import org.sjhstudio.diary.feature.badge.resources.badges_fresh_badge

/**
 * 돌아보기 제목 아래 배지 카드(`docs/design.md` 배지 카드)
 * 모은 수와 최근 받은 배지 셋, 새 배지가 있으면 점
 */
@Composable
fun BadgeSummaryRoute(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<BadgesViewModel>()
    val book by viewModel.book.collectAsStateWithLifecycle()
    // 세기 전에도 카드 자리를 잡아 다 센 뒤 아래 내용이 밀리지 않게 함
    book?.let { BadgeSummaryCard(it, onOpen, modifier) } ?: Spacer(modifier.fillMaxWidth().height(DiaryBadgeSize.cardHeight))
}

@Composable
internal fun BadgeSummaryCard(book: BadgeBook, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val empty = book.earnedCount == 0
    val count = stringResource(Res.string.badges_card_count, book.badges.size, book.earnedCount)
    val label = stringResource(Res.string.badges_card_label)
    val line = if (empty) stringResource(Res.string.badges_card_empty) else count
    val fresh = if (book.hasFresh) ", ${freshBadgeLabel()}" else ""
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DiaryBadgeSize.cardHeight)
            .background(colors.surfaceCard, DiaryShapes.r16)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = "$label$fresh, $line"
                role = Role.Button
            }.padding(horizontal = DiarySpacing.x5, vertical = DiarySpacing.x2),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x0_5)) {
            // 점은 글자에 붙지 않게 6 띄움(모음 칸·탭 점과 같은 거리)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5)) {
                BasicText(label, style = typography.captionStrong.copy(color = colors.textSecondary))
                if (book.hasFresh) Box(Modifier.size(DiaryBadgeSize.freshDot).background(colors.accent, DiaryShapes.full))
            }
            BasicText(line, style = typography.headline.copy(color = colors.textPrimary))
        }
        Spacer(Modifier.width(DiarySpacing.x2))
        RecentBadges(book, empty)
        Spacer(Modifier.width(DiarySpacing.x2))
        DiaryIcon(DiaryIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, size = DiaryIconSize.i20)
    }
}

/** 최근 받은 셋을 겹쳐 둠. 앞(가장 최근)이 위 */
@Composable
private fun RecentBadges(book: BadgeBook, empty: Boolean) {
    val today = rememberToday()
    if (empty) {
        Image(
            rememberBadgePainter(Badge.FIRST_ENTRY, 0, size = DiaryBadgeSize.cardRecent),
            contentDescription = null,
            modifier = Modifier.size(DiaryBadgeSize.cardRecent),
            alpha = LOCKED_BADGE_ALPHA,
            colorFilter = LockedBadgeFilter
        )
        return
    }
    val recent = book.recent.take(RECENT)
    Box {
        recent.forEachIndexed { index, view ->
            Image(
                rememberBadgePainter(view.badge, view.tier, number = view.artNumber(today), size = DiaryBadgeSize.cardRecent),
                contentDescription = null,
                modifier =
                    Modifier
                        .padding(start = DiaryBadgeSize.cardRecentStep * index)
                        .size(DiaryBadgeSize.cardRecent)
                        .zIndex((recent.size - index).toFloat())
            )
        }
    }
}

private const val RECENT = 3

/** 새 배지 점을 화면 읽기가 읽는 말. 탭 점과 카드 점이 같이 씀 */
@Composable
fun freshBadgeLabel(): String = stringResource(Res.string.badges_fresh_badge)
