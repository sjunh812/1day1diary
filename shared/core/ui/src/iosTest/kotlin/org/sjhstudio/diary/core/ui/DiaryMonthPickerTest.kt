package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.currentDate

private val DAYS_HEIGHT = 240.dp
private const val TAP_GAP_MS = 60L

@OptIn(ExperimentalTestApi::class)
class DiaryMonthPickerTest {
    @Test
    fun month_button_extends_into_the_start_padding() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryMonthHeader(rememberDiaryMonthPicker(YearMonth(2026, 7), {}), Modifier.padding(horizontal = 24.dp))
            }
        }
        val button = onAllNodes(hasClickAction())[0].getBoundsInRoot()
        assertEquals(16.dp, button.left)
        assertEquals(48.dp, button.bottom - button.top)
    }

    /** 고른 날은 색뿐 아니라 화면 읽기로도 알고, 앞뒤 달의 같은 숫자와 헷갈리지 않게 날짜를 다 읽음 */
    @Test
    fun a_picked_day_reads_its_full_date_and_is_selected() = runComposeUiTest {
        val picked = LocalDate(2026, 7, 1)
        lateinit var dates: DiaryDateFormat
        setContent {
            dates = rememberDiaryDateFormat()
            DiaryTheme(darkTheme = false) { DiaryMonthDays(YearMonth(2026, 7), isPicked = { it == picked }, onPick = {}) }
        }

        onNodeWithContentDescription(dates.dayWithWeekday(picked)).assertIsSelected()
        onNodeWithContentDescription(dates.dayWithWeekday(LocalDate(2026, 8, 1))).assertIsNotSelected()
    }

    @Test
    fun title_swaps_the_days_for_the_wheel_and_back() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) { DiaryMonthPicker(YearMonth(2026, 7), {}) { BasicText("days") } }
        }
        onNodeWithText("days").assertExists()
        onAllNodes(hasClickAction()).assertCountEquals(3)

        // 첫 번째 버튼이 연월 제목
        onAllNodes(hasClickAction())[0].performClick()
        onAllNodesWithText("days").assertCountEquals(0)
        onAllNodes(hasClickAction()).assertCountEquals(1)

        onAllNodes(hasClickAction())[0].performClick()
        onNodeWithText("days").assertExists()
    }

    @Test
    fun swiping_the_days_moves_one_month_and_stops_at_the_last() = runComposeUiTest {
        var month by mutableStateOf(YearMonth(2026, 7))
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryMonthPicker(month, { month = it }, last = YearMonth(2026, 8)) {
                    BasicText("days ${it.month.number}", Modifier.fillMaxWidth().height(DAYS_HEIGHT))
                }
            }
        }
        onRoot().performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(YearMonth(2026, 8), month)
        // 끝 달에서는 더 넘어가지 않음
        onRoot().performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(YearMonth(2026, 8), month)
        onRoot().performTouchInput { swipeRight() }
        waitForIdle()
        assertEquals(YearMonth(2026, 7), month)
    }

    /** 연 휠도 화살표·밀기와 같은 끝까지 감. 올해에서 막혀 내년으로 못 가던 문제 */
    @Test
    fun the_year_wheel_reaches_next_year() = runComposeUiTest {
        val thisYear = currentDate().year
        var month by mutableStateOf(YearMonth(thisYear, 12))
        setContent {
            DiaryTheme(darkTheme = false) { DiaryMonthPicker(month, { month = it }) { BasicText("days") } }
        }
        onAllNodes(hasClickAction())[0].performClick()

        // 기기 언어와 상관없이 올해를 보이는 열이 연 휠, 동작은 [이전, 다음] 순서
        val yearColumn =
            onNode(
                SemanticsMatcher("year column") {
                    it.config.getOrNull(SemanticsProperties.StateDescription)?.contains("$thisYear") ==
                        true
                }
            )
        val next = yearColumn.fetchSemanticsNode().config[SemanticsActions.CustomActions][1]
        runOnIdle { next.action() }
        waitForIdle()

        assertEquals(YearMonth(thisYear + 1, 12), month)
    }

    /** 화살표를 빠르게 연타하면 누른 만큼 넘어감. 넘기던 중 멈춘 달로 되돌아가 깜빡이던 문제 */
    @Test
    fun rapid_arrow_taps_add_up() = runComposeUiTest {
        var month by mutableStateOf(YearMonth(2026, 3))
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryMonthPicker(month, { month = it }, last = YearMonth(2026, 12)) {
                    BasicText("days ${it.month.number}", Modifier.fillMaxWidth().height(DAYS_HEIGHT))
                }
            }
        }
        val next = onAllNodes(hasClickAction())[2]
        mainClock.autoAdvance = false
        repeat(3) {
            next.performClick()
            mainClock.advanceTimeBy(TAP_GAP_MS)
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(YearMonth(2026, 6), month)
    }
}
