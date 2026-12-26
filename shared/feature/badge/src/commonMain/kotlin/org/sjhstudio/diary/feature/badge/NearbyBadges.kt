package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressSize
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.diarySheetRowAction
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.rememberDiaryCountFormat
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_count
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_entries
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_places
import org.sjhstudio.diary.feature.badge.resources.badges_nearby_title
import org.sjhstudio.diary.feature.badge.resources.badges_progress

@Composable
internal fun NearbyBadgeCard(views: List<BadgeView>, onClick: () -> Unit) {
    val artwork = remember(views) { views.take(MAX_MEDALS) }
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = DiarySpacing.x6)
            .background(colors.sunken, DiaryShapes.r16)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(start = DiarySpacing.x3, end = DiarySpacing.x4, top = DiarySpacing.x3_5, bottom = DiarySpacing.x3_5),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoxWithConstraints(Modifier.weight(1f).padding(end = DiarySpacing.x2)) {
            val medals = DiaryBadgeSize.nearbyMedal + DiaryBadgeSize.nearbyStep * artwork.lastIndex
            val label = pluralStringResource(Res.plurals.badges_nearby_count, views.size, views.size)
            val style = DiaryTheme.typography.label.copy(color = colors.textPrimary)
            val remaining = maxWidth - medals - DiarySpacing.x2
            if (remaining < DiaryBadgeSize.nearbyTextMin || LocalDensity.current.fontScale >= STACK_SCALE) {
                Column(Modifier.fillMaxWidth()) {
                    NearbyMedals(artwork)
                    PhraseText(label, style, Modifier.padding(start = DiarySpacing.x2, top = DiarySpacing.x1))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NearbyMedals(artwork)
                    Spacer(Modifier.width(DiarySpacing.x2))
                    PhraseText(label, style)
                }
            }
        }
        DiaryIcon(DiaryIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, size = DiaryIconSize.i20)
    }
}

private const val MAX_MEDALS = 3
private const val STACK_SCALE = 1.3f

@Composable
private fun NearbyMedals(views: List<BadgeView>) {
    Box {
        // 쌓인 일기의 다음 단계 숫자가 옆 메달에 가리지 않게
        for (index in views.indices.reversed()) {
            val front = views[index].badge == Badge.ENTRY_COUNT
            Box(Modifier.zIndex(if (front) 1f else 0f).padding(start = DiaryBadgeSize.nearbyStep * index)) {
                NearbyArt(views[index], DiaryBadgeSize.nearbyMedal)
            }
        }
    }
}

@Composable
internal fun NearbyBadgeSheet(views: List<BadgeView>, onDismiss: () -> Unit, onOpen: (Badge) -> Unit) {
    if (views.isEmpty()) {
        LaunchedEffect(onDismiss) { onDismiss() }
        return
    }
    DiaryBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.badges_nearby_title)) {
        Column {
            views.forEach { view ->
                NearbyRow(view) {
                    onDismiss()
                    onOpen(view.badge)
                }
            }
        }
    }
}

@Composable
private fun NearbyRow(view: BadgeView, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val name = badgeName(view.badge)
    val unit = if (view.badge == Badge.PLACES) Res.plurals.badges_nearby_places else Res.plurals.badges_nearby_entries
    val left = pluralStringResource(unit, view.remaining, view.remaining)
    val counts = rememberDiaryCountFormat()
    val progress = stringResource(Res.string.badges_progress, counts.format(view.status.progress), counts.format(view.goal))
    Row(
        Modifier
            .diarySheetRowAction(onClick)
            .clearAndSetSemantics { contentDescription = listOf(name, progress, left).joinToString(", ") }
            .padding(vertical = DiarySpacing.x1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 메달의 투명 여백을 빼고 시트 제목 시작선에 맞춤
        NearbyArt(view, DiaryBadgeSize.nearbyArt, Modifier.offset(x = -DiarySpacing.x2))
        Column(Modifier.weight(1f).padding(vertical = DiarySpacing.x2)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.padding(end = DiarySpacing.x2),
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    PhraseText(name, style = typography.bodyStrong.copy(color = colors.textPrimary))
                    PhraseText(progress, style = typography.caption.copy(color = colors.textSecondary))
                }
                PhraseText(left, style = typography.caption.copy(color = colors.textSecondary))
            }
            Spacer(Modifier.height(DiarySpacing.x2))
            DiaryProgressBar(view.status.progress.toFloat() / view.goal, onSunken = true, size = DiaryProgressSize.Compact)
        }
    }
}

@Composable
private fun NearbyArt(view: BadgeView, size: Dp, modifier: Modifier = Modifier) {
    // 모음 격자의 현재 단계와 달리 다음 단계 숫자가 새겨진 그림
    val tier = view.badge.tiers.indexOf(view.goal) + 1
    Image(rememberBadgePainter(view.badge, tier, size = size), contentDescription = null, modifier = modifier.size(size))
}
