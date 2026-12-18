package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryDateSlot
import org.sjhstudio.diary.core.designsystem.component.DiaryDateSlots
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
    DiaryBottomSheet(onDismiss = onDismiss, modifier = modifier, title = title) {
        DiaryRangePicker(initial, today, onDone = onDone)
    }
}

/** 검색에서는 기간 목록과 같은 시트 안에서 날짜를 고른다. */
@Composable
fun DiaryRangePicker(initial: DateRange?, today: LocalDate, onDone: (DateRange) -> Unit, modifier: Modifier = Modifier) {
    // 회전·다크 전환 뒤에도 고르던 날짜가 남게
    var month by rememberSaveable(stateSaver = MonthSaver) { mutableStateOf((initial?.end ?: today).yearMonth) }
    var start by rememberSaveable(stateSaver = OptionalDaySaver) { mutableStateOf(initial?.start) }
    var end by rememberSaveable(stateSaver = OptionalDaySaver) { mutableStateOf(initial?.end) }
    var active by rememberSaveable { mutableStateOf<DiaryDateSlot?>(if (initial == null) DiaryDateSlot.Start else null) }
    val dates = rememberDiaryDateFormat()
    val label: (LocalDate) -> String = { if (it.year == today.year) dates.monthDay(it) else dates.fullDate(it) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
        DiaryDateSlots(
            startLabel = stringResource(Res.string.range_start),
            start = start?.let(label),
            endLabel = stringResource(Res.string.range_end),
            end = end?.let(label),
            placeholder = stringResource(Res.string.range_pick),
            active = active,
            onStart = { active = DiaryDateSlot.Start },
            onEnd = { active = DiaryDateSlot.End }.takeIf { start != null }
        )
        DiaryMonthPicker(month, onChange = { month = it }) { shown ->
            DiaryMonthDays(
                month = shown,
                isPicked = { it == start || it == end },
                range = start?.let { from -> end?.let { to -> DateRange(from, to) } },
                onPick = { day ->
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
            )
        }
        val from = start
        DiaryButton(
            stringResource(Res.string.range_done),
            { if (from != null) onDone(DateRange(from, end ?: from)) },
            Modifier.fillMaxWidth().padding(top = DiarySpacing.x3),
            size = DiaryButtonSize.XLarge,
            enabled = from != null
        )
    }
}
