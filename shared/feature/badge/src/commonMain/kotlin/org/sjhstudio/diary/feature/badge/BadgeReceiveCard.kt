package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.zIndex
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryDialogFrame
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.ui.badge.BadgeFace
import org.sjhstudio.diary.core.ui.badge.badgeCondition
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_receive_confirm
import org.sjhstudio.diary.feature.badge.resources.badge_receive_go
import org.sjhstudio.diary.feature.badge.resources.badge_receive_many
import org.sjhstudio.diary.feature.badge.resources.badge_receive_more
import org.sjhstudio.diary.feature.badge.resources.badge_receive_names_more
import org.sjhstudio.diary.feature.badge.resources.badge_receive_one
import org.sjhstudio.diary.feature.badge.resources.badge_share

/**
 * 저장 뒤 배지 받는 카드(`docs/design.md` 배지 받는 카드)
 * 기념일 카드와 같은 대화상자. 하나면 [공유하기][확인], 여럿이면 [확인]만
 */
@Composable
fun BadgeReceiveCard(
    badges: List<NewBadge>,
    onShare: (NewBadge) -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    DiaryDialogFrame(onDismiss, modifier, width = DiaryStreakSize.card) {
        BadgeReceiveContent(badges, onShare, onOpen, onDismiss)
    }
}

@Composable
internal fun BadgeReceiveContent(badges: List<NewBadge>, onShare: (NewBadge) -> Unit, onOpen: () -> Unit, onConfirm: () -> Unit) {
    val colors = DiaryTheme.colors
    val type = DiaryTheme.typography
    val single = badges.singleOrNull()
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(DiarySpacing.x6),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Art(badges, onOpen)
        val title =
            single?.let { stringResource(Res.string.badge_receive_one, badgeName(it.badge)) }
                ?: stringResource(Res.string.badge_receive_many, badges.size)
        PhraseText(
            title,
            modifier = Modifier.padding(top = DiarySpacing.x6).semantics { heading() },
            style = type.title1.copy(color = colors.textPrimary, textAlign = TextAlign.Center)
        )
        PhraseText(
            if (single != null) badgeCondition(single.badge, single.tier) else names(badges),
            modifier = Modifier.padding(top = DiarySpacing.x2),
            style = type.body.copy(color = colors.textSecondary, textAlign = TextAlign.Center)
        )
        val buttons = Modifier.fillMaxWidth().padding(top = DiaryStreakSize.artPadding)
        if (single != null) {
            DiaryButtonPair(
                secondary = stringResource(Res.string.badge_share),
                onSecondary = { onShare(single) },
                primary = stringResource(Res.string.badge_receive_confirm),
                onPrimary = onConfirm,
                modifier = buttons
            )
        } else {
            DiaryButton(stringResource(Res.string.badge_receive_confirm), onConfirm, buttons)
        }
        DiaryButton(stringResource(Res.string.badge_receive_go), onOpen, Modifier.fillMaxWidth(), kind = DiaryButtonKind.Text)
    }
}

/** 하나는 128, 둘·셋은 96을 72 간격으로 겹침. 넷부터 셋과 "+N" */
@Composable
private fun Art(badges: List<NewBadge>, onOpen: () -> Unit) {
    val shown = badges.take(SHOWN)
    val size = if (badges.size == 1) DiaryBadgeSize.receiveOne else DiaryBadgeSize.receiveMany
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(DiaryBadgeSize.receiveWindow)
            .background(DiaryTheme.colors.surfaceCard, DiaryShapes.r20)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
        contentAlignment = Alignment.Center
    ) {
        Box {
            shown.forEachIndexed { index, new ->
                Image(
                    rememberBadgePainter(new.badge, new.tier, BadgeFace.LARGE, new.artNumber, size),
                    contentDescription = badgeName(new.badge),
                    modifier =
                        Modifier
                            .padding(start = DiaryBadgeSize.receiveManyStep * index)
                            .size(size)
                            .zIndex((shown.size - index).toFloat())
                )
            }
            val more = badges.size - shown.size
            if (more > 0) {
                BasicText(
                    stringResource(Res.string.badge_receive_more, more),
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .zIndex(shown.size + 1f)
                            .heightIn(min = DiaryBadgeSize.tagHeight)
                            .dropShadow(
                                DiaryShapes.full,
                                Shadow(
                                    radius = DiarySpacing.x2,
                                    color = DiaryTheme.colors.shadow.copy(alpha = TAG_SHADOW_ALPHA),
                                    offset = DpOffset(Dp.Hairline, DiarySpacing.x0_5)
                                )
                            )
                            .background(DiaryTheme.colors.surface, DiaryShapes.full)
                            .padding(horizontal = DiarySpacing.x2, vertical = DiarySpacing.x0_5),
                    style = DiaryTheme.typography.captionStrong.copy(color = DiaryTheme.colors.textSecondary)
                )
            }
        }
    }
}

/** 셋까지는 이름을 모두, 넷부터 둘과 "외 N개" */
@Composable
private fun names(badges: List<NewBadge>): String {
    val all = badges.map { badgeName(it.badge) }
    if (all.size <= SHOWN) return all.joinToString(NAME_GAP)
    return stringResource(Res.string.badge_receive_names_more, all.take(NAMED).joinToString(NAME_GAP), all.size - NAMED)
}

private const val SHOWN = 3

// "+N" 꼬리표 그림자 14%(`docs/design.md` 배지 받는 카드)
private const val TAG_SHADOW_ALPHA = 0.14f
private const val NAMED = 2
private const val NAME_GAP = " · "
