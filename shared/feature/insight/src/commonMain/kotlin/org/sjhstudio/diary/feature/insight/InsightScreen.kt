package org.sjhstudio.diary.feature.insight

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryEmptyLine
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassTextButton
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiaryIconButton
import org.sjhstudio.diary.core.designsystem.component.DiarySegmentedTabs
import org.sjhstudio.diary.core.designsystem.component.DiaryTabTopBar
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBarScaffold
import org.sjhstudio.diary.core.designsystem.component.LocalTabBarSpace
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.SnapTitleOnRest
import org.sjhstudio.diary.core.designsystem.component.diaryLargeTitle
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.diaryTabTitle
import org.sjhstudio.diary.core.designsystem.component.diaryTouchOutset
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.component.titleCollapse
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.CenteredLineBreak
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryInsightSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodCounts
import org.sjhstudio.diary.core.model.StatsPeriod
import org.sjhstudio.diary.core.model.percentOf
import org.sjhstudio.diary.core.ui.ContextTipBar
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.LoadFailedLine
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.OnTabReselected
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.moodColor
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.insight.resources.Res
import org.sjhstudio.diary.feature.insight.resources.insight_adv_share
import org.sjhstudio.diary.feature.insight.resources.insight_adv_title
import org.sjhstudio.diary.feature.insight.resources.insight_empty
import org.sjhstudio.diary.feature.insight.resources.insight_entry_count
import org.sjhstudio.diary.feature.insight.resources.insight_flow_all
import org.sjhstudio.diary.feature.insight.resources.insight_flow_month
import org.sjhstudio.diary.feature.insight.resources.insight_flow_week
import org.sjhstudio.diary.feature.insight.resources.insight_flow_year
import org.sjhstudio.diary.feature.insight.resources.insight_map_hint
import org.sjhstudio.diary.feature.insight.resources.insight_mood_count
import org.sjhstudio.diary.feature.insight.resources.insight_mood_join
import org.sjhstudio.diary.feature.insight.resources.insight_next
import org.sjhstudio.diary.feature.insight.resources.insight_no_mood_count
import org.sjhstudio.diary.feature.insight.resources.insight_no_moods
import org.sjhstudio.diary.feature.insight.resources.insight_period_sheet_title
import org.sjhstudio.diary.feature.insight.resources.insight_previous
import org.sjhstudio.diary.feature.insight.resources.insight_section_days
import org.sjhstudio.diary.feature.insight.resources.insight_section_moods
import org.sjhstudio.diary.feature.insight.resources.insight_summary_counts
import org.sjhstudio.diary.feature.insight.resources.insight_tab_all
import org.sjhstudio.diary.feature.insight.resources.insight_tab_month
import org.sjhstudio.diary.feature.insight.resources.insight_tab_week
import org.sjhstudio.diary.feature.insight.resources.insight_tab_year
import org.sjhstudio.diary.feature.insight.resources.insight_title
import org.sjhstudio.diary.feature.insight.resources.insight_top_all
import org.sjhstudio.diary.feature.insight.resources.insight_top_even
import org.sjhstudio.diary.feature.insight.resources.insight_top_month
import org.sjhstudio.diary.feature.insight.resources.insight_top_past
import org.sjhstudio.diary.feature.insight.resources.insight_top_week
import org.sjhstudio.diary.feature.insight.resources.insight_top_year
import org.sjhstudio.diary.feature.insight.resources.insight_week_number
import org.sjhstudio.diary.feature.insight.resources.insight_write
import org.sjhstudio.diary.feature.insight.resources.insight_year_map
import org.sjhstudio.diary.feature.insight.resources.tip_insight_open

/** 돌아보기(Figma "돌아보기 (S5)"). 숫자보다 말로 먼저 알리고, 기분 막대를 누르면 그 일기들로 감 */
@Composable
fun InsightRoute(
    onMood: (Mood, DateRange?) -> Unit,
    modifier: Modifier = Modifier,
    onPeriod: (DateRange) -> Unit = {},
    onPlus: () -> Unit = {},
    onOpenAdvancedStats: () -> Unit = {},
    onWrite: () -> Unit = {},
    badgeChip: (@Composable () -> Unit)? = null,
    adSlot: @Composable () -> Unit = {}
) {
    val viewModel = koinViewModel<InsightViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val period = state.period
    val advancedOpen by viewModel.advancedOpen.collectAsStateWithLifecycle()
    val today by viewModel.todayState.collectAsStateWithLifecycle()
    val first by viewModel.first.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel, rememberToday()) {
        viewModel.refreshToday()
        onPauseOrDispose {}
    }
    InsightScreen(
        period = period,
        data = state.data,
        failed = state.failed,
        onRetry = viewModel::retry,
        today = today,
        onKind = viewModel::select,
        onPrevious = viewModel::previous,
        onNext = viewModel::next,
        onJump = viewModel::jump,
        first = first,
        onMood = {
            viewModel.tried()
            onMood(it, period.range)
        },
        modifier = modifier,
        onPeriod = {
            viewModel.tried()
            onPeriod(it)
        },
        advancedOpen = advancedOpen,
        onPlus = onPlus,
        onOpenAdvancedStats = onOpenAdvancedStats,
        advancedAllowed = viewModel::advancedAllowed,
        onWrite = onWrite,
        badgeChip = badgeChip,
        adSlot = adSlot
    )
}

