package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryEntryRowTest {
    // 언어마다 넓은 요일과 넓고 좁은 날짜
    private val dates = listOf("dom." to "28", "Wed" to "11", "mar." to "20", "週三" to "9", "월" to "21")

    @Test
    fun every_row_starts_its_text_at_the_same_place_at_any_text_size() = runComposeUiTest {
        val fontScale = mutableFloatStateOf(1f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale.floatValue)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(360.dp)) {
                        dates.forEach { (weekday, day) -> DiaryEntryRow(weekday, day, preview = "글 $day") {} }
                    }
                }
            }
        }
        for (scale in listOf(1f, 1.3f, 1.6f, 1.8f, 2f)) {
            fontScale.floatValue = scale
            waitForIdle()
            val starts = dates.map { (_, day) -> onNodeWithText("글 $day", useUnmergedTree = true).getUnclippedBoundsInRoot().left }
            assertEquals(1, starts.toSet().size, "배율 $scale: $starts")
            for ((weekday, day) in dates) {
                val label = onNodeWithText(weekday, useUnmergedTree = true).getUnclippedBoundsInRoot()
                val number = onNodeWithText(day, useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertTrue(maxOf(label.right, number.right) <= starts.first() - DiaryEntryDateGap, "배율 $scale: $weekday $day")
            }
        }
    }

    // 기분 얼굴이 글줄보다 높아 시각만 아래로 밀리면 요일과 어긋남. 앱을 켠 채 글자 크기를 바꿔도 같음
    @Test
    fun weekday_and_time_share_a_line_with_or_without_a_face() = runComposeUiTest {
        val fontScale = mutableFloatStateOf(1f)
        val face = mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale.floatValue)) {
                DiaryTheme(darkTheme = false) {
                    DiaryEntryRow("월", "28", preview = "글") {
                        if (face.value) Box(Modifier.size(DiaryIconSize.i20))
                        BasicText("14:13", style = DiaryTheme.typography.captionStrong)
                    }
                }
            }
        }
        for (scale in listOf(1f, 1.3f, 2f, 1f)) {
            for (shown in listOf(true, false)) {
                fontScale.floatValue = scale
                face.value = shown
                waitForIdle()
                val weekday = onNodeWithText("월", useUnmergedTree = true).getUnclippedBoundsInRoot()
                val time = onNodeWithText("14:13", useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertEquals(time.top, weekday.top, "배율 $scale, 얼굴 $shown")
                assertEquals(time.bottom, weekday.bottom, "배율 $scale, 얼굴 $shown")
            }
        }
    }
}
