package org.sjhstudio.diary.core.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import org.sjhstudio.diary.core.model.DiaryFont
import platform.posix.getenv

@OptIn(ExperimentalTestApi::class, ExperimentalForeignApi::class)
class BoldFontUiTest {
    /** 굵은 파일은 글자 폭이 더 넓어 폭으로 어느 파일인지 앎. 메뉴·본문은 보통 파일, 버튼·제목은 굵은 파일 */
    @Test
    fun buttons_and_titles_use_the_bold_file() {
        val fonts = checkNotNull(getenv("DIARY_FONTS")).toKString()
        for (font in DiaryFont.entries.filter { it.hasBold }) {
            val family = fontFamilyFromFile("$fonts/${font.id}/src/main/assets/fonts/${font.id}.ttf")
            val widths = LinkedHashMap<FontWeight, Int>()
            runComposeUiTest {
                setContent {
                    val measurer = rememberTextMeasurer()
                    for (weight in WEIGHTS) {
                        val style = TextStyle(fontFamily = family, fontSize = 40.sp, fontWeight = weight)
                        widths[weight] = measurer.measure("오늘의 일기 diary", style).size.width
                    }
                }
                waitForIdle()
            }
            assertEquals(widths[FontWeight.Normal], widths[FontWeight.Medium], "$font $widths")
            assertEquals(widths[FontWeight.Bold], widths[FontWeight.SemiBold], "$font $widths")
            assertTrue(widths.getValue(FontWeight.Bold) > widths.getValue(FontWeight.Normal), "$font $widths")
        }
    }

    private companion object {
        val WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
    }
}
