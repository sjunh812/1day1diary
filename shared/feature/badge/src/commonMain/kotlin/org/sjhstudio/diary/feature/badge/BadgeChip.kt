package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChip
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChipText
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.badge.LOCKED_BADGE_ALPHA
import org.sjhstudio.diary.core.ui.badge.LockedBadgeFilter
import org.sjhstudio.diary.core.ui.badge.badgeArtMargin
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_chip_count
import org.sjhstudio.diary.feature.badge.resources.badges_chip_earned
import org.sjhstudio.diary.feature.badge.resources.badges_chip_label
import org.sjhstudio.diary.feature.badge.resources.badges_fresh_badge

/** 돌아보기 상단 바 왼쪽 배지 칩(`docs/design.md` 배지 칩). 세기 전에는 비워 둠 */
@Composable
fun BadgeChipRoute(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<BadgesViewModel>()
    val book by viewModel.book.collectAsStateWithLifecycle()
    book?.let { BadgeChip(it, onOpen, modifier) }
}

/** 가장 최근에 받은 배지 그림과 모은 수. 새 배지가 있으면 점 */
@Composable
internal fun BadgeChip(book: BadgeBook, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.badges_chip_label)
    val count = stringResource(Res.string.badges_chip_count, book.badges.size, book.earnedCount)
    val fresh = if (book.hasFresh) ", ${freshBadgeLabel()}" else ""
    // 하나도 못 받았으면 처음 받을 배지를 흐리게
    val view = book.latest ?: book[Badge.FIRST_ENTRY]
    val number = view.artNumber(rememberToday())
    val artMargin = DiaryBadgeSize.chipArt * badgeArtMargin(view.badge, view.tier, number)
    DiaryStatusChip("$label$fresh, $count", onOpen, modifier, dot = book.hasFresh, artMargin = artMargin) {
        BadgeChipArt(view, number)
        DiaryStatusChipText(stringResource(Res.string.badges_chip_earned, book.earnedCount))
    }
}

/** 그림이 뜨기 전에도 자리를 잡아 칩 폭이 그대로 */
@Composable
private fun BadgeChipArt(view: BadgeView, number: Int) {
    Image(
        rememberBadgePainter(view.badge, view.tier, number = number, size = DiaryBadgeSize.chipArt),
        contentDescription = null,
        modifier = Modifier.size(DiaryBadgeSize.chipArt),
        alpha = if (view.earned) 1f else LOCKED_BADGE_ALPHA,
        colorFilter = if (view.earned) null else LockedBadgeFilter
    )
}

/** 새 배지 점을 화면 읽기가 읽는 말. 탭 점과 칩 점이 같이 씀 */
@Composable
fun freshBadgeLabel(): String = stringResource(Res.string.badges_fresh_badge)
