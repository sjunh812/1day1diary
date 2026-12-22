package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryCellPress
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiaryMonthWheel
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.ui_next_month
import org.sjhstudio.diary.core.ui.resources.ui_previous_month

/**
 * 시트 안의 달력
 * 날짜 칸을 좌우로 밀거나 화살표로 한 달씩 넘기고, 연월 제목을 누르면 날짜 칸 자리에 연·월 휠이 나와 먼 달로 바로 감
 * 제목을 다시 누르면 고른 달의 날짜 칸으로 돌아옴
 * [days]는 그 달의 날짜 칸. [first]~[last] 밖으로는 넘기지 않고 끝 쪽 화살표를 흐리게
 */
@Composable
fun DiaryMonthPicker(
    initial: YearMonth,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    first: YearMonth = DiaryFirstMonth,
    last: YearMonth = diaryLastMonth(currentDate()),
    days: @Composable (YearMonth) -> Unit
) {
    val state = rememberDiaryMonthPicker(initial, onChange, first, last)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
        DiaryMonthHeader(state)
        DiaryMonthBody(state, days = days)
    }
}

/** 작성과 주 선택에서는 연월을 닫기 버튼 옆에 고정 */
@Stable
class DiaryMonthPickerState internal constructor(
    internal val pager: PagerState,
    internal val first: YearMonth,
    internal val last: YearMonth,
    wheel: MutableState<Boolean>,
    internal val change: (YearMonth) -> Unit
) {
    internal val shown: YearMonth get() = first.shifted(pager.targetPage)
    var choosingMonth by wheel
}

@Composable
fun rememberDiaryMonthPicker(
    initial: YearMonth,
    onChange: (YearMonth) -> Unit,
    first: YearMonth = DiaryFirstMonth,
    last: YearMonth = diaryLastMonth(currentDate())
): DiaryMonthPickerState {
    val pager = rememberPagerState(initialPage = first.monthsUntil(initial)) { first.monthsUntil(last) + 1 }
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(pager, first) { snapshotFlow { pager.settledPage }.collect { change(first.shifted(it)) } }
    val wheel = rememberSaveable { mutableStateOf(false) }
    return remember(pager, first, last, wheel) { DiaryMonthPickerState(pager, first, last, wheel) { change(it) } }
}

@Composable
fun DiaryMonthHeader(
    state: DiaryMonthPickerState,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = DiaryTheme.typography.headline,
    onToggle: () -> Unit = { state.choosingMonth = !state.choosingMonth }
) {
    val dates = rememberDiaryDateFormat()
    val scope = rememberCoroutineScope()
    val shown = state.shown
    fun step(by: Int) {
        scope.launch { state.pager.animateScrollToPage(state.pager.targetPage + by) }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MonthTitle(dates.yearMonthCompact(shown.onDay(1)), state.choosingMonth, titleStyle, onToggle, Modifier.weight(1f))
        if (!state.choosingMonth) {
            PeriodArrow(DiaryIcons.ChevronLeft, stringResource(Res.string.ui_previous_month), shown > state.first) { step(-1) }
            PeriodArrow(DiaryIcons.ChevronRight, stringResource(Res.string.ui_next_month), shown < state.last) { step(1) }
        }
    }
}

@Composable
fun DiaryMonthBody(state: DiaryMonthPickerState, modifier: Modifier = Modifier, days: @Composable (YearMonth) -> Unit) {
    if (state.choosingMonth) {
        val dates = rememberDiaryDateFormat()
        DiaryMonthWheel(
            modifier = modifier,
            year = state.shown.year,
            month = state.shown.month.number,
            years = state.first.year..state.last.year,
            yearLabel = { dates.year(LocalDate(it, 1, 1)) },
            monthLabel = { dates.month(LocalDate(2026, it, 1)) },
            onChange = { year, number ->
                val picked = YearMonth(year, number).coerceIn(state.first, state.last)
                state.pager.requestScrollToPage(state.first.monthsUntil(picked))
                state.change(picked)
            }
        )
    } else {
        HorizontalPager(state.pager, modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { page -> days(state.first.shifted(page)) }
    }
}

private fun YearMonth.monthsUntil(other: YearMonth): Int = (other.year - year) * MONTHS + (other.month.number - month.number)

@Composable
internal fun MonthTitle(text: String, open: Boolean, style: TextStyle, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier
                // 글자는 본문과 맞추고 눌림 영역만 양옆으로 넓힘
                .layout { measurable, constraints ->
                    val side = DiarySpacing.x2.roundToPx()
                    val placeable = measurable.measure(constraints.offset(horizontal = side * 2))
                    layout(placeable.width - side * 2, placeable.height) { placeable.placeRelative(-side, 0) }
                }
                .heightIn(min = DiarySpacing.minTouchTarget)
                .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .padding(DiarySpacing.x2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
        ) {
            // 펼침 화살표 자리를 남기고 한 줄로 줄임. 두 줄이 되면 달을 넘길 때 시트 높이가 바뀜
            val fitted = style.copy(color = colors.textPrimary).limitFontScale()
            BasicText(
                text,
                modifier = Modifier.weight(1f, fill = false),
                style = fitted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = shrinkToFit(fitted, TITLE_MIN_SCALE)
            )
            DiaryIcon(
                DiaryIcons.ChevronDown,
                contentDescription = null,
                tint = colors.textSecondary,
                size = DiaryIconSize.i16,
                modifier = Modifier.rotate(if (open) HALF_TURN else 0f)
            )
        }
    }
}

private fun YearMonth.shifted(by: Int): YearMonth {
    val total = year * MONTHS + (month.number - 1) + by
    return YearMonth(total.floorDiv(MONTHS), total.mod(MONTHS) + 1)
}

