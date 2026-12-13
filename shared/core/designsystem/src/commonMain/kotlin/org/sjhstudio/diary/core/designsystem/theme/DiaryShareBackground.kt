package org.sjhstudio.diary.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * 공유 이미지 배경(`docs/design.md` 색 `share/<id>`, 스펙 016 FR-007)
 * 테마와 상관없이 늘 같은 값. 앱 화면에는 쓰지 않음
 * [noMood]는 기분 없는 날 원·칸: 배경과 색상·채도가 같고 밝기만 4% 낮춤(밤은 6% 높임)
 * [check]는 그 원 안의 체크: 배경과 같은 빛깔을 진하게 내려 원과 5:1(밤은 밝게 올림)
 */
@Immutable
data class DiaryShareBackground(
    val id: String,
    val background: Color,
    val noMood: Color,
    val check: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color
) {
    /** 연속 밖 달 칸과 막대 바탕. 배경과 [noMood] 가운데라 기분 없는 칸과 갈림 */
    val empty: Color get() = lerp(background, noMood, EMPTY_MIX)

    companion object {
        val Lavender = light(id = "lavender", background = Color(0xFFF6F3FF), noMood = Color(0xFFE7DFFF), check = Color(0xFF66538E))
        val Paper = light(id = "paper", background = Color(0xFFF9F5EC), noMood = Color(0xFFF4EDDC), check = Color(0xFF7A6021))
        val Apricot = light(id = "apricot", background = Color(0xFFFFF3EB), noMood = Color(0xFFFFE7D7), check = Color(0xFF8D502F))
        val Blossom = light(id = "blossom", background = Color(0xFFFDF2F6), noMood = Color(0xFFFAE0EA), check = Color(0xFF8F4965))
        val Sage = light(id = "sage", background = Color(0xFFF1F7EF), noMood = Color(0xFFE5F0E1), check = Color(0xFF436A35))
        val Mist = light(id = "mist", background = Color(0xFFF1F6FB), noMood = Color(0xFFE1ECF6), check = Color(0xFF24648F))
        val Night =
            DiaryShareBackground(
                id = "night",
                background = Color(0xFF262A31),
                noMood = Color(0xFF333942),
                check = Color(0xFFA7B4C4),
                text = DarkDiaryColors.textPrimary,
                textSecondary = DarkDiaryColors.textSecondary,
                textTertiary = DarkDiaryColors.textTertiary
            )

        /** 고르는 순서 */
        val entries: List<DiaryShareBackground> = listOf(Lavender, Paper, Apricot, Blossom, Sage, Mist, Night)

        private const val EMPTY_MIX = 0.5f

        // 글자는 앱 테마의 글자색(밤은 다크)
        private fun light(id: String, background: Color, noMood: Color, check: Color) = DiaryShareBackground(
            id = id,
            background = background,
            noMood = noMood,
            check = check,
            text = LightDiaryColors.textPrimary,
            textSecondary = LightDiaryColors.textSecondary,
            textTertiary = LightDiaryColors.textTertiary
        )
    }
}
