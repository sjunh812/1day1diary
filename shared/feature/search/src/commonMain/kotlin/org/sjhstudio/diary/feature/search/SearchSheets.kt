package org.sjhstudio.diary.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiarySheetChoiceRow
import org.sjhstudio.diary.core.designsystem.component.DiarySheetChoices
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.ui.DiaryMoodGrid
import org.sjhstudio.diary.core.ui.DiaryWeatherGrid
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.search.resources.Res
import org.sjhstudio.diary.feature.search.resources.search_chip_mood
import org.sjhstudio.diary.feature.search.resources.search_chip_period
import org.sjhstudio.diary.feature.search.resources.search_chip_weather
import org.sjhstudio.diary.feature.search.resources.search_clear_filter
import org.sjhstudio.diary.feature.search.resources.search_done
import org.sjhstudio.diary.feature.search.resources.search_period_custom
import org.sjhstudio.diary.feature.search.resources.search_period_month
import org.sjhstudio.diary.feature.search.resources.search_period_range
import org.sjhstudio.diary.feature.search.resources.search_period_week
import org.sjhstudio.diary.feature.search.resources.search_period_year
import org.sjhstudio.diary.feature.search.resources.search_pick_many

@Composable
internal fun periodLabel(period: SearchPeriod): String = stringResource(
    when (period) {
        SearchPeriod.Week -> Res.string.search_period_week
        SearchPeriod.Month -> Res.string.search_period_month
        SearchPeriod.Year -> Res.string.search_period_year
        SearchPeriod.Custom -> Res.string.search_period_custom
    }
)

/**
 * 여러 개를 고를 수 있음. 시트에서 고른 것은 [완료]를 눌러야 결과에 씀
 * 결과가 시트에 가려 바로 바꿔도 안 보이고, 모바일 필터는 다 고른 뒤 한 번에 적용하는 편이 나음(NN/g)
 * 내려서 닫으면 고르기 전으로
 */
@Composable
internal fun MoodSheet(selected: Set<Mood>, onApply: (Set<Mood>) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable(stateSaver = enumSetSaver { Mood.valueOf(it) }) { mutableStateOf(selected) }
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.search_chip_mood),
        description = stringResource(Res.string.search_pick_many)
    ) {
        DiaryMoodGrid({ it in draft }, { draft = if (it in draft) draft - it else draft + it })
        SheetButtons({ draft = emptySet() }) {
            onApply(draft)
            onDismiss()
        }
    }
}

@Composable
internal fun WeatherSheet(selected: Set<Weather>, onApply: (Set<Weather>) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable(stateSaver = enumSetSaver { Weather.valueOf(it) }) { mutableStateOf(selected) }
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.search_chip_weather),
        description = stringResource(Res.string.search_pick_many)
    ) {
        DiaryWeatherGrid({ it in draft }, { draft = if (it in draft) draft - it else draft + it })
        SheetButtons({ draft = emptySet() }) {
            onApply(draft)
            onDismiss()
        }
    }
}

/** 화면을 돌려도 시트에서 고르던 것이 남게 이름 목록으로 저장 */
private fun <T : Enum<T>> enumSetSaver(restore: (String) -> T): Saver<Set<T>, Any> =
    listSaver({ set -> set.map { it.name } }, { names -> names.map(restore).toSet() })

@Composable
private fun SheetButtons(onClear: () -> Unit, onDone: () -> Unit) {
    DiaryButtonPair(
        stringResource(Res.string.search_clear_filter),
        onClear,
        stringResource(Res.string.search_done),
        onDone,
        size = DiaryButtonSize.XLarge
    )
}

/**
 * 직접 선택한 기간을 짧게
 * 올해 안이면 "11월 1일 ~ 11월 7일", 다른 해가 끼면 연도까지, 하루면 그날만
 */
@Composable
internal fun rangeLabel(range: DateRange, today: LocalDate): String {
    val dates = rememberDiaryDateFormat()
    val thisYear = range.start.year == today.year && range.end.year == today.year
    val format: (LocalDate) -> String = if (thisYear) dates::monthDay else dates::fullDate
    if (range.start == range.end) return format(range.start)
    return stringResource(Res.string.search_period_range, format(range.start), format(range.end))
}

@Composable
internal fun PeriodSheet(
    selected: SearchPeriod?,
    customRange: String?,
    onPick: (SearchPeriod?) -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    DiaryBottomSheet(onDismiss = onDismiss, title = stringResource(Res.string.search_chip_period)) {
        DiarySheetChoices {
            for (period in SearchPeriod.entries) {
                val isCustom = period == SearchPeriod.Custom
                // 직접 선택한 기간은 줄 아래에 짧게 보여 시트를 열면 무엇을 골랐는지 바로 알게
                val description = if (isCustom && period == selected) customRange else null
                DiarySheetChoiceRow(periodLabel(period), period == selected, onClick = {
                    when {
                        isCustom -> onCustom()
                        period == selected -> onPick(null)
                        else -> onPick(period)
                    }
                }, description = description)
            }
        }
    }
}
