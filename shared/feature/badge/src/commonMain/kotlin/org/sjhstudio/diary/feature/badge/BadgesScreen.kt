package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryPageEdge
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.PhraseTitle
import org.sjhstudio.diary.core.designsystem.component.diaryPageContentPadding
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeGroup
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.DiaryCountFormat
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.badge.LOCKED_BADGE_ALPHA
import org.sjhstudio.diary.core.ui.badge.LockedBadgeFilter
import org.sjhstudio.diary.core.ui.badge.badgeArtReach
import org.sjhstudio.diary.core.ui.badge.badgeHint
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.rememberDiaryCountFormat
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badges_fresh_badge
import org.sjhstudio.diary.feature.badge.resources.badges_fresh_count
import org.sjhstudio.diary.feature.badge.resources.badges_group_count
import org.sjhstudio.diary.feature.badge.resources.badges_group_hidden
import org.sjhstudio.diary.feature.badge.resources.badges_group_moment
import org.sjhstudio.diary.feature.badge.resources.badges_group_record
import org.sjhstudio.diary.feature.badge.resources.badges_group_season
import org.sjhstudio.diary.feature.badge.resources.badges_group_steady
import org.sjhstudio.diary.feature.badge.resources.badges_group_time_weather
import org.sjhstudio.diary.feature.badge.resources.badges_group_use
import org.sjhstudio.diary.feature.badge.resources.badges_heading
import org.sjhstudio.diary.feature.badge.resources.badges_heading_all
import org.sjhstudio.diary.feature.badge.resources.badges_hidden_unknown
import org.sjhstudio.diary.feature.badge.resources.badges_progress
import org.sjhstudio.diary.feature.badge.resources.badges_tier_days
import org.sjhstudio.diary.feature.badge.resources.badges_tier_entries
import org.sjhstudio.diary.feature.badge.resources.badges_tier_line
import org.sjhstudio.diary.feature.badge.resources.badges_title
import org.sjhstudio.diary.feature.badge.resources.badges_years

/**
 * 배지 모음(Figma "배지 모음")
 * 묶음마다 격자, 무료 사용자는 계절과 기록 사이([adSlot])와 맨 아래([endAdSlot])에 광고 하나씩
 */
@Composable
fun BadgesRoute(
    onBack: () -> Unit,
    onOpen: (Badge) -> Unit,
    modifier: Modifier = Modifier,
    adSlot: @Composable (Modifier) -> Unit = {},
    endAdSlot: @Composable (Modifier) -> Unit = {},
    initialBadge: Badge? = null
) {
    val viewModel = koinViewModel<BadgesViewModel>()
    val book by viewModel.book.collectAsStateWithLifecycle()
    // 모음을 보는 동안 들어온 새 배지도 바로 본 것으로
    val hasNews = book?.hasNews == true
    LaunchedEffect(hasNews) { if (hasNews) viewModel.opened() }
    BadgesScreen(book, onBack, onOpen, modifier, adSlot, endAdSlot, initialBadge)
}

@Composable
internal fun BadgesScreen(
    book: BadgeBook?,
    onBack: () -> Unit,
    onOpen: (Badge) -> Unit,
    modifier: Modifier = Modifier,
    adSlot: @Composable (Modifier) -> Unit = {},
    endAdSlot: @Composable (Modifier) -> Unit = {},
    initialBadge: Badge? = null
) {
    DiaryPageScaffold(bar = { DiaryTopBar(title = stringResource(Res.string.badges_title), onBack = onBack) }, modifier = modifier) { top ->
        if (book != null) BadgeGrid(book, top, onOpen, adSlot, endAdSlot, initialBadge)
    }
}