@Composable
internal fun InsightScreen(
    period: StatsPeriod,
    data: InsightData?,
    today: LocalDate,
    onKind: (InsightKind) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMood: (Mood) -> Unit,
    first: LocalDate?,
    modifier: Modifier = Modifier,
    onJump: (StatsPeriod) -> Unit = {},
    failed: Boolean = false,
    onRetry: () -> Unit = {},
    onPeriod: (DateRange) -> Unit = {},
    advancedOpen: Boolean = false,
    advancedAllowed: suspend () -> Boolean = { advancedOpen },
    onPlus: () -> Unit = {},
    onOpenAdvancedStats: () -> Unit = {},
    onWrite: () -> Unit = {},
    /** 상단 바 왼쪽 배지 칩. 배지 기능이 그림 */
    badgeChip: (@Composable () -> Unit)? = null,
    adSlot: @Composable () -> Unit = {}
) {
    val colors = DiaryTheme.colors
    val dates = rememberDiaryDateFormat()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // 요금제를 기다리는 동안 다시 눌러도 화면이 두 번 열리지 않게
    var deciding by remember { mutableStateOf(false) }
    OnTabReselected { scroll.animateScrollTo(0) }
    var titleHeight by remember { mutableIntStateOf(0) }
    SnapTitleOnRest(scroll, titleHeight)
    var picking by rememberSaveable { mutableStateOf(false) }
    DiaryTopBarScaffold(
        modifier = modifier,
        contentMaxWidth = DiaryWriteSize.bodyMax,
        topBar = {
            // 큰 제목이 바 밑으로 스크롤된 만큼 바에 작은 제목이 나타남(`docs/design.md` 탭 상단 바)
            // 고급 통계 단추는 탭마다 같아 어느 탭에서나 보이는 바 오른쪽에
            DiaryTabTopBar(
                title = stringResource(Res.string.insight_title),
                collapsed = { titleCollapse(scroll.value, titleHeight) },
                contentMaxWidth = DiaryWriteSize.bodyMax,
                leading = badgeChip?.let { chip -> { chip() } },
                actions = {
                    DiaryGlassTextButton(
                        stringResource(Res.string.insight_adv_title),
                        {
                            if (!deciding) {
                                deciding = true
                                scope.launch {
                                    try {
                                        if (advancedAllowed()) onOpenAdvancedStats() else onPlus()
                                    } finally {
                                        deciding = false
                                    }
                                }
                            }
                        },
                        icon = DiaryIcons.SparklesSolid,
                        tint = DiaryTheme.colors.accentOnGlass,
                        // 요금제를 기다리는 동안 누른 것이 보이게
                        loading = deciding
                    )
                }
            )
        }
    ) { top ->
        Column(
            Modifier
                .widthIn(max = DiaryWriteSize.bodyMax)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = LocalScreenGutter.current)
                .padding(top = top, bottom = LocalTabBarSpace.current + DiarySpacing.x14 + DiarySpacing.x6)
        ) {
            BasicText(
                stringResource(Res.string.insight_title),
                modifier =
                    Modifier
                        .diaryTabTitle { titleHeight = it }
                        .diaryLargeTitle { titleCollapse(scroll.value, titleHeight) }
                        .semantics { heading() },
                style = DiaryTheme.typography.display.copy(color = colors.textPrimary)
            )
            Spacer(Modifier.height(DiarySpacing.x3))
            DiarySegmentedTabs(
                labels =
                    listOf(
                        stringResource(Res.string.insight_tab_week),
                        stringResource(Res.string.insight_tab_month),
                        stringResource(Res.string.insight_tab_year),
                        stringResource(Res.string.insight_tab_all)
                    ),
                selected = period.kind.ordinal,
                onSelect = { onKind(InsightKind.entries[it]) }
            )
            // 전체는 넘기거나 고를 기간이 없어 기간 줄 없이 요약을 바로 붙임
            if (period == StatsPeriod.All) {
                Spacer(Modifier.height(DiarySpacing.x3))
            } else {
                Spacer(Modifier.height(DiarySpacing.x1))
                PeriodNav(
                    periodLabel(period, dates, today),
                    first?.let { period.previous(it) != null },
                    period.next(today) != null,
                    onPrevious,
                    onNext,
                    // 첫날을 읽기 전에는 고를 범위를 몰라 누르지 않음. 누른 것이 남았다가 시트가 늦게 저절로 뜸
                    onPick = if (first != null) ({ picking = true }) else null
                )
            }
            // 빈 한 줄은 위 24를 스스로 둠
            // 새 기간을 읽는 동안 앞 기간 숫자는 숨기고 자리만 유지. 빼면 아래 광고가 올라왔다 내려가며 새로 불려 옴
            var read by remember { mutableStateOf(data) }
            SideEffect { if (data != null) read = data }
            val shown = data ?: read
            // 처음 보는 기간을 잠깐 읽는 동안 하얗게 번쩍이지 않게 천천히 옅어짐
            val reduceMotion = rememberReduceMotion()
            val shade by animateFloatAsState(if (data == null) 0f else 1f, tween(if (reduceMotion) 0 else DiaryMotion.QUICK_MILLIS))
            // 옅어지는 값은 그리기 단계에서만 읽음. 화면을 짤 때 읽으면 옅어지는 동안 화면 전체를 프레임마다 다시 짬
            // 숨긴 앞 기간은 스크린 리더도 읽지 않고 누르거나 초점이 가지 않음. 누르면 보이지 않는 칸의 기간으로 찾기가 열림
            val inert = if (data == null) Modifier.clearAndSetSemantics {}.blockTouches() else Modifier
            val hidden = Modifier.fillMaxWidth().graphicsLayer { alpha = shade }.then(inert)
            if (shown?.counts?.total != 0) Spacer(Modifier.height(DiarySpacing.x3))
            // 탭을 처음 열 때는 뼈대가 바로, 기간을 바꾸는 다시 읽기는 0.3초 뒤라 짧은 틈에는 안 보임
            Box {
                when {
                    shown == null -> Unit

                    shown.counts.total == 0 -> Column(hidden) {
                        DiaryEmptyLine(stringResource(Res.string.insight_empty), stringResource(Res.string.insight_write), onWrite)
                    }

                    else -> Content(period, shown.counts, shown.days, shown.pixels, today, onMood, onPeriod, hidden)
                }
                when {
                    data != null -> Unit

                    failed -> LoadFailedLine(onRetry)

                    // 다시 읽는 동안은 앞 기간 자리 안에서만 그림. 뼈대 크기를 따르면 아래 광고가 밀렸다 돌아오며 깜빡임
                    shown != null -> InsightSkeleton(period.kind, Modifier.matchParentSize().clipToBounds())

                    else -> InsightSkeleton(period.kind, delayed = false)
                }
            }
            if (shown != null && shown.counts.total > 0) {
                // 기분 막대 줄은 아래가 비어 있어 묶음 사이와 비슷하게 보이도록 줄임
                Spacer(Modifier.height(if (shown.counts.top.isEmpty()) DiarySpacing.x8 else DiarySpacing.x5))
                adSlot()
            }
        }
    }
    if (picking && first != null) {
        InsightPeriodSheet(
            period,
            today,
            first,
            onPick = {
                picking = false
                onJump(it)
            },
            onDismiss = { picking = false }
        )
    }
}

