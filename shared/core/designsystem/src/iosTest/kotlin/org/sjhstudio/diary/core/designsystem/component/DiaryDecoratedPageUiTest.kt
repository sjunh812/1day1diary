package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.contrast
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily

@OptIn(ExperimentalTestApi::class)
class DiaryDecoratedPageUiTest {
    /** 흰 종이 위 날짜는 옅은 테마 색에서도 읽혀야 함 */
    @Test
    fun date_is_readable_with_a_pale_theme_color() = runComposeUiTest {
        // 머리말과 쪽 번호는 회색이라 색이 있는 점은 날짜뿐
        page(DiaryBrand.custom(PALE)) { }

        val pixels = onRoot().captureToImage().toPixelMap()
        val white = Color.White.toArgb()
        var best = 0.0
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val color = pixels[x, y]
                if (color.red - color.blue > TINTED) best = maxOf(best, contrast(color.toArgb(), white))
            }
        }
        assertTrue(best >= READABLE, "날짜 대비 $best")
    }

    /** 얼굴을 8 크기로 바로 그리면 선이 두꺼워 눈과 입이 붙음 */
    @Test
    fun face_is_drawn_large_and_shrunk_as_a_whole() = runComposeUiTest {
        var drawn = 0.dp
        page { size ->
            drawn = size
            Box(Modifier.size(size).background(Color.Red))
        }

        val pixels = onRoot().captureToImage().toPixelMap()
        val columns = (0 until pixels.width).count { x -> (0 until pixels.height).any { y -> pixels[x, y] == Color.Red } }
        assertEquals(18.dp, drawn)
        assertEquals(8 * SCALE, columns)
    }

    /** 날짜만 있는 쪽 */
    private fun ComposeUiTest.page(brand: DiaryBrand = DiaryBrand.Lavender, face: @Composable (Dp) -> Unit) = setContent {
        val sample = DiaryPageSample("", "", listOf(DiaryPageSampleEntry("12월 24일 목요일", details = null, blocks = emptyList())))
        DiaryTheme(darkTheme = false, brand = brand) {
            CompositionLocalProvider(LocalDensity provides Density(SCALE.toFloat())) {
                Box(Modifier.background(Color.White)) {
                    DiaryDecoratedPage(sample, "", DiaryTypeface(pretendardFamily(), metrics = null)) { _, size -> face(size) }
                }
            }
        }
    }

    private companion object {
        const val SCALE = 8
        const val PALE = 0xFFE9A8
        const val TINTED = 0.1f
        const val READABLE = 4.5
    }
}
