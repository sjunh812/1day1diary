package org.sjhstudio.diary.feature.write

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
}
