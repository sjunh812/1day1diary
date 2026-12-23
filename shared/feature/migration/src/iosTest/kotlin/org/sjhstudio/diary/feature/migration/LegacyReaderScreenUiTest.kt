package org.sjhstudio.diary.feature.migration

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.migration.LegacyEntryView
import org.sjhstudio.diary.core.migration.LegacyNote
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.weatherName
import org.sjhstudio.diary.feature.migration.resources.Res
import org.sjhstudio.diary.feature.migration.resources.legacy_reader_notice

@OptIn(ExperimentalTestApi::class)
class LegacyReaderScreenUiTest {
    /** 이전 실패 화면(480)에서 들어와도 폭이 바뀌지 않음 */
    @Test
    fun a_wide_window_keeps_the_width_of_the_migration_flow() = runComposeUiTest {
        var notice = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                notice = stringResource(Res.string.legacy_reader_notice)
                Box(Modifier.requiredSize(1000.dp, 700.dp).testTag("창")) {
                    LegacyReaderScreen(LegacyReaderState(loading = false), 2026, {}, {})
                }
            }
        }
        waitForIdle()

        val window = onNode(hasTestTag("창")).getUnclippedBoundsInRoot()
        assertEquals(1000.dp, window.width)
        val text = onNode(hasText(notice)).getUnclippedBoundsInRoot()
        assertTrue(text.left - window.left >= 260.dp, "안내가 480 칸 밖에서 시작함: ${text.left - window.left}")
    }

    /** 얼굴과 날씨는 그림이라 이름이 있어야 화면 읽기가 옛 기록을 빠뜨리지 않음 */
    @Test
    fun a_row_shows_the_mood_and_weather_of_the_old_entry() = runComposeUiTest {
        var mood = ""
        var weather = ""
        val entry = LegacyEntryView(
            id = 1,
            source = LegacyNote(1, null, null, null, null, null, null, null, null, null, null),
            date = LocalDate(2024, 10, 31),
            time = LocalTime(21, 40),
            text = "한강까지 걸었다",
            mood = Mood.GOOD,
            weather = Weather.SUNNY,
            placeName = "망원동",
            favorite = false,
            photos = emptyList()
        )
        setContent {
            DiaryTheme(darkTheme = false) {
                mood = moodName(Mood.GOOD)
                weather = weatherName(Weather.SUNNY)
                LegacyReaderScreen(LegacyReaderState(entries = listOf(entry), loading = false, end = true), 2026, {}, {})
            }
        }
        waitForIdle()

        onNode(hasContentDescription(mood)).assertExists()
        onNode(hasContentDescription(weather)).assertExists()
    }
}
