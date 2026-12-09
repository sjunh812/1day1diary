package org.sjhstudio.diary.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoverPaletteTest {
    @Test
    fun seven_faces_go_from_light_to_dark_in_theme_hue() {
        ACCENTS.forEach { accent ->
            val seed = accent.toOkLch()
            val faces = coverPalette(accent).map { it.toOkLch() }

            assertEquals(7, faces.size)
            faces.zipWithNext().forEach { (lighter, darker) -> assertTrue(lighter.l > darker.l, "$accent") }
            // 무채색은 빛깔이 없음
            if (seed.c > GRAY) assertTrue(faces.drop(1).all { abs(hueGap(it.h, seed.h)) < HUE_TOLERANCE }, "$accent")
        }
    }

    @Test
    fun cover_title_face_is_readable_on_paper_face() {
        ACCENTS.forEach { accent ->
            val faces = coverPalette(accent)
            assertTrue(contrast(faces.last().rgb(), faces.first().rgb()) >= 4.5, "$accent")
        }
    }

    private fun Color.rgb() = toArgb() and 0xFFFFFF

    private fun Color.toOkLch() = rgb().toOkLch()

    private fun hueGap(a: Double, b: Double) = ((a - b + 540) % 360) - 180

    private companion object {
        // 0~255 정수로 반올림하며 생기는 빛깔 흔들림
        const val HUE_TOLERANCE = 6.0
        const val GRAY = 0.02
        val ACCENTS =
            listOf(
                DiaryBrand.Lavender,
                DiaryBrand.Plum,
                DiaryBrand.Rose,
                DiaryBrand.Maple,
                DiaryBrand.Forest,
                DiaryBrand.Sea,
                DiaryBrand.Black
            )
                .map { it.light.accent } + DiaryBrand.custom(0x46A6FF).light.accent
    }
}
