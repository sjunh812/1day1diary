package org.sjhstudio.diary.core.widget

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.MoodFaceBitmaps

/**
 * 기분 색을 채운 카드의 큰 그림
 * [face]는 원까지 있다고 볼 때의 기본 얼굴, [art]는 테마 그림의 칸
 */
enum class WidgetPortrait(val face: Dp, val art: Dp) {
    SMALL(face = 120.dp, art = 90.dp),
    MEDIUM(face = 156.dp, art = 96.dp)
}

suspend fun MoodFaceBitmaps.portrait(mood: Mood, portrait: WidgetPortrait): ImageBitmap = portrait(mood, portrait.face, portrait.art)
