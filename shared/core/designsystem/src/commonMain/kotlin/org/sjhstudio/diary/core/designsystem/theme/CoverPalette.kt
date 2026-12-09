package org.sjhstudio.diary.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * 내보내기 표지 그림의 면 색 일곱(`docs/design.md` 내보내기)
 * 테마 색의 빛깔은 두고 OKLCH 밝기만 단계로 내림. 밝을수록 채도를 줄여 옅은 면이 튀지 않게 함
 * 정한 7색과 직접 고른 색이 같은 규칙. 0번이 가장 밝음
 */
fun coverPalette(accent: Color): List<Color> {
    val seed = (accent.toArgb() and RGB).toOkLch()
    return COVER_STEPS.map { (lightness, share) -> Color(OPAQUE or okLchToRgb(lightness, seed.c * share, seed.h).toLong()) }
}

// 밝기와 채도 비율. 맨 밝은 면은 종이, 맨 어두운 면은 표지 제목
private val COVER_STEPS =
    listOf(
        0.97 to 0.18,
        0.92 to 0.32,
        0.85 to 0.5,
        0.76 to 0.7,
        0.66 to 0.85,
        0.56 to 0.95,
        0.42 to 1.0
    )

private const val RGB = 0xFFFFFF
private const val OPAQUE = 0xFF000000