/** 주는 올해면 연도를 뺌(홈 달 머리글과 같음). 해가 바뀌는 주는 형식이 양쪽에 연도를 붙임. 월·년은 늘 연도 */
internal fun periodLabel(period: StatsPeriod, dates: DiaryDateFormat, today: LocalDate): String = when (period) {
    is StatsPeriod.Week -> dates.dateRange(period.range.start, period.range.end, withYear = period.range.start.year != today.year)

    is StatsPeriod.Month -> dates.yearMonth(period.month.onDay(1))

    is StatsPeriod.Year -> dates.year(LocalDate(period.year, 1, 1))

    // 전체는 기간 줄을 그리지 않음
    StatsPeriod.All -> ""
}

/** 기간 이름을 누르면 기간 고르기. 고를 범위를 모르면 [onPick]이 null */
@Composable
private fun PeriodNav(
    label: String,
    hasPrevious: Boolean?,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPick: (() -> Unit)?
) {
    val colors = DiaryTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 넘길 곳이 없으면 자리는 두고 흐리게. 첫날을 읽기 전([hasPrevious]가 null)에는 꺼짐이라 하지 않고 자리만
        // 누르는 칸 안쪽 여백만큼 밀어 화살표를 위아래 내용과 같은 선에 맞춤
        DiaryIconButton(
            DiaryIcons.ChevronLeft,
            stringResource(Res.string.insight_previous),
            onPrevious,
            Modifier
                .offset(x = -DiarySpacing.x3)
                .then(if (hasPrevious == null) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier),
            enabled = hasPrevious == true
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            // 이름과 아래 화살표를 한 덩어리로 가운데에. 누르는 면은 달력 시트 제목과 같음
            val interaction = remember { MutableInteractionSource() }
            Row(
                Modifier
                    .heightIn(min = DiarySpacing.minTouchTarget)
                    .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = onPick != null,
                        role = Role.Button,
                        onClickLabel = stringResource(Res.string.insight_period_sheet_title),
                        onClick = { onPick?.invoke() }
                    )
                    .padding(horizontal = DiarySpacing.x2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PeriodLabel(label)
            }
        }
        DiaryIconButton(
            DiaryIcons.ChevronRight,
            stringResource(Res.string.insight_next),
            onNext,
            Modifier.offset(x = DiarySpacing.x3),
            enabled = hasNext
        )
    }
}

