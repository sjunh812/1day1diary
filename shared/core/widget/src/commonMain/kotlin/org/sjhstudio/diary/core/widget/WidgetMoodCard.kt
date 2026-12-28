package org.sjhstudio.diary.core.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.ui.faceLine
import org.sjhstudio.diary.core.ui.isDark
import org.sjhstudio.diary.core.ui.of

/**
 * 기분 색을 채운 카드의 색
 * 기본 얼굴은 진한 기분 색 위에 눈과 입만, 테마 그림은 같은 색에 모양이 묻혀 옅은 색 위에 통째로 둠
 */
object WidgetMoodCard {
    fun background(colors: DiaryColors, look: ShownMoodLook, mood: Mood): Color {
        val color = colors.mood.of(mood)
        if (look.theme == MoodTheme.BASIC) return color
        return color.copy(alpha = if (isDark(colors.canvas)) DARK_TINT else LIGHT_TINT).compositeOver(colors.surface)
    }

    /** 카드 위의 글자 */
    fun content(colors: DiaryColors, look: ShownMoodLook, mood: Mood): Color =
        if (look.theme == MoodTheme.BASIC) mood.faceLine else colors.textPrimary

    private const val LIGHT_TINT = 0.4f
    private const val DARK_TINT = 0.28f
}
