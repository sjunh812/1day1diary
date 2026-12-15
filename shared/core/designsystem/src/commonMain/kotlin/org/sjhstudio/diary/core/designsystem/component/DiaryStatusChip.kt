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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 탭 상단 바 왼쪽의 상태 칩(`docs/design.md` 상태 칩). 연속 기록 칩과 배지 칩이 같이 씀
 * 32 · 왼쪽 10, 오른쪽 12 · 이모지와 글 사이 4 · full · `sunken` · 터치 높이 48
 * [scale]은 튀는 움직임용. 그리기 단계에서만 읽음
 */
@Composable
fun DiaryStatusChip(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
                .clip(DiaryShapes.full)
                .background(colors.sunken)
                // 이모지 자체 여백이 있어 왼쪽은 10(DiaryChip 아이콘 쪽과 같음)
                .padding(start = 10.dp, end = DiarySpacing.x3),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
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

private val CHIP_HEIGHT = 32.dp
private val EMOJI_SIZE = 14.sp
private val EMOJI_LINE = 16.sp
