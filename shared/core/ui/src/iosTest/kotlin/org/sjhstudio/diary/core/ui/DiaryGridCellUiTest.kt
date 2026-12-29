package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.Mood

@OptIn(ExperimentalTestApi::class)
class DiaryGridCellUiTest {
    // 기분만 고른 날이 날짜만 있는 빈칸으로 보이면 안 됨
    @Test
    fun cell_without_text_shows_the_mood_face() = assertEquals(true, showsMoodColor(preview = ""))

    @Test
    fun cell_with_text_shows_the_text_only() = assertEquals(false, showsMoodColor(preview = "오랜만에 하늘이 맑았다."))

    // 글자를 키우면 얼굴에 밀려 날짜가 잘리던 곳
    @Test
    fun face_does_not_squeeze_the_date() = runComposeUiTest {
        var preview by mutableStateOf("오랜만에 하늘이 맑았다.")
        var day = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    val dates = rememberDiaryDateFormat()
                    day = dates.monthDayCompact(DAY)
                    Box(Modifier.size(118.dp)) { DiaryGridCellContent(row(preview), DAY, dates) }
                }
            }
        }
        val alone = onNodeWithText(day, useUnmergedTree = true).getUnclippedBoundsInRoot()
        preview = ""
        waitForIdle()
        assertEquals(alone, onNodeWithText(day, useUnmergedTree = true).getUnclippedBoundsInRoot())
    }

    private fun showsMoodColor(preview: String): Boolean {
        var found = false
        runComposeUiTest {
            var face = Color.Unspecified
            setContent {
                DiaryTheme(darkTheme = false) {
                    face = DiaryTheme.colors.mood.of(Mood.GOOD)
                    Box(Modifier.testTag(CELL).size(118.dp).background(DiaryTheme.colors.canvas)) {
                        DiaryGridCellContent(row(preview), DAY, rememberDiaryDateFormat())
                    }
                }
            }
            val pixels = onNodeWithTag(CELL).captureToImage().toPixelMap()
            found = (0 until pixels.height).any { y -> (0 until pixels.width).any { x -> pixels[x, y] == face } }
        }
        return found
    }

    private fun row(preview: String) = EntryRow(
        id = "1",
        date = DAY,
        time = LocalTime(18, 48),
        preview = preview,
        mood = Mood.GOOD,
        weather = null,
        placeName = null,
        isFavorite = false,
        photos = emptyList()
    )

    private companion object {
        const val CELL = "cell"
        val DAY = LocalDate(2026, 12, 25)
    }
}
