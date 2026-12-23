package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryDateSlot
import org.sjhstudio.diary.core.designsystem.component.DiaryDateSlots
import org.sjhstudio.diary.core.designsystem.component.DiarySheetButton
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.range_done
import org.sjhstudio.diary.core.ui.resources.range_end
import org.sjhstudio.diary.core.ui.resources.range_pick
import org.sjhstudio.diary.core.ui.resources.range_start

/**
 * 기간 직접 선택 시트. 검색과 내보내기가 같이 씀
 * 시작일과 종료일을 차례로 누름. 달력 위 두 칸이 다음에 누를 날을 알려 줌
 * 종료일을 시작일보다 앞에 누르면 둘을 바꿈. 둘 다 고른 뒤 다른 날을 누르면 그날로 새로 시작
 * 시작일만 고르고 [완료]를 누르면 그날 하루
 */
@Composable
fun DiaryRangeSheet(
    title: String,
    initial: DateRange?,
    today: LocalDate,
    onDone: (DateRange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = rememberDiaryRangeDraft(initial, today)
    DiaryBottomSheet(onDismiss = onDismiss, modifier = modifier, title = title, actions = { DiaryRangeDone(draft, onDone) }) {
        DiaryRangePicker(draft, today)
    }
}

/** 고르고 있는 기간. 달력([DiaryRangePicker])은 스크롤하고 [완료][DiaryRangeDone]는 시트 아래에 남아 둘이 함께 씀 */
@Stable
class DiaryRangeDraft internal constructor(
    month: MutableState<YearMonth>,
    start: MutableState<LocalDate?>,
    end: MutableState<LocalDate?>,
    active: MutableState<DiaryDateSlot?>
) {
    internal var month by month
    internal var start by start
        private set
    internal var end by end
        private set
    internal var active by active

    fun pick(day: LocalDate) {
        val first = start
        when {
            // 시작일을 고르는 중이거나, 둘 다 고른 뒤 다시 누르면 그날로 새로 시작
            first == null || active != DiaryDateSlot.End -> {
                start = day
                end = end?.takeIf { active == DiaryDateSlot.Start && it >= day }
                active = if (end == null) DiaryDateSlot.End else null
            }

            day < first -> {
                start = day
                end = first
                active = null
            }

            else -> {
                end = day
                active = null
            }
        }
    }
}

/** 회전·다크 전환 뒤에도 고르던 날짜가 남음 */
@Composable
fun rememberDiaryRangeDraft(initial: DateRange?, today: LocalDate): DiaryRangeDraft {
    val month = rememberSaveable(stateSaver = MonthSaver) { mutableStateOf((initial?.end ?: today).yearMonth) }
    val start = rememberSaveable(stateSaver = OptionalDaySaver) { mutableStateOf(initial?.start) }
    val end = rememberSaveable(stateSaver = OptionalDaySaver) { mutableStateOf(initial?.end) }
    val active = rememberSaveable { mutableStateOf(if (initial == null) DiaryDateSlot.Start else null) }
    return remember(month, start, end, active) { DiaryRangeDraft(month, start, end, active) }
}

/** 검색에서는 기간 목록과 같은 시트 안에서 날짜를 고른다. */
@Composable
fun DiaryRangePicker(draft: DiaryRangeDraft, today: LocalDate, modifier: Modifier = Modifier) {
    val dates = rememberDiaryDateFormat()
    val label: (LocalDate) -> String = { if (it.year == today.year) dates.monthDay(it) else dates.fullDate(it) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
        DiaryDateSlots(
            startLabel = stringResource(Res.string.range_start),
            start = draft.start?.let(label),
            endLabel = stringResource(Res.string.range_end),
            end = draft.end?.let(label),
            placeholder = stringResource(Res.string.range_pick),
            active = draft.active,
            onStart = { draft.active = DiaryDateSlot.Start },
            onEnd = { draft.active = DiaryDateSlot.End }.takeIf { draft.start != null }
        )
        DiaryMonthPicker(draft.month, onChange = { draft.month = it }) { shown ->
            DiaryMonthDays(
                month = shown,
                isPicked = { it == draft.start || it == draft.end },
                range = draft.start?.let { from -> draft.end?.let { to -> DateRange(from, to) } },
                onPick = draft::pick
            )
        }
    }
}

/** 기간 고르기의 [완료]. 시작일을 고르기 전에는 누를 수 없음 */
@Composable
fun DiaryRangeDone(draft: DiaryRangeDraft, onDone: (DateRange) -> Unit, modifier: Modifier = Modifier) {
    val from = draft.start
    DiarySheetButton(
        stringResource(Res.string.range_done),
        { if (from != null) onDone(DateRange(from, draft.end ?: from)) },
        modifier,
        enabled = from != null
    )
}
