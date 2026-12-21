package org.sjhstudio.diary.feature.badge

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlin.math.sqrt
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize

private val SQRT_2 = sqrt(2f)

/**
 * 배지 그림 칸에 새 배지 점을 얹음. 그림 오른쪽 위 45°에서 그림 끝에 붙고, [gap]을 주면 그만큼 띄움
 * 그림마다 테 크기가 달라 칸 모서리가 아니라 그림이 닿는 끝 [reach]에서 잼
 */
internal fun Modifier.freshBadgeDot(reach: Float, color: Color, gap: Dp = Dp.Hairline): Modifier = drawWithContent {
    drawContent()
    val radius = DiaryBadgeSize.freshDot.toPx() / 2
    val along = (size.width * reach + gap.toPx() + radius) / SQRT_2
    drawCircle(color, radius, Offset(center.x + along, center.y - along))
}
