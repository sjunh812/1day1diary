package org.sjhstudio.diary.feature.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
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

private object NoCalendarFonts : FontInstaller {
    override fun installedPath(id: String): String? = null

    override fun install(id: String) = emptyFlow<FontInstallState>()
}

/** 넓은 화면의 달력. 그날 일기는 옆 칸에서 따로 스크롤 */
@OptIn(ExperimentalTestApi::class)
class CalendarTwoPaneUiTest {
    private lateinit var model: CalendarViewModel

    @AfterTest
    fun tearDown() = stopKoin()

    private fun label(day: LocalDate, index: Int) = "${day.day}일-$index-끝"

    private fun ComposeUiTest.waitShown(text: String) = waitUntil(timeoutMillis = TIMEOUT) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    /** 긴 날을 끝까지 내린 뒤 다른 날을 골라도 첫 줄부터 */
    @Test
    fun another_day_starts_from_its_first_line() = runComposeUiTest {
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
                Box(Modifier.requiredSize(1000.dp, HEIGHT)) { CalendarRoute(twoPane = true, {}, {}, {}, {}, {}) }
            }
        }
        waitShown(label(SECOND, 0))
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
