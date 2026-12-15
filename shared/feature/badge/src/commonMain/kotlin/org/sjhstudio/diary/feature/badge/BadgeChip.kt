package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChip
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChipEmoji
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusChipText
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_chip_count
import org.sjhstudio.diary.feature.badge.resources.badges_chip_label
import org.sjhstudio.diary.feature.badge.resources.badges_fresh_badge
import org.sjhstudio.diary.feature.badge.resources.badges_group_count

/** 돌아보기 상단 바 왼쪽 배지 칩(`docs/design.md` 배지 칩). 세기 전에는 비워 둠 */
@Composable
fun BadgeChipRoute(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<BadgesViewModel>()
    val book by viewModel.book.collectAsStateWithLifecycle()
    book?.let { BadgeChip(it, onOpen, modifier) }
}

/** 모은 수. 새 배지가 있으면 점 */
@Composable
internal fun BadgeChip(book: BadgeBook, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val label = stringResource(Res.string.badges_chip_label)
    val count = stringResource(Res.string.badges_chip_count, book.badges.size, book.earnedCount)
    val fresh = if (book.hasFresh) ", ${freshBadgeLabel()}" else ""
    DiaryStatusChip("$label$fresh, $count", onOpen, modifier) {
        DiaryStatusChipEmoji(MEDAL)
        DiaryStatusChipText(stringResource(Res.string.badges_group_count, book.earnedCount, book.badges.size))
        // 점은 글자에 붙지 않게 6 띄움(모음 칸·탭 점과 같은 거리)
        if (book.hasFresh) {
            Box(Modifier.padding(start = DiarySpacing.x0_5).size(DiaryBadgeSize.freshDot).background(colors.accent, DiaryShapes.full))
        }
    }
}

private const val MEDAL = "🏅"

/** 새 배지 점을 화면 읽기가 읽는 말. 탭 점과 칩 점이 같이 씀 */
@Composable
fun freshBadgeLabel(): String = stringResource(Res.string.badges_fresh_badge)
