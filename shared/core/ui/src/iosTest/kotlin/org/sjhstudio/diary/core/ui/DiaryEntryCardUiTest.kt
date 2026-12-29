package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.Mood

@OptIn(ExperimentalTestApi::class)
class DiaryEntryCardUiTest {
    // 글자를 키우면 날짜 옆에 남은 폭이 좁아 요일이 낱말 가운데에서 끊기던 곳
    @Test
    fun weekday_moves_to_the_next_line_instead_of_breaking() = runComposeUiTest {
        var width by mutableStateOf(WIDE)
        var weekday = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    val dates = rememberDiaryDateFormat()
                    weekday = dates.weekday(row.date)
                    Box(Modifier.width(width)) { DiaryEntryCard(row, DiaryTheme.typography.body, dates) }
                }
            }
        }
        val oneLine = onNodeWithText(weekday, useUnmergedTree = true).getUnclippedBoundsInRoot().height
        for (narrow in 260..400 step 10) {
            width = narrow.dp
            waitForIdle()
            assertEquals(oneLine, onNodeWithText(weekday, useUnmergedTree = true).getUnclippedBoundsInRoot().height, "$narrow")
        }
    }

    private companion object {
        val WIDE = 800.dp
        val row = EntryRow(
            id = "1",
            date = LocalDate(2026, 12, 22),
            time = LocalTime(18, 48),
            preview = "한강에서 노을을 봤다.",
            mood = Mood.GOOD,
            weather = null,
            placeName = null,
            isFavorite = false,
            photos = emptyList()
        )
    }
}