@Composable
private fun BadgeGrid(
    book: BadgeBook,
    top: Dp,
    onOpen: (Badge) -> Unit,
    adSlot: @Composable (Modifier) -> Unit,
    endAdSlot: @Composable (Modifier) -> Unit,
    initialBadge: Badge?
) {
    val gutter = LocalScreenGutter.current
    val today = rememberToday()
    // 칸마다 만들지 않게 격자에서 한 번
    val formats = CellFormats(rememberDiaryDateFormat(), rememberDiaryCountFormat())
    val groups = remember(book.badges) { book.badges.groupBy { it.badge.group } }
    val nearby = remember(book.badges) { book.nearby }
    var showNearby by rememberSaveable { mutableStateOf(false) }
    val start = remember(groups, initialBadge) { badgeGridStart(groups, initialBadge) }
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = start)
    DiaryPageEdge(grid)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(DiaryBadgeSize.gridCellMin * LocalDensity.current.fontScale.coerceIn(1f, MAX_CELL_SCALE)),
            // 칸이 끝없이 늘면 태블릿에서 여덟 개뿐인 묶음이 왼쪽에 몰림
            modifier = Modifier.widthIn(max = DiaryWriteSize.bodyMax).fillMaxSize(),
            contentPadding = diaryPageContentPadding(top, horizontal = gutter, bottom = DiarySpacing.x6)
        ) {
            item(key = "heading", span = { GridItemSpan(maxLineSpan) }, contentType = "heading") {
                Column {
                    Heading(book)
                    if (nearby.isNotEmpty()) NearbyBadgeCard(nearby) { showNearby = true }
                }
            }
            BadgeGroup.entries.forEachIndexed { index, group ->
                // 숨은 배지까지 내려야 보이지 않게 계절 다음에 둠. 광고가 없으면 여백도 없게 묶음 제목과 한 칸
                val adAbove = BadgeGroup.entries.getOrNull(index - 1) == BadgeGroup.SEASON
                badgeGroup(groups[group].orEmpty(), group, first = index == 0, today, formats, onOpen) {
                    if (adAbove) {
                        adSlot(
                            Modifier.padding(top = DiaryBadgeSize.groupGap - DiaryBadgeSize.cellBottom, bottom = DiaryBadgeSize.cellBottom)
                        )
                    }
                }
            }
            item(key = "end_ad", span = { GridItemSpan(maxLineSpan) }, contentType = "ad") {
                endAdSlot(Modifier.padding(top = DiaryBadgeSize.groupGap - DiaryBadgeSize.cellBottom))
            }
        }
    }
    if (showNearby) {
        NearbyBadgeSheet(nearby, onDismiss = { showNearby = false }, onOpen = onOpen)
    }
}

@Composable
private fun Heading(book: BadgeBook) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val total = book.badges.size
    val earned = book.earnedCount
    Column(Modifier.padding(top = DiarySpacing.x2), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5)) {
        PhraseTitle(
            if (earned == total) {
                stringResource(Res.string.badges_heading_all, total)
            } else {
                stringResource(Res.string.badges_heading, total, earned)
            },
            style = typography.title2.copy(color = colors.textPrimary)
        )
        val fresh = book.freshCount
        if (fresh > 0) {
            PhraseText(
                pluralStringResource(Res.plurals.badges_fresh_count, fresh, fresh),
                style = typography.body.copy(color = colors.textSecondary)
            )
        }
    }
}

internal fun badgeGridStart(groups: Map<BadgeGroup, List<BadgeView>>, target: Badge?): Int {
    if (target == null) return 0
    val offset = groups[target.group].orEmpty().indexOfFirst { it.badge == target }
    var index = 1 // 목록 제목
    for (group in BadgeGroup.entries) {
        index++ // 묶음 제목과 광고는 한 칸을 쓴다.
        if (group == target.group) break
        index += groups[group].orEmpty().size
    }
    return if (offset < 0) 0 else index + offset
}

private fun LazyGridScope.badgeGroup(
    views: List<BadgeView>,
    group: BadgeGroup,
    first: Boolean,
    today: LocalDate,
    formats: CellFormats,
    onOpen: (Badge) -> Unit,
    above: @Composable () -> Unit
) {
    item(key = "group:${group.name}", span = { GridItemSpan(maxLineSpan) }, contentType = "group") {
        Column {
            above()
            GroupHeader(group, earned = views.count { it.earned }, total = views.size, first = first)
        }
    }
    // 숨은 배지도 목록 순서대로 자리가 고정. 찾은 것을 앞으로 모으면 물음표의 힌트가 바뀜
    items(views, key = {
        it.badge.id
    }, contentType = { "badge" }) { view -> BadgeCell(view, today, formats, onClick = { onOpen(view.badge) }) }
}

@Composable
private fun GroupHeader(group: BadgeGroup, earned: Int, total: Int, first: Boolean) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    Row(
        Modifier.padding(
            top = if (first) DiarySpacing.x6 else DiaryBadgeSize.groupGap - DiaryBadgeSize.cellBottom,
            bottom = DiarySpacing.x2 - DiaryBadgeSize.cellTop
        ),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(stringResource(group.title), style = typography.label.copy(color = colors.textSecondary))
        BasicText(stringResource(Res.string.badges_group_count, earned, total), style = typography.label.copy(color = colors.textSecondary))
    }
}

