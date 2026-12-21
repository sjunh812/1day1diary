package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChip
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChipText
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.badge.LOCKED_BADGE_ALPHA
import org.sjhstudio.diary.core.ui.badge.LockedBadgeFilter
import org.sjhstudio.diary.core.ui.badge.badgeArtMargin
import org.sjhstudio.diary.core.ui.badge.badgeArtReach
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

/** 칩 그림을 미리 풀어 들고 있음. 앱 틀에 두어 돌아보기에 들어가면 그림까지 첫 장면에 그림 */
@Composable
fun BadgeChipArtWarmup() {
    val book by koinViewModel<BadgesViewModel>().book.collectAsStateWithLifecycle()
    book?.let { rememberBadgeChipPainter(it.chipView) }
}

/** 하나도 못 받았으면 처음 받을 배지 */
private val BadgeBook.chipView: BadgeView get() = latest ?: this[Badge.FIRST_ENTRY]

@Composable
private fun rememberBadgeChipPainter(view: BadgeView): Painter =
    rememberBadgePainter(view.badge, view.tier, number = view.artNumber(rememberToday()), size = DiaryBadgeSize.chipArt)

/** 가장 최근에 받은 배지 그림과 모은 수. 새 배지가 있으면 그림 오른쪽 위에 점 */
@Composable
internal fun BadgeChip(book: BadgeBook, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.badges_chip_label)
    val count = stringResource(Res.string.badges_chip_count, book.badges.size, book.earnedCount)
    val fresh = if (book.hasFresh) ", ${freshBadgeLabel()}" else ""
    val view = book.chipView
    val number = view.artNumber(rememberToday())
    val artMargin = DiaryBadgeSize.chipArt * badgeArtMargin(view.badge, view.tier, number)
    val art = Modifier.size(DiaryBadgeSize.chipArt)
    DiaryStatusChip("$label$fresh, $count", onOpen, modifier, artMargin = artMargin) {
        BadgeChipArt(
            view,
            if (book.hasFresh) {
                art.freshBadgeDot(
                    badgeArtReach(view.badge, view.tier, number),
                    DiaryBadgeSize.chipDotGap,
                    DiaryTheme.colors.accentOnGlass
                )
            } else {
                art
            }
        )
        DiaryStatusChipText(stringResource(Res.string.badges_chip_earned, book.earnedCount))
    }
}

/** 못 받은 배지는 흐리게. 그림이 뜨기 전에도 자리를 잡아 칩 폭이 그대로 */
@Composable
private fun BadgeChipArt(view: BadgeView, modifier: Modifier = Modifier) {
    Image(
        rememberBadgeChipPainter(view),
        contentDescription = null,
        modifier = modifier,
        alpha = if (view.earned) 1f else LOCKED_BADGE_ALPHA,
        colorFilter = if (view.earned) null else LockedBadgeFilter
    )
}

/** 새 배지 점을 화면 읽기가 읽는 말. 탭 점과 칩 점이 같이 씀 */
@Composable
fun freshBadgeLabel(): String = stringResource(Res.string.badges_fresh_badge)
