package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.contrast

/**
 * 쓰기 버튼(`docs/design.md` 쓰기 버튼)
 * 원형 56 · 브랜드색 유리 · 화면 끝 20 · 탭 위 16
 */
@Composable
fun DiaryWriteButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val pen = rememberDiaryIconPainter(DiaryIcons.Pen, remember(colors.accent) { colors.writePen() })
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(DiarySpacing.x14)
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            // 유리만 확대하고 펜은 매 순간 그 크기에 맞춰 벡터로 그린다.
            .diaryGlassPress(interaction, CircleShape) {
                val side = DiaryIconSize.i24.toPx()
                translate(center.x - side / 2, center.y - side / 2) {
                    with(pen) { draw(Size(side, side)) }
                }
            }
            .writeGlass()
    )
}

/** 테마 색이 뿌옇게 바래지 않는 농도 */
internal const val WRITE_TINT = 0.92f

// 사진 위를 지날 때도 펜과 바탕의 대비가 3:1 이상인 쪽을 고른다.
internal fun DiaryColors.writePen(): Color {
    val tint = accent.copy(alpha = WRITE_TINT)
    val light = tint.compositeOver(Color.White)
    val dark = tint.compositeOver(Color.Black)
    val white = contrast(Color.White.toArgb(), light.toArgb())
    val black = contrast(Color.Black.toArgb(), dark.toArgb())
    return if (white >= black) Color.White else Color.Black
}

// 위아래 가장자리 안쪽에만 빛을 얹어 펜과 가운데 색은 그대로 둔다.
internal fun Modifier.writeHighlight(): Modifier = drawWithCache {
    val width = DiarySpacing.hairline.toPx()
    val light = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.24f),
        0.22f to Color.Transparent,
        0.78f to Color.Transparent,
        1f to Color.White.copy(alpha = 0.18f)
    )
    val rim = Stroke(width)
    onDrawBehind { drawCircle(light, radius = size.minDimension / 2 - width * 1.25f, style = rim) }
}
