package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.sjhstudio.diary.core.designsystem.component.DiaryActionBar
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryPageEdge
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.DiaryValueLine
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.PhraseTitle
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.diaryScrollFade
import org.sjhstudio.diary.core.designsystem.component.isRailWindow
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.DiaryEntryCard
import org.sjhstudio.diary.core.ui.badge.BadgeEngraving
import org.sjhstudio.diary.core.ui.badge.BadgeFace
import org.sjhstudio.diary.core.ui.badge.LOCKED_BADGE_ALPHA
import org.sjhstudio.diary.core.ui.badge.LockedBadgeFilter
import org.sjhstudio.diary.core.ui.badge.SpinningBadge
import org.sjhstudio.diary.core.ui.badge.UnknownBadgeTint
import org.sjhstudio.diary.core.ui.badge.badgeCondition
import org.sjhstudio.diary.core.ui.badge.badgeGlow
import org.sjhstudio.diary.core.ui.badge.badgeGlowSides
import org.sjhstudio.diary.core.ui.badge.badgeHint
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.core.ui.badge.rememberBadgeBitmap
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.badge.tint
import org.sjhstudio.diary.core.ui.rememberDiaryCountFormat
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_collect_together
import org.sjhstudio.diary.feature.badge.resources.badge_flip
import org.sjhstudio.diary.feature.badge.resources.badge_hint
import org.sjhstudio.diary.feature.badge.resources.badge_last_year
import org.sjhstudio.diary.feature.badge.resources.badge_left_days
import org.sjhstudio.diary.feature.badge.resources.badge_left_entries
import org.sjhstudio.diary.feature.badge.resources.badge_not_found
import org.sjhstudio.diary.feature.badge.resources.badge_not_yet
import org.sjhstudio.diary.feature.badge.resources.badge_progress_label
import org.sjhstudio.diary.feature.badge.resources.badge_received
import org.sjhstudio.diary.feature.badge.resources.badge_related_hidden
import org.sjhstudio.diary.feature.badge.resources.badge_share
import org.sjhstudio.diary.feature.badge.resources.badge_tier_done
import org.sjhstudio.diary.feature.badge.resources.badges_hidden_unknown
import org.sjhstudio.diary.feature.badge.resources.badges_progress

/**
 * 배지 상세(Figma "배지 상세")
 * 위 번짐과 돌려 보는 큰 배지, 값 상자, 같은 묶음 배지. 광고 없음
 */
