package org.sjhstudio.diary.core.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

// 폭이 달라져도 바깥 여백과 사이가 모두 같은지 그려진 픽셀로 잼. 견본이 없으면 위젯 자리만 그려짐
@OptIn(ExperimentalTestApi::class)
class WidgetHomePictureUiTest {
    @Test
    fun home_picture_has_one_gap_everywhere() = runComposeUiTest {
        var width by mutableStateOf(WIDTHS.first())
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.testTag("home").width(width)) { WidgetHomePicture(WidgetKind.TODAY, null) }
            }
        }
        for (shown in WIDTHS) {
            width = shown
            waitForIdle()
            val picture = onNodeWithTag("home").captureToImage().toPixelMap()
            val gap = with(density) { 24.dp.toPx() }
            assertGaps(gap, 2, picture.gapsAcross(picture.height / 4), "$shown 중 가로")
            for (row in listOf(0.62f, 0.86f)) assertGaps(gap, 4, picture.gapsAcross((picture.height * row).toInt()), "$shown 소와 앱 가로")
            assertGaps(gap, 3, picture.gapsDown(picture.width / 4), "$shown 소 세로")
            for (column in listOf(0.6f, 0.84f)) assertGaps(gap, 4, picture.gapsDown((picture.width * column).toInt()), "$shown 앱 세로")
        }
    }

    /** 크기를 바꿔도 화면이 밀리지 않게 그림 높이가 같음 */
    @Test
    fun every_size_keeps_the_same_square_and_gaps() = runComposeUiTest {
        var width by mutableStateOf(WIDTHS.first())
        var size by mutableStateOf(WidgetSize.SMALL)
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.testTag("home").width(width)) {
                    WidgetHomePicture(WidgetKind.TODAY.takeIf { size != WidgetSize.LARGE } ?: WidgetKind.MONTH, null, size = size)
                }
            }
        }
        // 첫 줄의 가로 간격, 맨 왼쪽 칸의 세로 간격
        val counts = mapOf(
            WidgetSize.SMALL to (4 to 4),
            WidgetSize.ROW to (2 to 5),
            WidgetSize.MEDIUM to (2 to 4),
            WidgetSize.LARGE to (2 to 2)
        )
        for (shown in WIDTHS) {
            for ((next, count) in counts) {
                width = shown
                size = next
                waitForIdle()
                val picture = onNodeWithTag("home").captureToImage().toPixelMap()
                val gap = with(density) { 24.dp.toPx() }
                assertTrue(abs(picture.width - picture.height) <= 2, "$shown $next ${picture.width}×${picture.height}")
                assertGaps(gap, count.first, picture.gapsAcross((picture.height * 0.15f).toInt()), "$shown $next 가로")
                assertGaps(gap, count.second, picture.gapsDown((picture.width * 0.15f).toInt()), "$shown $next 세로")
            }
        }
    }

    @Test
    fun group_picture_has_one_gap_everywhere() = runComposeUiTest {
        var width by mutableStateOf(WIDTHS.first())
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.testTag("group").width(width)) { WidgetGroupPicture(null, DiaryTheme.colors.sunken) }
            }
        }
        for (shown in WIDTHS) {
            width = shown
            waitForIdle()
            val picture = onNodeWithTag("group").captureToImage().toPixelMap()
            val gap = with(density) { 16.dp.toPx() }
            for (row in listOf(0.25f, 0.75f)) assertGaps(gap, 3, picture.gapsAcross((picture.height * row).toInt()), "$shown 가로")
            for (column in listOf(0.2f, 0.8f)) assertGaps(gap, 3, picture.gapsDown((picture.width * column).toInt()), "$shown 세로")
        }
    }

    /** 폭이 좁으면 위젯 칸이 낮아져 마지막 주 얼굴이 눌리던 곳 */
    @Test
    fun last_week_faces_are_as_tall_as_the_others() = runComposeUiTest {
        var width by mutableStateOf(WIDTHS.first())
        var sample: WidgetSample? = null
        setContent {
            DiaryTheme(darkTheme = false) {
                sample = rememberWidgetSample()
                Box(Modifier.testTag("home").width(width)) { WidgetHomePicture(WidgetKind.MONTH, sample, size = WidgetSize.MEDIUM) }
            }
        }
        waitUntil { sample != null }
        for (shown in WIDTHS) {
            width = shown
            waitForIdle()
            val picture = onNodeWithTag("home").captureToImage().toPixelMap()
            val edge = with(density) { 24.dp.roundToPx() }
            val widget = picture.width - edge * 2
            // 위젯 폭 338에서 일요일 얼굴의 가운데
            val sunday = edge + (widget * SUNDAY / 338f).toInt()
            val bottom = edge + (widget - edge * 3) / 2 + edge
            val card = picture[sunday, edge + edge / 4]
            val faces = gaps(bottom - edge) { picture[sunday, edge + it] != card }
            assertEquals(4, faces.size, "$shown $faces")
            assertTrue(faces.max() - faces.min() <= 1, "$shown $faces")
        }
    }

    /** 칸이 위젯 비율보다 낮으면 높이에 맞춰 줄임. 폭에만 맞추면 안드로이드에서 맨 아래 기분 이름이 잘림 */
    @Test
    fun a_low_cell_shrinks_everything_to_its_height() = runComposeUiTest {
        // 이름이 하나라도 안 들어가면 모두 숨기고 얼굴을 키움
        val short = widgetSample(KoreanWords.copy(moods = KoreanWords.moods.mapValues { "좋음" })) to 36f
        val long = widgetSample(KoreanWords.copy(moods = KoreanWords.moods.mapValues { "칸보다 긴 이름" })) to 40f
        var cell by mutableStateOf(LOW_CELLS.first())
        var sample by mutableStateOf(short.first)
        setContent {
            DiaryTheme(darkTheme = false) {
                // 1dp 차이도 보이게 크게 그림
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    val picture = WidgetPicture.TODAY_MEDIUM
                    WidgetPicture(picture, sample, cell.height, Modifier.testTag("widget"), width = cell.width)
                }
            }
        }
        for ((shownSample, faceSize) in listOf(short, long)) {
            for (shown in LOW_CELLS) {
                sample = shownSample
                cell = shown
                waitForIdle()
                val picture = onNodeWithTag("widget").captureToImage().toPixelMap()
                val card = picture[picture.width / 2, 2]
                val rows = gaps(picture.height) { y -> (picture.width / 20 until picture.width * 19 / 20).any { picture[it, y] != card } }
                // 위젯 높이 158에서의 얼굴 크기
                val face = picture.height * faceSize / 158f
                assertTrue(abs(rows.max() - face) <= 1f, "$shown $rows, 기대 $face")
            }
        }
    }

    /** 글자만 줄고 줄 높이가 남아 프랑스어 질문의 셋째 줄이 잘리던 곳 */
    @Test
    fun a_long_question_is_shown_to_the_end() = runComposeUiTest {
        val sample = widgetSample(KoreanWords.copy(todayTitle = "Comment s’est passée votre journée ?"))
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    WidgetPicture(WidgetPicture.TODAY_SMALL, sample, 158.dp, Modifier.testTag("widget"), RectangleShape)
                }
            }
        }
        val picture = onNodeWithTag("widget").captureToImage().toPixelMap()
        val card = picture[picture.width / 2, 2]
        val rows = gaps(picture.height) { y -> (picture.width / 20 until picture.width * 19 / 20).any { picture[it, y] != card } }
        // 연필과 글 세 줄
        assertEquals(4, rows.size, "$rows")
    }

    /** 크기를 정수 픽셀로 맞추면서 생기는 1픽셀까지만 허용 */
    private fun assertGaps(expected: Float, count: Int, gaps: List<Int>, where: String) {
        assertEquals(count, gaps.size, "$where $gaps")
        assertTrue(gaps.all { abs(it - expected) <= 1f }, "$where $gaps, 기대 $expected")
    }

    private fun PixelMap.gapsAcross(y: Int) = gaps(width) { this[it, y] == this[width / 2, 1] }

    private fun PixelMap.gapsDown(x: Int) = gaps(height) { this[x, it] == this[width / 2, 1] }

    /** [counts]인 픽셀이 이어진 길이들 */
    private fun gaps(size: Int, counts: (Int) -> Boolean): List<Int> = buildList {
        var run = 0
        for (at in 0 until size) {
            if (counts(at)) {
                run++
            } else {
                if (run > 0) add(run)
                run = 0
            }
        }
        if (run > 0) add(run)
    }

    private companion object {
        const val SUNDAY = 162.5f

        // 작은 폰, 갤럭시, 큰 아이폰, 태블릿 칸
        val WIDTHS = listOf(320.dp, 350.dp, 372.dp, 400.dp, 432.dp)

        // 위에서 앞 세 폭일 때 중 위젯의 칸
        val LOW_CELLS = listOf(DpSize(272.dp, 124.dp), DpSize(302.dp, 139.dp), DpSize(324.dp, 150.dp))
    }
}
