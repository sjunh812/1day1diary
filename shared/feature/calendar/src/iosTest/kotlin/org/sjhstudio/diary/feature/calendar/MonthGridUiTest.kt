package org.sjhstudio.diary.feature.calendar

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.onDay
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.calendar.resources.Res
import org.sjhstudio.diary.feature.calendar.resources.calendar_today

/** 달력 앞뒤 달 날짜: 넘길 수 있는 달이면 눌러 고르고, 첫 달 앞과 마지막 달 뒤는 누르지 않음 */
@OptIn(ExperimentalTestApi::class)
class MonthGridUiTest {
    private val october = YearMonth(2026, 10)
    private val before = LocalDate(2026, 9, 28)
    private val after = LocalDate(2026, 11, 1)

    @Test
    fun earlier_month_day_is_picked_and_later_month_day_is_not_clickable() = runComposeUiTest {
        val picked = mutableListOf<LocalDate>()
        lateinit var dates: DiaryDateFormat
        setContent {
            DiaryTheme(darkTheme = false) {
                dates = rememberDiaryDateFormat()
                CalendarPanel(
                    shown = october,
                    pager = rememberPagerState(initialPage = october.pageIndex()) { october.pageIndex() + 1 },
                    twoPane = false,
                    today = LocalDate(2026, 10, 31),
                    selected = null,
                    lastMonth = october,
                    showToday = false,
                    dates = dates,
                    moods = { MutableStateFlow(emptyMap()) },
                    onSelect = { picked += it },
                    onToday = {},
                    onPick = {},
                    onMove = {}
                )
            }
        }

        // 미리 그린 9월 쪽의 같은 날은 화면 읽기에서 빠져 하나만 남음
        waitForIdle()
        onNode(hasContentDescription(dates.dayWithWeekday(before))).performClick()
        waitForIdle()
        assertEquals(listOf(before), picked)

        onNode(hasContentDescription(dates.dayWithWeekday(after)) and !SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .assertExists()
    }

    @Test
    fun days_before_the_first_month_are_not_clickable() = runComposeUiTest {
        val first = monthOfPage(0)
        val before = first.onDay(1).minus(1, DateTimeUnit.DAY)
        lateinit var dates: DiaryDateFormat
        setContent {
            DiaryTheme(darkTheme = false) {
                dates = rememberDiaryDateFormat()
                CalendarPanel(
                    shown = first,
                    pager = rememberPagerState { 1 },
                    twoPane = false,
                    today = LocalDate(2026, 10, 31),
                    selected = null,
                    lastMonth = YearMonth(2026, 10),
                    showToday = true,
                    dates = dates,
                    moods = { MutableStateFlow(emptyMap()) },
                    onSelect = {},
                    onToday = {},
                    onPick = {},
                    onMove = {}
                )
            }
        }

        onNode(hasContentDescription(dates.dayWithWeekday(before)) and !SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .assertExists()
    }

    /** 색으로만 보이던 오늘을 화면 읽기로도 알 수 있음 */
    @Test
    fun today_is_read_aloud() = runComposeUiTest {
        val today = LocalDate(2026, 10, 31)
        lateinit var dates: DiaryDateFormat
        var name = ""
        setContent {
            name = stringResource(Res.string.calendar_today)
            DiaryTheme(darkTheme = false) {
                dates = rememberDiaryDateFormat()
                CalendarPanel(
                    shown = october,
                    pager = rememberPagerState(initialPage = october.pageIndex()) { october.pageIndex() + 1 },
                    twoPane = false,
                    today = today,
                    selected = null,
                    lastMonth = october,
                    showToday = false,
                    dates = dates,
                    moods = { MutableStateFlow(emptyMap()) },
                    onSelect = {},
                    onToday = {},
                    onPick = {},
                    onMove = {}
                )
            }
        }

        onNode(hasContentDescription("${dates.dayWithWeekday(today)}, $name")).assertExists()
        onNode(hasContentDescription(dates.dayWithWeekday(LocalDate(2026, 10, 30)))).assertExists()
    }
}
