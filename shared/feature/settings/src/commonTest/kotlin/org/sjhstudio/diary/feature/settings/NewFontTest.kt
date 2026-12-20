package org.sjhstudio.diary.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.ui.BUNDLED_DIARY_FONTS

// "새 글꼴" 꼬리표는 그 글꼴이 들어온 기능 업데이트 동안만
class NewFontTest {
    @Test
    fun kyobo_is_new_only_during_its_feature_release() {
        assertEquals(setOf(DiaryFont.KYOBO_2019), newFontsIn("2.4.0"))
        assertEquals(setOf(DiaryFont.KYOBO_2019), newFontsIn("2.4.3"))
        assertTrue(newFontsIn("2.3.0").isEmpty())
        assertTrue(newFontsIn("2.5.0").isEmpty())
    }

    @Test
    fun only_geurimilgi_is_new_in_2_8() {
        val expected = setOf(DiaryFont.HAKGYOANSIM_GEURIMILGI)
        assertEquals(expected, newFontsIn("2.8.0"))
        assertEquals(expected, newFontsIn("2.8.1"))
        assertTrue(newFontsIn("2.9.0").isEmpty())
    }

    @Test
    fun downloadable_fonts_have_sizes_and_name_pictures() {
        for (font in DiaryFont.entries - BUNDLED_DIARY_FONTS) {
            assertTrue(fontDownloadSize(font).isNotEmpty(), font.id)
            assertTrue(font.namePreview(korean = true) != null, font.id)
            assertTrue(font.namePreview(korean = false) != null, font.id)
        }
        assertEquals("7.4MB", fontDownloadSize(DiaryFont.KYOBO_2019))
        assertEquals("26.2MB", fontDownloadSize(DiaryFont.LXGW_WENKAI_GB))
        assertEquals("277KB", fontDownloadSize(DiaryFont.NUNITO))
    }
}
