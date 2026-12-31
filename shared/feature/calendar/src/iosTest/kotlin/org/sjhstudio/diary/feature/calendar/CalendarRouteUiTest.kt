package org.sjhstudio.diary.feature.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.fakeEntryRow
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.calendar.resources.Res
import org.sjhstudio.diary.feature.calendar.resources.calendar_month_sheet_title
import org.sjhstudio.diary.feature.calendar.resources.calendar_today

private object NoCalendarFonts : FontInstaller {
    override fun installedPath(id: String): String? = null

    override fun install(id: String) = emptyFlow<FontInstallState>()
}

/** 달력 화면. 넓은 화면의 그날 일기는 옆 칸에서 따로 스크롤 */
@OptIn(ExperimentalTestApi::class)
class CalendarRouteUiTest {
    private lateinit var model: CalendarViewModel
    private var today = ""
    private var monthTitle = ""
    private var monthSheet = ""
    private var opensToday by mutableStateOf(false)

    @AfterTest
    fun tearDown() = stopKoin()

    private fun label(day: LocalDate, index: Int) = "${day.day}일-$index-끝"

    private fun ComposeUiTest.waitShown(text: String) = waitUntil(timeoutMillis = TIMEOUT) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.showCalendar(twoPane: Boolean, onShownToday: () -> Unit = {}) {
        val rows = listOf(FIRST, SECOND).flatMap { day -> List(ROWS) { fakeEntryRow("${day.day}-$it", day, label(day, it)) } }
        startKoin {
            modules(
                module {
                    viewModel {
                        CalendarViewModel(
                            FakeEntryRepository(rows = rows),
                            FakeSettingsRepository(),
                            NoCalendarFonts,
                            today = { SECOND },
                            saved = SavedStateHandle()
                        ).also { model = it }
                    }
                }
            )
        }
        setContent {
            DiaryTheme(darkTheme = false) {
                today = stringResource(Res.string.calendar_today)
                monthTitle = rememberDiaryDateFormat().yearMonth(SECOND)
                monthSheet = stringResource(Res.string.calendar_month_sheet_title)
                Box(Modifier.requiredSize(if (twoPane) 1000.dp else 390.dp, HEIGHT)) {
                    CalendarRoute(twoPane, {}, {}, {}, {}, {}, toToday = opensToday, onShownToday = onShownToday)
                }
            }
        }
        waitShown(label(SECOND, 0))
    }

    @Test
    fun the_today_button_brings_back_today_on_a_phone() = backToToday(twoPane = false)

    @Test
    fun the_today_button_brings_back_today_on_a_tablet() = backToToday(twoPane = true)

    private fun backToToday(twoPane: Boolean) = runComposeUiTest {
        showCalendar(twoPane)
        model.select(FIRST)
        waitShown(label(FIRST, 0))

        onNodeWithText(today).performClick()

        waitUntil(timeoutMillis = TIMEOUT) { model.day.value.date == SECOND }
    }

    /** 다른 날을 보다가 이번 달 위젯을 누름. 옮긴 뒤 한 번만 알림 */
    @Test
    fun the_month_widget_brings_back_today() = runComposeUiTest {
        var told = 0
        showCalendar(twoPane = false) {
            told++
            opensToday = false
        }
        model.select(FIRST)
        waitShown(label(FIRST, 0))

        opensToday = true

        waitUntil(timeoutMillis = TIMEOUT) { model.day.value.date == SECOND && told == 1 }
    }

    /** 아래로 내려 둔 채 나갔다가 이번 달 위젯을 누르면 맨 위부터 */
    @Test
    fun the_month_widget_opens_from_the_top() = runComposeUiTest {
        showCalendar(twoPane = false)
        val firstLine = { onAllNodes(hasText(label(SECOND, 0), substring = true)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y }
        waitForIdle()
        val start = firstLine()
        onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY / 2) }
        waitForIdle()
        assertNotEquals(start, firstLine())

        opensToday = true
        waitForIdle()

        assertEquals(start, firstLine())
    }

    /** 달을 고르던 시트를 둔 채 이번 달 위젯을 누름 */
    @Test
    fun the_month_widget_closes_the_month_sheet() = runComposeUiTest {
        showCalendar(twoPane = false)
        onNodeWithText(monthTitle).performClick()
        val sheet = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, monthSheet)
        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(sheet).fetchSemanticsNodes().isNotEmpty() }

        opensToday = true

        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(sheet).fetchSemanticsNodes().isEmpty() }
    }

    /** 긴 날을 끝까지 내린 뒤 다른 날을 골라도 첫 줄부터 */
    @Test
    fun another_day_starts_from_its_first_line() = runComposeUiTest {
        showCalendar(twoPane = true)
        val start = onNode(hasText(label(SECOND, 0), substring = true)).getUnclippedBoundsInRoot().top
        onNode(hasText(label(SECOND, ROWS - 1), substring = true)).performScrollTo()
        waitForIdle()
        assertTrue(onNode(hasText(label(SECOND, 0), substring = true)).getUnclippedBoundsInRoot().top < start)

        model.select(FIRST)
        waitShown(label(FIRST, 0))
        waitForIdle()

        val top = onNode(hasText(label(FIRST, 0), substring = true)).getUnclippedBoundsInRoot().top
        assertTrue(top > 0.dp && top < HEIGHT, "$top")
    }

    private companion object {
        const val ROWS = 20
        const val TIMEOUT = 5_000L
        val HEIGHT = 600.dp
        val FIRST = LocalDate(2026, 12, 23)
        val SECOND = LocalDate(2026, 12, 24)
    }
}
