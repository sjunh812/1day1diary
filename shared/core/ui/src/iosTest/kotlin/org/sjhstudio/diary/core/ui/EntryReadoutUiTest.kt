package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.entry_favorite
import org.sjhstudio.diary.core.ui.resources.entry_photos

@OptIn(ExperimentalTestApi::class)
class EntryReadoutUiTest {
    private val row = EntryRow(
        id = "1",
        date = LocalDate(2026, 12, 22),
        time = LocalTime(18, 48),
        preview = "한강에서 노을을 봤다.",
        mood = Mood.GOOD,
        weather = Weather.SUNNY,
        placeName = "한강공원",
        isFavorite = true,
        photos = emptyList()
    )

    @Test
    fun feed_row_reads_the_diary_text() = readsEverything { dates ->
        DiaryEntryLine(row, dates, showDate = true, dividerAbove = false, modifier = Modifier.clickable {})
    }

    @Test
    fun second_row_of_a_day_still_reads_its_date() = readsEverything { dates ->
        DiaryEntryLine(row, dates, showDate = false, dividerAbove = false, modifier = Modifier.clickable {})
    }

    @Test
    fun row_without_a_date_column_reads_the_time_and_text_once() = readsEverything { dates ->
        DiaryEntryLine(row, dates, showDate = false, dividerAbove = false, modifier = Modifier.clickable {}, dateColumn = false)
    }

    @Test
    fun card_reads_the_diary_text() = readsEverything { dates ->
        DiaryEntryCard(row, DiaryTheme.typography.body, dates, onClick = {})
    }

    @Test
    fun photo_cell_reads_the_diary_text_and_photo_count() = readsEverything(day = { it.monthDay(row.date) }, photos = 2) { dates ->
        Column(Modifier.clickable {}) { DiaryGridCellContent(row.copy(photos = listOf(null, null)), row.date, dates) }
    }

    // 칸에는 숫자 날짜를 써도 읽을 때는 긴 날짜
    @Test
    fun text_cell_of_a_past_year_reads_the_full_date() = readsEverything(day = { it.fullDate(row.date) }) { dates ->
        Column(Modifier.clickable {}) { DiaryGridCellContent(row, LocalDate(2027, 1, 3), dates) }
    }

    /** iOS는 누르는 줄 하나에서 글과 설명을 다섯 조각까지만 읽음 */
    private fun readsEverything(
        day: (DiaryDateFormat) -> String = { it.dayWithWeekday(row.date) },
        photos: Int = 0,
        content: @Composable (DiaryDateFormat) -> Unit
    ) = runComposeUiTest {
        var expected = emptyList<String>()
        setContent {
            DiaryTheme(darkTheme = false) {
                val dates = rememberDiaryDateFormat()
                expected = listOfNotNull(
                    day(dates),
                    moodName(Mood.GOOD),
                    dates.time(row.time),
                    weatherName(Weather.SUNNY),
                    "한강공원",
                    runBlocking { getString(Res.string.entry_favorite) },
                    if (photos > 0) runBlocking { getPluralString(Res.plurals.entry_photos, photos, photos) } else null,
                    row.preview
                )
                content(dates)
            }
        }
        val pieces = onNode(hasClickAction(), useUnmergedTree = true).fetchSemanticsNode().pieces()
        assertTrue(pieces.size <= SPOKEN_PIECES, "$pieces")
        assertEquals(expected.joinToString(", "), pieces.joinToString(", "))
    }

    private fun SemanticsNode.pieces(): List<String> {
        val own = config.getOrNull(SemanticsProperties.ContentDescription)
            ?: config.getOrNull(SemanticsProperties.Text)?.map { it.text }
        val below = if (config.isClearingSemantics) emptyList() else children
        return listOfNotNull(own?.joinToString(", ")) + below.flatMap { it.pieces() }
    }

    private companion object {
        const val SPOKEN_PIECES = 5
    }
}
