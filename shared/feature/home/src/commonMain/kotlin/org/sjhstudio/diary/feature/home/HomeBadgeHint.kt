package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryIconButton
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.DiaryDismissSlot
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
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

/** 배지 안내 자리. 목록을 읽은 뒤 생기면 자리를 열며 들어오고, 닫으면 흐려진 뒤 접힘 */
@Composable
internal fun HomeBadgeHintSlot(
    view: BadgeView?,
    listRead: Boolean,
    onShow: (BadgeView) -> Unit,
    onOpen: (Badge) -> Unit,
    onDismiss: () -> Unit
) {
    DiaryDismissSlot(HintSlot(view, listRead), key = { it.view?.badge }, known = { it.listRead }) { slot ->
        slot.view?.let { hint ->
            HomeBadgeHint(
                hint,
                onOpen = { onOpen(hint.badge) },
                onDismiss = onDismiss,
                modifier = Modifier.onGloballyPositioned { if (!it.boundsInWindow().isEmpty) onShow(hint) }
            )
        }
    }
}

/** 배지 안내 자리의 상태. 목록을 다 읽었는지까지 알아야 처음 정해지는 안내를 움직이지 않음 */
private data class HintSlot(val view: BadgeView?, val listRead: Boolean)

@Composable
fun HomeBadgeHint(view: BadgeView, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val size = DiaryBadgeSize.nearbyMedal
    val tier = view.badge.tiers.indexOf(view.goal) + 1
    Row(
        modifier
            .padding(top = DiarySpacing.x1, bottom = DiarySpacing.x3)
            .fillMaxWidth()
            .clip(DiaryShapes.r16)
            .background(colors.surfaceCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onOpen)
                .padding(horizontal = DiarySpacing.x2, vertical = DiarySpacing.x4)
                .padding(start = DiarySpacing.x1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
        ) {
            Image(rememberBadgePainter(view.badge, tier, size = size), contentDescription = null, modifier = Modifier.size(size))
            Column(Modifier.weight(1f)) {
                PhraseText(
                    hintTitle(view),
                    style = DiaryTheme.typography.bodyStrong.copy(color = colors.textPrimary),
                    allowBreakBeforeCount = true
                )
                PhraseText(
                    hintBody(view),
                    style = DiaryTheme.typography.caption.copy(color = colors.textSecondary),
                    allowBreakBeforeCount = true
                )
            }
        }
        DiaryIconButton(
            DiaryIcons.Close,
            stringResource(Res.string.feedback_card_close),
            onDismiss,
            tint = colors.textSecondary,
            iconSize = DiaryIconSize.i16
        )
    }
}

@Composable
private fun hintTitle(view: BadgeView): String {
    val title = when (view.badge) {
        Badge.PHOTO_ENTRIES -> Res.string.home_badge_photos
        Badge.FAVORITES -> Res.string.home_badge_favorites
        Badge.PLACES -> Res.string.home_badge_places
        else -> Res.string.home_badge_entries
    }
    return stringResource(title, view.status.progress.grouped())
}

@Composable
private fun hintBody(view: BadgeView): String {
    val one = view.remaining == 1
    return when (view.badge) {
        Badge.PHOTO_ENTRIES -> stringResource(if (one) Res.string.home_badge_photos_one else Res.string.home_badge_photos_two)
        Badge.FAVORITES -> stringResource(if (one) Res.string.home_badge_favorites_one else Res.string.home_badge_favorites_two)
        Badge.PLACES -> stringResource(if (one) Res.string.home_badge_places_one else Res.string.home_badge_places_two)
        else -> stringResource(if (one) Res.string.home_badge_entries_one else Res.string.home_badge_entries_two, view.goal.grouped())
    }
}
