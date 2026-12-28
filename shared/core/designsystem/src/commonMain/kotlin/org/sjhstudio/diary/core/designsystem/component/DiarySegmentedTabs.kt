package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale

private const val HANDLE_SHADOW = 0.5f
private val HandleOutset = 6.dp

/**
 * 기간 고르기 같은 탭 한 줄(`docs/design.md` 탭 한 줄)
 * 높이 48, 바탕 `sunken`, 고른 칸은 옅은 그림자를 띄운 `raised` 캡슐
 * 칸은 폭을 고르게 나누고, 위아래 4를 띄운 고른 표시가 40이어도 누르는 곳은 줄 높이 전체
 * 누르면 고른 표시가 그 칸으로 미끄러지고, 잡고 옆으로 밀면 떠올라 손가락을 따라가다 뗀 칸을 고름(iOS 구간 선택과 같음)
 */
@Composable
fun DiarySegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val slide = rememberPillSlide(labels.size, selected, HandleOutset, onSelect, LocalReduceMotion.current)
    val cells = rememberHazeState()
    val interactions = remember(labels.size) { List(labels.size) { MutableInteractionSource() } }
    Box(
        modifier
            .fillMaxWidth()
            // 떠오른 알약이 줄 밖으로 부풀게 자르지 않음
            .background(colors.sunken, CircleShape)
            .slideSideways(slide, LocalLayoutDirection.current == LayoutDirection.Rtl)
    ) {
        Handle(slide)
        Box(Modifier.hazeSource(cells)) {
            Row(
                Modifier
                    .height(IntrinsicSize.Min)
                    .heightIn(min = DiarySpacing.minTouchTarget)
                    .clipToPill(slide, ClipOp.Difference)
                    .padding(horizontal = slide.inset)
                    .selectableGroup()
            ) {
                labels.forEachIndexed { index, label ->
                    SegmentLabel(
                        label,
                        typography.body.copy(color = colors.textSecondary),
                        Modifier
                            .weight(1f)
                            .selectable(index == selected, interactions[index], indication = null, role = Role.Tab) { onSelect(index) }
                            .padding(vertical = DiarySpacing.x1)
                            .diaryPress(interactions[index], colors.textPrimary, CircleShape)
                    )
                }
            }
            // 고른 표시가 지나는 자리만 고른 글자로 보임
            Row(Modifier.matchParentSize().clipToPill(slide, ClipOp.Intersect).padding(horizontal = slide.inset).clearAndSetSemantics {}) {
                labels.forEach { SegmentLabel(it, typography.bodyStrong.copy(color = colors.textPrimary), Modifier.weight(1f)) }
            }
        }
        PillLens(slide, cells, liftedPill(colors.raised), rest = colors.raised)
        // 포커스 테두리가 고른 표시 모양에 잘리지 않게 맨 위에 그림
        Row(Modifier.matchParentSize().padding(horizontal = slide.inset, vertical = DiarySpacing.x1)) {
            interactions.forEach { Box(Modifier.weight(1f).fillMaxHeight().diaryGlassPartFocus(it, Color.Transparent, CircleShape)) }
        }
    }
}

@Composable
private fun BoxScope.Handle(slide: PillSlide) {
    val colors = DiaryTheme.colors
    val shadow = Shadow(DiarySpacing.x2, colors.shadow, offset = DpOffset(Dp.Hairline, DiarySpacing.hairline), alpha = HANDLE_SHADOW)
    Box(
        Modifier.matchParentSize().placeOnPill(slide).dropShadow(CircleShape, shadow).drawBehind {
            drawRoundRect(lerp(colors.raised, liftedPill(colors.raised), slide.grow), cornerRadius = CornerRadius(size.minDimension / 2))
        }
    )
}

/** 칸 하나의 글자. 긴 언어와 큰 글자는 칸에 맞춰 줄임 */
@Composable
private fun SegmentLabel(label: String, style: TextStyle, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().padding(horizontal = DiarySpacing.x1), contentAlignment = Alignment.Center) {
        val fitted = style.limitFontScale()
        BasicText(label, style = fitted, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrinkToFit(fitted))
    }
}