/**
 * 글자가 커져 넘치면 기간이 가려지지 않게 두 줄까지, 줄 길이는 고르게
 * 화살표 자리를 먼저 빼고 글을 재어, 두 줄이어도 화살표가 마지막 글자 바로 뒤에 옴
 */
@Composable
private fun PeriodLabel(label: String) {
    val colors = DiaryTheme.colors
    val lastLine = remember { LastLine() }
    Layout({
        BasicText(
            label.replace('\u00A0', ' '),
            style = DiaryTheme.typography.headline.copy(
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                lineBreak = CenteredLineBreak
            ),
            onTextLayout = { lastLine.layout = it },
            autoSize = shrinkToFit(DiaryTheme.typography.headline),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        DiaryIcon(DiaryIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary, size = DiaryIconSize.i16)
    }) { (text, icon), constraints ->
        val arrow = icon.measure(Constraints())
        val gap = DiarySpacing.x1.roundToPx()
        val name = text.measure(constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - gap - arrow.width).coerceAtLeast(0)))
        val x = lastLine.right() + gap
        layout(maxOf(name.width, x + arrow.width), name.height) {
            name.place(0, 0)
            arrow.place(x, lastLine.center() - arrow.height / 2)
        }
    }
}

/** 글을 잰 결과. 같은 측정 안에서만 읽어 상태로 두지 않음 */
private class LastLine {
    var layout: TextLayoutResult? = null

    fun right(): Int = layout?.run { ceil(getLineRight(lineCount - 1)).toInt() } ?: 0

    fun center(): Int = layout?.run { ((getLineTop(lineCount - 1) + getLineBottom(lineCount - 1)) / 2).roundToInt() } ?: 0
}

internal val InsightSectionGap = DiarySpacing.x8
private val TipGap = DiarySpacing.x6
private val FlowCellPadding = DiarySpacing.x1

