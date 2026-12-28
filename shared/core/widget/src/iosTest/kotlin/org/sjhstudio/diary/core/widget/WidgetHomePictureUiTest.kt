package org.sjhstudio.diary.core.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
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

    /** 크기를 정수 픽셀로 맞추면서 생기는 1픽셀까지만 허용 */
    private fun assertGaps(expected: Float, count: Int, gaps: List<Int>, where: String) {
        assertEquals(count, gaps.size, "$where $gaps")
        assertTrue(gaps.all { abs(it - expected) <= 1f }, "$where $gaps, 기대 $expected")
    }

    private fun PixelMap.gapsAcross(y: Int) = gaps(width) { this[it, y] == this[width / 2, 1] }

    private fun PixelMap.gapsDown(x: Int) = gaps(height) { this[x, it] == this[width / 2, 1] }

    /** 바탕색이 이어진 길이들 */
    private fun gaps(size: Int, isBackground: (Int) -> Boolean): List<Int> = buildList {
        var run = 0
        for (at in 0 until size) {
            if (isBackground(at)) {
                run++
            } else {
                if (run > 0) add(run)
                run = 0
            }
        }
        if (run > 0) add(run)
    }

    private companion object {
        // 작은 폰, 갤럭시, 큰 아이폰, 태블릿 칸
        val WIDTHS = listOf(320.dp, 350.dp, 372.dp, 400.dp, 432.dp)
    }
}
