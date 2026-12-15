package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 탭 상단 바 왼쪽의 상태 칩(`docs/design.md` 상태 칩). 연속 기록 칩과 배지 칩이 같이 씀
 * 32 · 왼쪽 [startInset], 오른쪽 12 · 그림과 글 사이 4 · full · `sunken` · 터치 높이 48
 * [dot]은 오른쪽 위 둥근 모서리에 걸친 새 소식 점. 바탕색 테두리로 칩과 나뉨. 칩 폭은 그대로
 * [scale]은 튀는 움직임용. 그리기 단계에서만 읽음
 */
@Composable
fun DiaryStatusChip(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Boolean = false,
    startInset: Dp = EMOJI_INSET,
    scale: () -> Float = { 1f },
    content: @Composable RowScope.() -> Unit
) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    // 누르는 곳은 높이 48, 보이는 칩은 32. 폭은 칩 그대로(DiaryChip과 같음)
    Box(
        modifier
            .heightIn(min = DiarySpacing.minTouchTarget)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            Modifier
                .heightIn(min = CHIP_HEIGHT)
                .graphicsLayer {
                    scaleX = scale()
                    scaleY = scale()
                }
                .diaryPress(interaction, colors.textPrimary, DiaryShapes.full)
                // 누름 효과 안쪽이라 칩과 함께 줄고, 자르기 바깥이라 모서리에 걸침
                .cornerDot(colors.accent.takeIf { dot }, ring = colors.canvas)
                .clip(DiaryShapes.full)
                .background(colors.sunken)
                .padding(start = startInset, end = DiarySpacing.x3),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** 점 가운데를 둥근 모서리 곡선의 45도 자리에 둠. 큰 글자로 칩이 높아져도 곡선을 따라감 */
private fun Modifier.cornerDot(color: Color?, ring: Color): Modifier = if (color == null) {
    this
} else {
    drawWithContent {
        drawContent()
        val inset = size.height / 2 * (1 - COS_45)
        val center = Offset(size.width - inset, inset)
        val radius = DiaryBadgeSize.chipDot.toPx() / 2
        drawCircle(ring, radius + DiaryBadgeSize.chipDotRing.toPx(), center)
        drawCircle(color, radius, center)
    }
}

/** 상태 칩 앞 이모지. 14 */
@Composable
fun DiaryStatusChipEmoji(emoji: String, modifier: Modifier = Modifier) {
    BasicText(emoji, modifier, style = DiaryTheme.typography.captionStrong.copy(fontSize = EMOJI_SIZE, lineHeight = EMOJI_LINE))
}

/** 상태 칩 글 */
@Composable
fun DiaryStatusChipText(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style = DiaryTheme.typography.captionStrong.copy(color = DiaryTheme.colors.textSecondary),
        maxLines = 1,
        softWrap = false
    )
}

private const val COS_45 = 0.7071f
private val CHIP_HEIGHT = 32.dp

/** 이모지 자체 여백이 있어 왼쪽은 10(DiaryChip 아이콘 쪽과 같음) */
private val EMOJI_INSET = 10.dp
private val EMOJI_SIZE = 14.sp
private val EMOJI_LINE = 16.sp