@Composable
private fun Content(
    period: StatsPeriod,
    counts: MoodCounts,
    days: List<DayMood>,
    pixels: Map<LocalDate, Mood?>,
    today: LocalDate,
    onMood: (Mood) -> Unit,
    onPeriod: (DateRange) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        val colors = DiaryTheme.colors
        // 아래 기분 막대와 같은 순서
        val top = Mood.ordered.filter { it in counts.top }
        Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1)) {
            // 가장 많았던 기분 이름 앞에 글자 크기만 한 얼굴을 붙여 문장 안에서 먼저 읽히게
            // 굵기나 색으로 나누면 굵기가 하나뿐인 글꼴에서 강조가 사라지거나 문장이 흐려짐
            val title = DiaryTheme.typography.title2
            // 두 줄이면 줄 길이를 고르게(Android)
            // iOS는 이 설정이 없고 일본어는 아무 글자에서나 끊겨 마지막 줄에 "す"만 남아, 일본어 문구에 끊을 자리를 넣음
            MoodSentence(summary(period, top, today), top, title.copy(color = colors.textPrimary, lineBreak = CenteredLineBreak))
            BasicText(countLine(counts), style = DiaryTheme.typography.caption.copy(color = colors.textSecondary))
        }
        val belowTip = InsightSectionGap - TipGap
        Spacer(Modifier.height(TipGap))
        // 기분을 누를 수 있다는 걸 처음 한 번 알림. 누를 기분이 없는 기간에는 띄우지 않음
        // 주별 기분 칸과 자주 고른 기분 줄이 모두 눌려, 처음 만나는 주별 기분 위에 두고 두 곳에 맞는 문구로
        // 안내가 닫히면 묶음 사이 32만 남게 나머지 여백은 안내에 붙임
        if (top.isNotEmpty()) {
            ContextTipBar(
                ContextTip.INSIGHT_OPEN,
                stringResource(Res.string.tip_insight_open),
                Modifier.padding(bottom = TipGap - belowTip)
            )
        }
        Spacer(Modifier.height(belowTip))
        MoodFlow(period, days, rememberDiaryDateFormat(), onPeriod)
        Spacer(Modifier.height(InsightSectionGap - FlowCellPadding))
        if (period is StatsPeriod.Year) {
            SectionTitle(stringResource(Res.string.insight_section_days))
            Spacer(Modifier.height(DiarySpacing.x1))
            PhraseText(
                stringResource(Res.string.insight_map_hint),
                style = DiaryTheme.typography.caption.copy(color = colors.textSecondary)
            )
            Spacer(Modifier.height(DiarySpacing.x4))
            YearMap(period.year, pixels, today)
            Spacer(Modifier.height(InsightSectionGap))
        }
        // 쓴 적 없는 기분은 줄을 차지하지 않게. 주 보기에서는 0인 줄이 대부분
        val rows = counts.sorted().filter { (_, count) -> count > 0 }
        if (rows.isEmpty()) return@Column
        SectionTitle(stringResource(Res.string.insight_section_moods))
        // 막대 줄 안쪽 위 10까지 합쳐 제목과 얼굴 사이 16
        Spacer(Modifier.height(DiarySpacing.x1_5))
        val most = counts.counts.values.maxOrNull() ?: 0
        // 이름·숫자 칸은 언어와 일기 수로 길이가 달라 가장 긴 글에 맞춰 줄마다 같은 폭
        val names = rows.map { (mood, _) -> moodName(mood) }
        val amounts = rows.map { (_, count) -> stringResource(Res.string.insight_mood_count, count.grouped()) }
        val shares = rows.map { (_, count) -> stringResource(Res.string.insight_adv_share, percentOf(count, counts.picked)) }
        val widths = MoodBarWidths(
            name = widestText(names, DiaryTheme.typography.body),
            amount = widestText(amounts, DiaryTheme.typography.bodyStrong),
            share = widestText(shares, DiaryTheme.typography.caption)
        )
        rows.forEachIndexed { index, (mood, count) ->
            MoodBar(mood, count.toFloat() / most, names[index], amounts[index], shares[index], widths, onMood)
        }
    }
}

/** 돌아보기 묶음 제목. 기분 흐름, 연간 지도, 기분 막대가 같이 씀 */
@Composable
private fun SectionTitle(text: String) {
    BasicText(
        text,
        modifier = Modifier.semantics { heading() },
        style = DiaryTheme.typography.headline.copy(color = DiaryTheme.colors.textPrimary)
    )
}

/**
 * 기분 이름은 모두 받침으로 끝나 문구에 조사 "이"를 그대로 둠
 * 셋 이상 같으면 나열 대신 고르게 나뉘었다고 알림
 */
@Composable
private fun summary(period: StatsPeriod, top: List<Mood>, today: LocalDate): String = when {
    top.isEmpty() -> stringResource(Res.string.insight_no_moods)

    top.size > MAX_NAMED_TOP -> stringResource(Res.string.insight_top_even)

    else -> {
        var names = withFace(0, moodName(top.first()))
        top.drop(1).forEachIndexed { index, mood ->
            names = stringResource(Res.string.insight_mood_join, names, withFace(index + 1, moodName(mood)))
        }
        stringResource(summaryResource(period, today), names)
    }
}

private const val MAX_NAMED_TOP = 2
private const val FACE_START = '\uE002'
private const val FACE_END = '\uE003'
private const val NAME_END = '\uE004'

/** 여는 괄호, 얼굴 번호, 기분 이름, 이름에 붙은 조사나 문장 부호 */
private val MOOD_PIECE = Regex("(\\p{Ps}?)$FACE_START(\\d+)$FACE_END([^$NAME_END]*)$NAME_END([^\\s$FACE_START]*)")

