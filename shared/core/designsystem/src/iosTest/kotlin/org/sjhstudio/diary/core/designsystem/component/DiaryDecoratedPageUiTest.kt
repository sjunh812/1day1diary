package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.contrast
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily

/** 흰 종이 위 날짜는 옅은 테마 색에서도 읽혀야 함 */
@OptIn(ExperimentalTestApi::class)
class DiaryDecoratedPageUiTest {
    @Test
    fun date_is_readable_with_a_pale_theme_color() = runComposeUiTest {
        // 날짜만 있는 쪽. 머리말과 쪽 번호는 회색이라 색이 있는 점은 날짜뿐
        val page = DiaryPageSample("", "", listOf(DiaryPageSampleEntry("12월 24일 목요일", details = null, blocks = emptyList())))
        setContent {
            DiaryTheme(darkTheme = false, brand = DiaryBrand.custom(PALE)) {
                CompositionLocalProvider(LocalDensity provides Density(8f)) {
                    Box(Modifier.background(Color.White)) { DiaryDecoratedPage(page, "", pretendardFamily()) { _, _ -> } }
                }
            }
        }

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

    private companion object {
        const val PALE = 0xFFE9A8
        const val TINTED = 0.1f
        const val READABLE = 4.5
    }
}
