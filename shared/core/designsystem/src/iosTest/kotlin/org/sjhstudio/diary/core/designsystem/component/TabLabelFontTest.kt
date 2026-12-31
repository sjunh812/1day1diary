package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.text.font.FontFamily
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import org.sjhstudio.diary.core.designsystem.theme.DiaryFontMetrics
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import platform.Foundation.NSFileManager
import platform.UIKit.UIFont
import platform.posix.getenv

/** iOS 탭 바 이름이 고른 글꼴로 만들어지는지 */
@OptIn(ExperimentalForeignApi::class)
class TabLabelFontTest {
    private val fonts = checkNotNull(getenv("DIARY_FONTS")).toKString()
    private val system = UIFont.systemFontOfSize(10.0).familyName

    @Test
    fun bundled_font_is_used() {
        assertEquals("Pretendard", label("pretendard_medium.ttf", DiaryFontMetrics.Pretendard).familyName)
        for (file in listOf("nanum_cheer_regular.ttf", "changwon_round_regular.ttf", "rix_watermelon_regular.ttf")) {
            assertTrue(label(file, DiaryFontMetrics.Pretendard).familyName !in setOf(system, "Pretendard"), file)
        }
    }

    /** 잉크가 작은 글꼴은 앱의 다른 글자처럼 키움 */
    @Test
    fun size_follows_the_font_metrics() {
        assertEquals(10.0, label("pretendard_medium.ttf", DiaryFontMetrics.Pretendard).pointSize)
        assertTrue(label("nanum_cheer_regular.ttf", DiaryFontMetrics(0.920f, 0.230f, 0.528f, -0.075f)).pointSize in 11.0..12.0)
    }

    @Test
    fun downloaded_font_is_used() {
        for (id in NSFileManager.defaultManager.contentsOfDirectoryAtPath(fonts, error = null).orEmpty()) {
            val file = "$fonts/$id/src/main/assets/fonts/$id.ttf"
            if (NSFileManager.defaultManager.fileExistsAtPath(file)) assertTrue(label(file, metrics = null).familyName != system, file)
        }
    }

    /** 가변 글꼴은 가장 가는 굵기부터 들어 있음 */
    @Test
    fun variable_font_is_regular() {
        for (id in listOf("nunito", "quicksand", "caveat", "noto_sans_tc", "noto_serif_sc")) {
            val name = label("$fonts/$id/src/main/assets/fonts/$id.ttf", metrics = null).fontName
            assertTrue(name.endsWith("Regular"), "$id $name")
        }
    }

    @Test
    fun system_font_is_used_without_a_readable_file() {
        for (file in listOf(null, "none.ttf", "/none/none.ttf")) assertEquals(system, label(file, metrics = null).familyName, file)
    }

    private fun label(file: String?, metrics: DiaryFontMetrics?) = tabLabelFont(DiaryTypeface(FontFamily.Default, metrics, file))
}