/** 문장에서 줄이 갈리면 안 되는 기분 하나 */
private class MoodPiece(match: MatchResult) {
    val range = match.range
    val open = match.groupValues[1]
    val mood = match.groupValues[2].toInt()
    val name = match.groupValues[3] + match.groupValues[4]
}

/** 리소스 자리에 넣을 기분 이름 앞에 얼굴 자리 표시. 어순이 달라도 얼굴이 이름에 붙음 */
private fun withFace(index: Int, name: String): String = "$FACE_START$index$FACE_END$name$NAME_END"

/**
 * 기분 이름 앞에 글줄 높이만 한 얼굴을 그리는 문장
 * iOS는 글줄 안 그림의 앞뒤를 늘 줄바꿈 자리로 봐서, 얼굴과 이름을 그림 자리 하나에 함께 그림
 */
@Composable
private fun MoodSentence(text: String, moods: List<Mood>, style: TextStyle) = BoxWithConstraints {
    val pieces = remember(text) { MOOD_PIECE.findAll(text).map(::MoodPiece).toList() }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val face = with(density) { style.lineHeight.toDp() } * FACE_SCALE
    val gap = with(density) { style.lineHeight.toDp() } * FACE_GAP
    val inline = pieces.mapIndexed { index, piece ->
        val words = measurer.measure(piece.name, style, softWrap = false)
        val width = with(density) {
            val opening = if (piece.open.isEmpty()) 0 else measurer.measure(piece.open, style).size.width
            minOf((opening + words.size.width).toDp() + face + gap, maxWidth)
        }
        // 그림 자리의 바닥을 글 기준선에 맞춰 어느 글꼴에서도 앞뒤 글과 나란함
        val placeholder = with(density) {
            Placeholder(width.toSp(), words.firstBaseline.toSp(), PlaceholderVerticalAlign.AboveBaseline)
        }
        pieceId(index) to InlineTextContent(placeholder) {
            Row(
                Modifier.wrapContentHeight(Alignment.Top, unbounded = true).clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (piece.open.isNotEmpty()) BasicText(piece.open, style = style)
                MoodFace(moods[piece.mood], face, contentDescription = null)
                Spacer(Modifier.width(gap))
                // 글자를 아주 키워 한 줄보다 길어지면 줄여서 담음
                BasicText(piece.name, style = style, autoSize = shrinkToFit(style), maxLines = 1)
            }
        }
    }.toMap()
    BasicText(
        buildAnnotatedString {
            var end = 0
            pieces.forEachIndexed { index, piece ->
                append(text.substring(end, piece.range.first))
                appendInlineContent(pieceId(index), piece.open + piece.name)
                end = piece.range.last + 1
            }
            append(text.substring(end))
        },
        style = style,
        inlineContent = inline
    )
}

private fun pieceId(index: Int) = "mood-$index"

/** 얼굴은 글줄 높이의 0.86배(20/28 글자에서 24), 뒤 글자와 사이는 그 0.14배 */
private const val FACE_SCALE = 0.86f
private const val FACE_GAP = 0.14f

private fun summaryResource(period: StatsPeriod, today: LocalDate): StringResource = when {
    period == StatsPeriod.All -> Res.string.insight_top_all
    period.next(today) != null -> Res.string.insight_top_past
    period is StatsPeriod.Week -> Res.string.insight_top_week
    period is StatsPeriod.Month -> Res.string.insight_top_month
    else -> Res.string.insight_top_year
}

@Composable
private fun countLine(counts: MoodCounts): String {
    val entries = pluralStringResource(Res.plurals.insight_entry_count, counts.total, counts.total.grouped())
    if (counts.noMood == 0) return entries
    return stringResource(
        Res.string.insight_summary_counts,
        entries,
        pluralStringResource(Res.plurals.insight_no_mood_count, counts.noMood, counts.noMood.grouped())
    )
}