@Composable
internal fun PeriodArrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(DiarySpacing.minTouchTarget)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.full)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        DiaryIcon(
            icon,
            contentDescription = label,
            tint = if (enabled) colors.textPrimary else colors.placeholder,
            size = DiaryIconSize.i20
        )
    }
}

/**
 * 날짜 고르기 칸
 * 주는 일요일에 시작하고 앞뒤 달의 날도 흐리게 보임
 * 맨 위에 요일 머리글. 없으면 첫 칸이 일요일인지 월요일인지 알 수 없음(달력 탭과 같은 꼴)
 * 어느 달이든 6주를 그려 달을 넘길 때 시트 높이가 한 줄씩 늘었다 줄지 않음(Material 3 날짜 고르기와 같음)
 * [range]는 시작일과 종료일을 모두 고른 기간, [enabled]가 false인 날은 흐리게 두고 누를 수 없음
 * [isPickedWeek]는 주의 첫날(일요일)을 받아 그 줄 전체를 칠함
 */
@Composable
fun DiaryMonthDays(
    month: YearMonth,
    isPicked: (LocalDate) -> Boolean,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    range: DateRange? = null,
    enabled: (LocalDate) -> Boolean = { true },
    isPickedWeek: (LocalDate) -> Boolean = { false }
) {
    val dates = rememberDiaryDateFormat()
    val first = month.onDay(1)
    val start = first.minus(DatePeriod(days = (first.dayOfWeek.ordinal + 1) % DAYS_IN_WEEK))
    Column(modifier.fillMaxWidth()) {
        DiaryWeekdayRow(Modifier.padding(bottom = DiarySpacing.x1))
        var day = start
        repeat(WEEKS_SHOWN) {
            val week = isPickedWeek(day)
            val tint = DiaryTheme.colors.selected
            val row = when {
                week -> Modifier.background(tint, DiaryShapes.full)
                range != null -> Modifier.rangeBand(day, range, tint)
                else -> Modifier
            }
            Row(Modifier.fillMaxWidth().then(row)) {
                repeat(DAYS_IN_WEEK) {
                    val current = day
                    DayCell(
                        current,
                        name = dates.dayWithWeekday(current),
                        selected = isPicked(current),
                        between = week || (range != null && current >= range.start && current <= range.end),
                        inMonth = current.month == first.month,
                        enabled = enabled(current),
                        onClick = { onPick(current) },
                        modifier = Modifier.weight(1f)
                    )
                    day = day.plus(DatePeriod(days = 1))
                }
            }
        }
    }
}

// 한 주에 걸친 기간을 한 줄로 이음. 시작일과 종료일의 원은 그 위에 그림
private fun Modifier.rangeBand(sunday: LocalDate, range: DateRange, color: Color): Modifier {
    val start = sunday.daysUntil(range.start).coerceAtLeast(0)
    val end = sunday.daysUntil(range.end).coerceAtMost(DAYS_IN_WEEK - 1)
    if (start > end) return this
    return drawBehind {
        val cell = size.width / DAYS_IN_WEEK
        val height = DiaryWriteSize.dayCell.toPx()
        val inset = (cell - height).coerceAtLeast(0f) / 2
        drawRoundRect(
            color,
            topLeft = Offset(start * cell + inset, (size.height - height) / 2),
            size = Size((end - start + 1) * cell - inset * 2, height),
            cornerRadius = CornerRadius(height / 2)
        )
    }
}

/** 한 달이 걸칠 수 있는 가장 많은 주 */
private const val WEEKS_SHOWN = 6

@Composable
private fun DayCell(
    date: LocalDate,
    name: String,
    selected: Boolean,
    between: Boolean,
    inMonth: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DiaryTheme.colors
    val color =
        when {
            selected -> colors.onAccent

            !enabled -> colors.placeholder

            // 기간 안의 날은 selected 바탕이라 주말 색의 대비가 모자람
            between -> colors.textPrimary

            !inMonth -> colors.placeholder

            date.dayOfWeek == DayOfWeek.SUNDAY -> colors.danger

            date.dayOfWeek == DayOfWeek.SATURDAY -> colors.ink.blue

            else -> colors.textPrimary
        }
    val highlight = if (selected) Modifier.background(colors.accent, DiaryShapes.full) else Modifier
    val ink = rememberUpdatedState(if (selected) colors.onAccent else colors.textPrimary)
    val press = remember { DiaryCellPress({ ink.value }, DiaryShapes.full, diameter = DiaryWriteSize.dayCell) }
    // 누르는 곳은 칸 전체, 선택과 누름 효과는 안쪽 원에만 표시
    Box(
        modifier
            .height(DiarySpacing.minTouchTarget)
            .selectable(
                selected = selected || between,
                enabled = enabled,
                interactionSource = null,
                indication = press,
                role = Role.Button,
                onClick = onClick
            )
            .wrapContentSize()
            .size(DiaryWriteSize.dayCell)
            .then(highlight),
        contentAlignment = Alignment.Center
    ) {
        // 숫자만 읽으면 앞뒤 달 날과 헷갈려 달과 요일까지 읽음
        val style = DiaryTheme.typography.body.copy(color = color)
        BasicText(
            date.day.toString(),
            Modifier.clearAndSetSemantics { contentDescription = name },
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(style)
        )
    }
}

private const val DAYS_IN_WEEK = 7
private const val MONTHS = 12
private const val HALF_TURN = 180f

/** 폭 320에서도 몇 월인지 잘리지 않음. 가장 큰 글자를 반으로 줄여도 13sp */
private const val TITLE_MIN_SCALE = 0.5f