@Composable
private fun BadgeCell(view: BadgeView, today: LocalDate, formats: CellFormats, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val badge = view.badge
    val unknown = badge.hidden && !view.earned
    val name = if (unknown) stringResource(Res.string.badges_hidden_unknown) else badgeName(badge)
    // 칸이 좁아 보이는 날짜는 숫자. 숫자 날짜는 "점"으로 읽혀 낭독은 긴 날짜
    val detail = cellDetail(view, formats.count, formats.date::numericDate)
    val spokenDetail = cellDetail(view, formats.count, formats.date::fullDate)
    val fresh = if (view.fresh) stringResource(Res.string.badges_fresh_badge) else null
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(name, fresh, spokenDetail).joinToString(", ")
                role = Role.Button
            }
            .padding(
                start = DiaryBadgeSize.cellSide,
                top = DiaryBadgeSize.cellTop,
                end = DiaryBadgeSize.cellSide,
                bottom = DiaryBadgeSize.cellBottom
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 숨은 배지도 다른 못 받은 배지처럼 흐리게. 색은 상세에서만
        val locked = !view.earned
        val number = view.artNumber(today)
        val art = Modifier.size(DiaryBadgeSize.grid)
        Image(
            painter = rememberBadgePainter(badge, view.tier, number = number, size = DiaryBadgeSize.grid),
            contentDescription = null,
            modifier =
                if (view.fresh) {
                    art.freshBadgeDot(badgeArtReach(badge, view.tier, number), colors.accentOnGlass)
                } else {
                    art
                },
            alpha = if (locked) LOCKED_BADGE_ALPHA else 1f,
            colorFilter = if (locked) LockedBadgeFilter else null
        )
        // 무지개·플래티넘은 그림 아래 투명 여백이 얕아 글씨에 붙지 않게
        Spacer(Modifier.height(DiaryBadgeSize.gridNameGap))
        if (unknown) {
            // 숨은 배지는 이름 대신 힌트 두 줄. 칸 높이는 이름·진행 두 줄과 비슷
            PhraseText(
                detail.orEmpty(),
                style = typography.micro.copy(color = colors.textSecondary, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
                minLines = 2,
                maxLines = NAME_LINES,
                autoSize = shrinkToFit(typography.micro),
                overflow = TextOverflow.Ellipsis
            )
            return@Column
        }
        // 긴 언어·큰 글자에서 잘리지 않게 세 줄까지. 칸보다 긴 낱말은 조금 줄임
        val nameStyle = typography.captionStrong.copy(
            color = if (view.earned) colors.textPrimary else colors.textSecondary,
            textAlign = TextAlign.Center,
            lineBreak = LineBreak.Heading
        )
        PhraseText(
            name,
            style = nameStyle,
            maxLines = NAME_LINES,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(nameStyle)
        )
        Spacer(Modifier.height(DiarySpacing.x0_5))
        // 날짜·진행은 큰 글자에서 넘치면 조금 줄임
        val detailStyle = typography.micro.copy(
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        BasicText(
            detail.orEmpty(),
            style = detailStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(detailStyle)
        )
    }
}

/** 받은 날·지금 단계, 못 받았으면 진행, 숨은 배지는 힌트 */
@Composable
private fun cellDetail(view: BadgeView, count: DiaryCountFormat, date: (LocalDate) -> String): String? {
    val status = view.status
    val badge = view.badge
    return when {
        badge.hidden && !view.earned -> badgeHint(badge)
        badge == Badge.YEARS_TOGETHER && view.earned -> pluralStringResource(Res.plurals.badges_years, view.tier, view.tier)
        badge.tiered && view.earned -> stringResource(Res.string.badges_tier_line, view.tier, badge.tiers.size)
        view.earned -> date(view.achieved.last())
        status.goal > 1 -> stringResource(Res.string.badges_progress, count.format(status.progress), count.format(status.goal))
        else -> null
    }
}

/** 단계 이름. 매일 쓰기는 일, 쌓인 일기는 편 */
@Composable
internal fun tierLabel(badge: Badge, tier: Int): String {
    val goal = rememberDiaryCountFormat().format(badge.tiers[tier - 1])
    return stringResource(if (badge == Badge.DAILY_STREAK) Res.string.badges_tier_days else Res.string.badges_tier_entries, goal)
}

internal val BadgeGroup.title: StringResource
    get() =
        when (this) {
            BadgeGroup.STEADY -> Res.string.badges_group_steady
            BadgeGroup.MOMENT -> Res.string.badges_group_moment
            BadgeGroup.TIME_WEATHER -> Res.string.badges_group_time_weather
            BadgeGroup.SEASON -> Res.string.badges_group_season
            BadgeGroup.RECORD -> Res.string.badges_group_record
            BadgeGroup.USE -> Res.string.badges_group_use
            BadgeGroup.HIDDEN -> Res.string.badges_group_hidden
        }

/** 모음 칸 이름 줄 수. 긴 언어 큰 글자까지 */
private const val NAME_LINES = 3
private const val MAX_CELL_SCALE = 1.5f

/** 모음 칸이 나눠 쓰는 형식기 */
@Immutable
private data class CellFormats(val date: DiaryDateFormat, val count: DiaryCountFormat)
