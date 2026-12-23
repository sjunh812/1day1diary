package org.sjhstudio.diary.feature.write

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_done

@OptIn(ExperimentalTestApi::class)
class DateTimeSheetTest {
    @Test
    fun changing_the_day_preserves_time_and_only_done_commits() = runComposeUiTest {
        val date = LocalDate(2026, 10, 18)
        val time = LocalTime(9, 10)
        var result: Pair<LocalDate, LocalTime>? = null
        var dismissals = 0
        lateinit var done: String
        lateinit var month: String
        lateinit var nextDay: String
        setContent {
            DiaryTheme(darkTheme = false) {
                done = stringResource(Res.string.write_done)
                val dates = rememberDiaryDateFormat()
                month = dates.yearMonthCompact(date)
                nextDay = dates.dayWithWeekday(LocalDate(2026, 10, 19))
                DateTimeSheet(date, time, { day, clock -> result = day to clock }, { dismissals++ })
            }
        }
        waitForIdle()
        val open = SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
        val close = SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse)
        onNode(open).assertExists()
        onNodeWithContentDescription(nextDay).performClick()
        onNode(open).performScrollTo().performClick()
        onNode(close).assertExists()
        onNodeWithText(month).performClick()
        onNode(open).assertExists()
        onNodeWithText(month).performClick()
        runOnIdle { assertNull(result) }
        onNodeWithText(done).performScrollTo().performClick()
        runOnIdle {
            assertEquals(LocalDate(2026, 10, 19) to time, result)
            assertEquals(1, dismissals)
        }
    }

    /** 작은 폰에서 시각을 펼치면 휠이 고정된 [완료] 위로 올라와 바로 보임 */
    @Test
    fun the_opened_wheel_is_not_hidden_behind_done_on_a_small_phone() = runSkikoComposeUiTest(Size(375f, 667f), Density(1f)) {
        lateinit var done: String
        setContent {
            DiaryTheme(darkTheme = false) {
                done = stringResource(Res.string.write_done)
                DateTimeSheet(LocalDate(2026, 10, 31), LocalTime(22, 0), { _, _ -> }, {})
            }
        }
        waitForIdle()
        val before = onNodeWithText(done).assertIsDisplayed().getBoundsInRoot()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)).performClick()
        waitForIdle()

        val button = onNodeWithText(done).assertIsDisplayed().getBoundsInRoot()
        assertEquals(before.bottom, button.bottom)
        val wheel = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))[0]
        val shown = wheel.getBoundsInRoot()
        val whole = wheel.getUnclippedBoundsInRoot()
        assertEquals(whole.bottom, shown.bottom)
        assertTrue(shown.bottom <= button.top, "휠 ${shown.bottom}, 버튼 ${button.top}")
    }
}