@Composable
fun BadgeDetailRoute(
    badge: Badge,
    onBack: () -> Unit,
    onOpen: (Badge) -> Unit,
    onOpenEntry: (String) -> Unit,
    onShare: (Badge) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel = koinViewModel<BadgeDetailViewModel>(key = badge.id) { parametersOf(badge) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    BadgeDetailScreen(state, onBack, onOpen, onOpenEntry, onShare, modifier)
}

@Composable
internal fun BadgeDetailScreen(
    state: BadgeDetailState?,
    onBack: () -> Unit,
    onOpen: (Badge) -> Unit,
    onOpenEntry: (String) -> Unit,
    onShare: (Badge) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = state?.book?.get(state.badge)
    val unknown = view != null && view.badge.hidden && !view.earned
    DiaryPageScaffold(bar = { DiaryTopBar(title = "", onBack = onBack) }, modifier = modifier) { top ->
        if (view != null) {
            val sides = if (isRailWindow()) Modifier.badgeGlowSides(DiaryTheme.colors.canvas) else Modifier
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(DiaryBadgeSize.heroGlow)
                    .badgeGlow(if (unknown) UnknownBadgeTint else view.badge.tint)
                    .then(sides)
            )
        }
        Column(Modifier.fillMaxSize()) {
            if (state != null && view != null) {
                val scroll = rememberScrollState()
                DiaryPageEdge(scroll)
                // 아래 공유 버튼이 있을 때만 끝을 흐림. 없으면 내용이 화면 끝까지 이어짐
                val edge = if (view.earned) Modifier.diaryScrollFade(scroll, DiaryTheme.colors.canvas) else Modifier
                Column(
                    Modifier.weight(1f).fillMaxWidth().then(edge).verticalScroll(scroll).padding(top = top),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DetailBody(state, view, unknown, onOpen, onOpenEntry)
                }
                if (view.earned) {
                    DiaryActionBar(Modifier.align(Alignment.CenterHorizontally).widthIn(max = DiaryWriteSize.bodyMax)) {
                        DiaryButton(
                            stringResource(Res.string.badge_share),
                            { onShare(view.badge) },
                            Modifier.fillMaxWidth(),
                            size = DiaryButtonSize.XLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBody(state: BadgeDetailState, view: BadgeView, unknown: Boolean, onOpen: (Badge) -> Unit, onOpenEntry: (String) -> Unit) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val today = rememberToday()
    val dates = rememberDiaryDateFormat()
    val badge = view.badge
    val name = if (unknown) stringResource(Res.string.badges_hidden_unknown) else badgeName(badge)
    val gutter = LocalScreenGutter.current
    Column(
        Modifier.widthIn(max = DiaryWriteSize.bodyMax).fillMaxWidth().padding(horizontal = gutter),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Hero(view, unknown, name, today)
        Spacer(Modifier.height(DiarySpacing.x3_5))
        Tag(stringResource(badge.group.title))
        Spacer(Modifier.height(DiarySpacing.x3_5))
        // 상단 바에 제목이 없어 배지 이름이 화면 제목
        PhraseTitle(
            name,
            style = typography.title1.copy(color = colors.textPrimary, textAlign = TextAlign.Center),
            semantics = { heading() }
        )
        Spacer(Modifier.height(DiarySpacing.x1))
        PhraseText(
            if (unknown) stringResource(Res.string.badge_hint, badgeHint(badge)) else badgeCondition(view),
            style = typography.body.copy(color = colors.textSecondary, textAlign = TextAlign.Center)
        )
        Spacer(Modifier.height(DiarySpacing.x8))
        ValueBox(view, unknown)
        state.lastYear?.let { row ->
            Spacer(Modifier.height(DiarySpacing.x6))
            SectionHeader(stringResource(Res.string.badge_last_year))
            Spacer(Modifier.height(DiarySpacing.x2))
            DiaryEntryCard(row, previewStyle = typography.body, dates = dates, onClick = { onOpenEntry(row.id) })
        }
        if (!view.earned) {
            Spacer(Modifier.height(DiarySpacing.x6))
            SectionHeader(stringResource(if (badge.hidden) Res.string.badge_related_hidden else Res.string.badge_collect_together))
            Spacer(Modifier.height(DiarySpacing.x2))
            Related(state.book.badges.filter { it.badge.group == badge.group && it.badge != badge }, today, onOpen)
        }
        // 받은 배지는 아래 공유 버튼이 시스템 바 자리를 비움
        Spacer((if (view.earned) Modifier else Modifier.navigationBarsPadding()).height(DiarySpacing.x6))
    }
}

/** 큰 배지. 풀기 전에도 자리를 잡아 아래 내용이 밀리지 않게 함 */
@Composable
private fun Hero(view: BadgeView, unknown: Boolean, name: String, today: LocalDate) {
    val badge = view.badge
    val number = view.artNumber(today)
    Box(Modifier.size(DiaryBadgeSize.hero)) {
        if (view.earned) {
            EarnedHero(view, name, number)
        } else {
            // 받기 전에는 돌리지 않음. 뒷면에 새길 이름·날짜가 없음
            Image(
                painter = rememberBadgePainter(badge, view.tier, BadgeFace.LARGE, number, DiaryBadgeSize.hero),
                // 이름은 바로 아래 제목이 읽음
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alpha = if (unknown) 1f else LOCKED_BADGE_ALPHA,
                colorFilter = if (unknown) null else LockedBadgeFilter
            )
        }
    }
}

@Composable
private fun EarnedHero(view: BadgeView, name: String, number: Int) {
    val badge = view.badge
    val received = rememberDiaryDateFormat().fullDate(view.achieved.last())
    val front = rememberBadgeBitmap(badge, view.tier, BadgeFace.LARGE, number)
    val back = rememberBadgeBitmap(badge, view.tier, BadgeFace.BACK, number)
    // 큰 그림을 푸는 동안 앞면으로 자리를 채워 첫 장면이 비지 않음
    // 모음 격자에서 이미 푼 작은 그림을 먼저, 큰 앞면이 풀리면 그것을. 같은 큰 그림을 두 번 풀지 않음
    when {
        front == null ->
            Image(
                painter = rememberBadgePainter(badge, view.tier, number = number, size = DiaryBadgeSize.grid),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )

        back == null -> Image(front, contentDescription = null, modifier = Modifier.fillMaxSize())

        else -> {
            // 이름은 아래 제목이 읽어 그림은 누를 수 있는 동작만 알림
            val flip = stringResource(Res.string.badge_flip)
            SpinningBadge(
                front = front,
                back = back,
                contentDescription = flip,
                flipLabel = flip,
                modifier = Modifier.fillMaxSize()
            ) {
                BadgeEngraving(badge, back, name, received)
            }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Box(
        Modifier
            .heightIn(min = DiaryBadgeSize.tagHeight)
            .background(DiaryTheme.colors.sunken, DiaryShapes.r10)
            .padding(horizontal = DiarySpacing.x2_5, vertical = DiarySpacing.x1),
        contentAlignment = Alignment.Center
    ) {
        BasicText(text, style = DiaryTheme.typography.micro.copy(color = DiaryTheme.colors.textSecondary))
    }
}

@Composable
private fun SectionHeader(text: String) {
    BasicText(text, Modifier.fillMaxWidth(), style = DiaryTheme.typography.label.copy(color = DiaryTheme.colors.textSecondary))
}

/** 받은 날이나 진행. 단계 배지는 단계 다섯과 다음 단계까지 남은 수 */
@Composable
private fun ValueBox(view: BadgeView, unknown: Boolean) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val status = view.status
    val format = rememberDiaryDateFormat()
    val count = rememberDiaryCountFormat()
    Column(
        Modifier.fillMaxWidth().background(colors.sunken, DiaryShapes.r16).padding(DiarySpacing.x5),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
    ) {
        when {
            view.earned ->
                DiaryValueLine(stringResource(Res.string.badge_received), format.fullDate(view.achieved.last()))

            unknown -> DiaryValueLine(stringResource(Res.string.badge_progress_label), stringResource(Res.string.badge_not_found))

            status.goal > 1 && !view.badge.tiered -> {
                DiaryValueLine(
                    stringResource(Res.string.badge_progress_label),
                    stringResource(Res.string.badges_progress, count.format(status.progress), count.format(status.goal))
                )
                DiaryProgressBar(status.progress.toFloat() / status.goal, onSunken = true)
            }

            !view.badge.tiered -> DiaryValueLine(stringResource(Res.string.badge_progress_label), stringResource(Res.string.badge_not_yet))
        }
        if (view.badge.tiered) {
            Steps(view)
            PhraseText(tierLeft(view), style = typography.caption.copy(color = colors.textSecondary))
        }
    }
}

@Composable
private fun Steps(view: BadgeView) {
    val colors = DiaryTheme.colors
    val badge = view.badge
    // 단계마다 같은 폭. 이름이 옆 단계로 넘어가지 않고 길면 두 줄, 그래도 넘치면 줄임
    Row(Modifier.fillMaxWidth()) {
        badge.tiers.indices.forEach { index ->
            val step = index + 1
            val reached = step <= view.tier
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
            ) {
                Image(
                    painter = rememberBadgePainter(badge, step, size = DiaryBadgeSize.step),
                    contentDescription = null,
                    modifier = Modifier.size(DiaryBadgeSize.step),
                    alpha = if (reached) 1f else LOCKED_BADGE_ALPHA,
                    colorFilter = if (reached) null else LockedBadgeFilter
                )
                val labelStyle = DiaryTheme.typography.micro.copy(
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    lineBreak = LineBreak.Heading
                )
                PhraseText(
                    tierLabel(badge, step),
                    style = labelStyle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = shrinkToFit(labelStyle)
                )
            }
        }
    }
}

@Composable
private fun tierLeft(view: BadgeView): String {
    val badge = view.badge
    if (view.tier >= badge.tiers.size) return stringResource(Res.string.badge_tier_done)
    val goal = view.goal
    val count = rememberDiaryCountFormat()
    val left = goal - view.status.progress
    val line = if (badge == Badge.DAILY_STREAK) Res.plurals.badge_left_days else Res.plurals.badge_left_entries
    return pluralStringResource(line, left, count.format(goal), count.format(left))
}

/**
 * 같은 묶음의 다른 배지. 목록 순서대로 자리 고정
 * 가로·세로 간격을 같게 두고, 칸 수는 배지가 기준 크기에 가장 가깝게 들어가는 수(폰 5칸, 태블릿은 더)
 */
@Composable
private fun Related(views: List<BadgeView>, today: LocalDate, onOpen: (Badge) -> Unit) {
    val gap = DiaryBadgeSize.relatedGap
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(DiaryTheme.colors.sunken, DiaryShapes.r16).padding(DiarySpacing.x4)
    ) {
        val columns = ((maxWidth + gap) / (DiaryBadgeSize.related + gap)).roundToInt().coerceAtLeast(1)
        val size = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            views.chunked(columns).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEach { RelatedBadge(it, size, today, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun RelatedBadge(view: BadgeView, size: Dp, today: LocalDate, onOpen: (Badge) -> Unit) {
    val badge = view.badge
    val unknown = badge.hidden && !view.earned
    // 숨은 배지도 목록에서는 다른 못 받은 배지처럼 흐리게. 색은 상세에서만
    val locked = !view.earned
    val name = if (unknown) stringResource(Res.string.badges_hidden_unknown) else badgeName(badge)
    val interaction = remember { MutableInteractionSource() }
    Image(
        painter = rememberBadgePainter(badge, view.tier, number = view.artNumber(today), size = size),
        contentDescription = null,
        modifier =
            Modifier
                .size(size)
                .diaryPress(interaction, DiaryTheme.colors.textPrimary, DiaryShapes.full)
                .clickable(interactionSource = interaction, indication = null) { onOpen(badge) }
                .clearAndSetSemantics {
                    contentDescription = name
                    role = Role.Button
                },
        alpha = if (locked) LOCKED_BADGE_ALPHA else 1f,
        colorFilter = if (locked) LockedBadgeFilter else null
    )
}
