package org.sjhstudio.diary.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.component.sheetColors
import org.sjhstudio.diary.core.designsystem.component.sheetTint

// 글자 4.5:1 이상 규칙(`docs/design.md` 색, WCAG 1.4.3)을 토큰 값으로 지킴
// textTertiary와 placeholder는 규칙이 허용한 자리에만 쓰므로 뺌
class ColorContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertReadable(mode: String, name: String, fg: Color, bg: Color) {
        val ratio = contrast(fg, bg)
        assertTrue(ratio >= 4.5, "$mode $name: ${(ratio * 100).toInt() / 100.0}:1")
    }

    @Test
    fun text_tokens_are_readable_on_every_background() {
        for ((mode, c) in listOf("라이트" to LightDiaryColors, "다크" to DarkDiaryColors)) {
            for ((bgName, bg) in listOf(
                "canvas" to c.canvas,
                "surface" to c.surface,
                "paper" to c.paper,
                "sunken" to c.sunken,
                "selected" to c.selected,
                "surfaceCard" to c.surfaceCard
            )) {
                assertReadable(mode, "textPrimary/$bgName", c.textPrimary, bg)
                assertReadable(mode, "textSecondary/$bgName", c.textSecondary, bg)
                assertReadable(mode, "accentText/$bgName", c.accentText, bg)
            }
            assertReadable(mode, "onAccent/accent", c.onAccent, c.accent)
            assertReadable(mode, "onDanger/danger", c.onDanger, c.danger)
            // 흰 사진 위에 얹힌 반투명 바탕
            val onWhite = c.onPhoto.compositeOver(Color.White)
            assertReadable(mode, "onAccent/onPhoto", c.onAccent, onWhite)
            assertTrue(contrast(c.accentText, c.sunken) >= 3.0, "$mode 진행 막대 채움")
            assertTrue(contrast(c.textTertiary, c.canvas) >= 3.0, "$mode 비밀번호 빈 점")
            assertReadable(mode, "onToast/toast", c.onToast, c.toast)
            assertReadable(mode, "toastAction/toast", c.toastAction, c.toast)
        }
    }

    @Test
    fun sheet_labels_are_readable_over_light_and_dark_photos() {
        for (dark in listOf(false, true)) {
            val base = diaryColors(dark)
            val sheet = base.sheetColors(dark)
            val mode = if (dark) "다크" else "라이트"
            for (photo in listOf(Color.Black, Color.White)) {
                val background = base.sheetTint(dark).compositeOver(photo)
                assertReadable(mode, "시트 제목", sheet.textPrimary, background)
                assertReadable(mode, "시트 설명", sheet.textSecondary, background)
                assertReadable(mode, "삭제", sheet.danger, background)
                assertReadable(mode, "텍스트 버튼", sheet.accentText, background)
            }
            assertReadable(mode, "날씨 칩", sheet.textPrimary, sheet.sunken)
            assertReadable(mode, "선택한 날씨", sheet.accentText, sheet.selected)
            assertReadable(mode, "기간 선택", sheet.textSecondary, sheet.sunken)
        }
    }

    // 공유 이미지: 글자는 배경 위, 기분 없는 날 체크는 원 위
    @Test
    fun share_backgrounds_are_readable() {
        for (share in DiaryShareBackground.entries) {
            assertReadable("공유", "${share.id} text", share.text, share.background)
            assertReadable("공유", "${share.id} textSecondary", share.textSecondary, share.background)
            assertReadable("공유", "${share.id} check/noMood", share.check, share.noMood)
        }
    }
}
