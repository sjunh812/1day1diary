package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 탭 상단 바 왼쪽의 상태 칩(`docs/design.md` 상태 칩). 연속 기록 칩과 배지 칩이 같이 씀
 * 유리 44 · 왼쪽 14 · 오른쪽 16 · 그림과 글 사이 6 · 터치 높이 48
 * [artMargin]은 앞 그림 칸 안의 투명한 좌우 여백. 그만큼 그림 양옆을 덜 띄움
 * [hasNews]면 오른쪽 위 모서리에 N 표시. 칩 폭은 그대로. 화면 읽기 말은 [contentDescription]에 넣음
 * [scale]은 튀는 움직임용. 그리기 단계에서만 읽음
 */
@Composable
fun DiaryStatusChip(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artMargin: Dp = EMOJI_MARGIN,
    hasNews: Boolean = false,
    scale: () -> Float = { 1f },
    content: @Composable RowScope.() -> Unit
) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val glyph = remember { Path() }
    // 누르는 곳은 높이 48, 보이는 유리는 44. 폭은 칩 그대로(DiaryChip과 같음)
    Box(
        modifier
            // 글꼴에 따라 숫자와 단위 사이를 줄바꿈 자리로 세더라도 한 줄 폭을 확보
            .width(IntrinsicSize.Max)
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
                .heightIn(min = GlassHeight)
                .graphicsLayer {
                    scaleX = scale()
                    scaleY = scale()
                }
                .diaryGlassPress(interaction, CircleShape) { if (hasNews) drawNewMark(glyph, colors.accent, colors.onAccent) }
                .diaryGlass(CircleShape, colors.surface)
                .padding(start = DiarySpacing.x3_5 - artMargin, end = DiarySpacing.x4),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5 - artMargin),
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

/** 상태 칩 글. 고르는 칩이 아니라 상태 표시라 한 단계 낮춤 */
@Composable
fun DiaryStatusChipText(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style = statusChipTextStyle(),
        maxLines = 1,
        softWrap = false
    )
}

/** 상태 칩 글자. 숫자가 굴러가는 연속 기록 칩도 같은 꼴 */
@Composable
@ReadOnlyComposable
internal fun statusChipTextStyle(): TextStyle = DiaryTheme.typography.captionStrong.copy(color = DiaryTheme.colors.textSecondary)

/** 🔥 이모지 칸 안의 좌우 여백(갤럭시·아이폰 실측) */
private val EMOJI_MARGIN = 1.5.dp
private val EMOJI_SIZE = 14.sp
private val EMOJI_LINE = 16.sp
