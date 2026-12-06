package org.sjhstudio.diary.feature.home

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.home_empty_action
import org.sjhstudio.diary.feature.home.resources.streak_day_open

// 최근 7일 칸: 쓴 날은 얼굴이 보이는 일기, 안 쓴 날은 그 날짜로 쓰기
@OptIn(ExperimentalTestApi::class)
class StreakSheetUiTest {
    private val today = LocalDate(2026, 12, 6)
    private val days =
        (6 downTo 0).map { back ->
            val date = LocalDate.fromEpochDays(today.toEpochDays() - back)
            RecentDay(date, if (back == 1 || back == 0) null else DayEntry("entry-$back", Mood.GOOD))
        }
    private val streak =
        Streak(current = 5, writtenToday = false, start = LocalDate(2026, 12, 1), longest = 5, daysWritten = 5, brokenBefore = false)

    @Test
    fun written_day_opens_its_entry_and_empty_day_writes_on_that_date() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val written = mutableListOf<LocalDate>()
        val labels = mutableMapOf<LocalDate, String>()
        var openLabel = ""
        var writeLabel = ""
        setContent {
            val dates = rememberDiaryDateFormat()
            days.forEach { labels[it.date] = dates.fullDate(it.date) }
            openLabel = stringResource(Res.string.streak_day_open)
            writeLabel = stringResource(Res.string.home_empty_action)
            DiaryTheme(darkTheme = false) {
                StreakSheet(
                    StreakSheetState(streak, days),
                    today,
                    onShare = {},
                    onOpen = { opened += it },
                    onWrite = { written += it },
                    onDismiss = {}
                )
            }
        }
        val writtenDay = days[2].date
        val emptyDay = days[5].date
        val writtenCell = onNodeWithContentDescription(labels.getValue(writtenDay))
        assertEquals(openLabel, writtenCell.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label)
        writtenCell.performClick()
        val emptyCell = onNodeWithContentDescription(labels.getValue(emptyDay))
        assertEquals(writeLabel, emptyCell.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label)
        emptyCell.performClick()
        onNodeWithContentDescription(labels.getValue(today)).performClick()
        assertEquals(listOf("entry-4"), opened)
        assertEquals(listOf(emptyDay, today), written)
    }
}