/** 기분 흐름. 칸마다 가장 많은 기분의 얼굴. 색만 있는 띠는 기분이 여러 가지라 읽히지 않음 */
@Composable
private fun MoodFlow(period: StatsPeriod, days: List<DayMood>, dates: DiaryDateFormat, onPeriod: (DateRange) -> Unit) {
    val colors = DiaryTheme.colors
    val title =
        stringResource(
            when (period) {
                is StatsPeriod.Week -> Res.string.insight_flow_week
                is StatsPeriod.Month -> Res.string.insight_flow_month
                is StatsPeriod.Year -> Res.string.insight_flow_year
                StatsPeriod.All -> Res.string.insight_flow_all
            }
        )
    Column {
        SectionTitle(title)
        // 칸 안쪽 위 4까지 합쳐 제목과 얼굴 사이 16
        Spacer(Modifier.height(DiarySpacing.x3))
        // 줄 사이를 얼굴·이름 사이보다 넓혀 이름이 어느 얼굴 것인지 헷갈리지 않게
        Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)) {
            val labelStyle = DiaryTheme.typography.micro.copy(color = colors.textSecondary).limitFontScale()
            val buckets = remember(period, days) { moodBuckets(period, days) }
            val columns = if (period is StatsPeriod.Year || period == StatsPeriod.All) WIDE_COLUMNS else buckets.size
            for (row in buckets.chunked(columns)) {
                Row(Modifier.fillMaxWidth()) {
                    for (bucket in row) {
                        // 일기가 있는 칸을 누르면 그 기간 일기를 찾기로 모아 봄
                        // 칸 얼굴은 기간 요약이라 기분으로 거르지 않고 그때 쓴 일기를 모두 보임
                        val press = remember { MutableInteractionSource() }
                        Column(
                            Modifier
                                .weight(1f)
                                .diaryPress(press, colors.textPrimary, DiaryShapes.r12)
                                .clickable(
                                    enabled = bucket.written,
                                    interactionSource = press,
                                    indication = null,
                                    role = Role.Button
                                ) { onPeriod(bucket.range) }
                                .padding(vertical = FlowCellPadding),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
                        ) {
                            val mood = bucket.mood
                            if (mood != null) {
                                MoodFace(mood, DiaryInsightSize.flowFace, contentDescription = moodName(mood))
                            } else {
                                EmptyMoodSlot(DiaryInsightSize.flowFace)
                            }
                            BasicText(
                                slotLabel(bucket.slot, dates),
                                modifier = Modifier.padding(horizontal = DiarySpacing.x1),
                                autoSize = shrinkToFit(labelStyle),
                                style = labelStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // 해가 적어도 칸 폭은 같게
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * 고른 기분이 없는 칸. 기분을 보는 줄이라 일기를 썼는지는 구분하지 않음
 * 쓴 날은 달력에, 기분 없는 일기 수는 위 요약 줄에 있음
 */
@Composable
private fun EmptyMoodSlot(size: Dp) {
    Box(Modifier.size(size).clip(DiaryShapes.full).background(DiaryTheme.colors.sunken))
}

@Composable
private fun slotLabel(slot: BucketSlot, dates: DiaryDateFormat): String = when (slot) {
    is BucketSlot.Day -> dates.weekdayShort(slot.date)
    is BucketSlot.Week -> stringResource(Res.string.insight_week_number, slot.number)
    is BucketSlot.Month -> dates.monthShort(slot.date)
    is BucketSlot.Year -> dates.year(slot.date)
}

/**
 * 연간 지도: 달마다 한 줄, 하루 한 칸(Daylio Year in Pixels와 같은 꼴)
 * 칸은 정사각형, 달 번호는 칸보다 커 세 달마다. 앞으로 올 날은 비움
 */
@Composable
private fun YearMap(year: Int, pixels: Map<LocalDate, Mood?>, today: LocalDate) {
    val colors = DiaryTheme.colors
    val description = stringResource(Res.string.insight_year_map, year)
    val moodColors = Mood.entries.associateWith { moodColor(it) }
    val labelWidth = DiaryInsightSize.mapLabel * LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.semantics { contentDescription = description }) {
        val cell = (maxWidth - labelWidth - DiaryInsightSize.mapGap * (DAYS_MAX - 1)) / DAYS_MAX
        Column(verticalArrangement = Arrangement.spacedBy(DiaryInsightSize.mapGap)) {
            for (number in 1..MONTHS) {
                Row(Modifier.height(cell), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(labelWidth).wrapContentHeight(unbounded = true)) {
                        if (number % MAP_LABEL_EVERY == 1) {
                            BasicText(
                                number.toString(),
                                style = DiaryTheme.typography.micro.copy(color = colors.textSecondary),
                                maxLines = 1
                            )
                        }
                    }
                    val month = YearMonth(year, number)
                    Canvas(Modifier.weight(1f).height(cell)) {
                        val gap = DiaryInsightSize.mapGap.toPx()
                        // 줄 높이는 화소로 반올림돼 31칸을 더하면 오른쪽 여백을 넘음. 폭에서 나눔
                        val side = (size.width - gap * (DAYS_MAX - 1)) / DAYS_MAX
                        val radius = CornerRadius(DiaryInsightSize.mapRadius.toPx())
                        for (day in 1..month.numberOfDays) {
                            val date = month.onDay(day)
                            val mood = pixels[date]
                            val color =
                                when {
                                    mood != null -> moodColors.getValue(mood)
                                    date > today -> null
                                    else -> colors.sunken
                                }
                            if (color != null) {
                                drawRoundRect(color, Offset((day - 1) * (side + gap), 0f), Size(side, side), radius)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 글이 잘리지 않게 담을 폭. 글자 크기와 고른 글꼴을 따름 */
@Composable
internal fun widestText(texts: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, density, measurer) {
        with(density) { (texts.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0).toDp() }
    }
}

/** 줄마다 세로로 맞는 칸 폭. 이름, 편수, 비율 */
@Immutable
private class MoodBarWidths(val name: Dp, val amount: Dp, val share: Dp) {
    /** 글자가 커 이름 옆에 막대 자리가 모자라면 막대를 아랫줄로 내림. 이름을 자르지 않음 */
    val stacked get() = name > DiarySpacing.x14 * 2
}

@Composable
private fun MoodBar(
    mood: Mood,
    filled: Float,
    name: String,
    amount: String,
    share: String,
    widths: MoodBarWidths,
    onClick: (Mood) -> Unit
) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DiaryInsightSize.barRow)
            // 누름 면이 얼굴·숫자에 붙지 않게 양옆으로 12 내어 그리고, 안쪽을 같은 만큼 들여 내용은 제자리
            .diaryTouchOutset(horizontal = DiarySpacing.x3)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onClick(mood) }
            .padding(horizontal = DiarySpacing.x3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3)
    ) {
        MoodFace(mood, DiaryInsightSize.barFace)
        if (widths.stacked) {
            Column(
                Modifier.weight(1f).padding(vertical = DiarySpacing.x1_5),
                verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
                    MoodBarName(name, Modifier.weight(1f).alignByBaseline())
                    MoodBarAmounts(amount, share, widths, Modifier.alignByBaseline())
                }
                MoodBarFill(mood, filled, Modifier.fillMaxWidth())
            }
        } else {
            MoodBarName(name, Modifier.width(widths.name))
            MoodBarFill(mood, filled, Modifier.weight(1f))
            MoodBarAmounts(amount, share, widths)
        }
    }
}

@Composable
private fun MoodBarName(name: String, modifier: Modifier = Modifier) =
    BasicText(name, modifier, style = DiaryTheme.typography.body.copy(color = DiaryTheme.colors.textPrimary))

/**
 * 트랙 없음. 웃음·슬픔 파스텔은 sunken과 밝기가 거의 같아 끝이 안 보이고,
 * 막대는 가장 많은 기분을 끝으로 재 트랙이 뜻하는 값도 없음
 */
@Composable
private fun MoodBarFill(mood: Mood, filled: Float, modifier: Modifier = Modifier) = Box(modifier.height(DiaryInsightSize.barHeight)) {
    Box(Modifier.fillMaxWidth(filled).fillMaxHeight().clip(DiaryShapes.full).background(moodColor(mood)))
}

/** 크기가 다른 편수와 비율은 글자 밑줄을 맞춤 */
@Composable
private fun MoodBarAmounts(amount: String, share: String, widths: MoodBarWidths, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
        BasicText(
            amount,
            modifier = Modifier.width(widths.amount).alignByBaseline(),
            style = DiaryTheme.typography.bodyStrong.copy(color = colors.textPrimary, textAlign = TextAlign.End),
            maxLines = 1
        )
        BasicText(
            share,
            modifier = Modifier.width(widths.share).alignByBaseline(),
            style = DiaryTheme.typography.caption.copy(color = colors.textSecondary, textAlign = TextAlign.End),
            maxLines = 1
        )
    }
}

private const val MONTHS = 12
internal const val WIDE_COLUMNS = 6
private const val MAP_LABEL_EVERY = 3
private const val DAYS_MAX = 31

/**
 * 안쪽 누르기와 키보드 초점을 막음. 자리만 남긴 숨긴 내용용
 * 누름의 시작만 소비해 안쪽 클릭은 막고 끌기는 그대로 둠. 이동까지 소비하면 화면 스크롤이 멈춤
 */
private fun Modifier.blockTouches(): Modifier = focusProperties { onEnter = { cancelFocusChange() } }
    .focusGroup()
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.changedToDownIgnoreConsumed()) it.consume() }
            }
        }
    }
