package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.drop
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 끄는 동안은 견본만 바뀐다. 손을 떼거나 한 칸을 눌렀을 때만 선택을 알린다. */
@Composable
fun DiaryStepSlider(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    preview: @Composable (Int) -> Unit,
    modifier: Modifier = Modifier,
    sample: @Composable (Int, Boolean) -> Unit
) {
    val colors = DiaryTheme.colors
    val slide = rememberPillSlide(labels.size, selected, DiarySpacing.x1, { if (it != selected) onSelect(it) }, LocalReduceMotion.current)
    val current by remember(slide) { derivedStateOf { slide.previewIndex } }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(slide) {
        snapshotFlow { slide.previewIndex }.drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
    val opaque = rememberOpaqueGlass()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DiarySpacing.x6)) {
        preview(current)
        Row(
            Modifier.fillMaxWidth()
                .slideSideways(slide, LocalLayoutDirection.current == LayoutDirection.Rtl)
                .drawBehind { drawSteps(slide, labels.size, colors, opaque) }
                .padding(horizontal = slide.inset)
                .selectableGroup()
        ) {
            labels.forEachIndexed { index, label ->
                val active = index == current
                val interaction = remember { MutableInteractionSource() }
                Column(
                    Modifier
                        .weight(1f)
                        .diaryPress(interaction, colors.textPrimary)
                        .selectable(
                            selected = selected == index,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            if (index != selected) onSelect(index)
                        }
                        .padding(horizontal = DiarySpacing.x2, vertical = StepPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.height(DiarySpacing.x10).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        sample(index, active)
                    }
                    Spacer(Modifier.height(DiarySpacing.x8))
                    val style = DiaryTheme.typography.micro.copy(
                        color = if (active) colors.accentText else colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    BasicText(label, style = style, autoSize = shrinkToFit(style, LABEL_MIN_SCALE))
                }
            }
        }
    }
}

private val StepPadding = DiarySpacing.x2

// 기기 글자 크기를 200%로 키워도 긴 이름("Pequeño")이 칸 안에서 쪼개지지 않음
private const val LABEL_MIN_SCALE = 0.4f

private fun DrawScope.drawSteps(slide: PillSlide, count: Int, colors: DiaryColors, opaque: Boolean) {
    val step = (size.width - slide.inset.toPx() * 2) / count
    val y = (StepPadding + DiarySpacing.x10 + DiarySpacing.x8 / 2).toPx()
    val left = slide.inset.toPx() + step / 2
    val right = size.width - left
    val rtl = layoutDirection == LayoutDirection.Rtl
    val handle = Offset(slide.bounds(size, layoutDirection, this).center.x, y)
    val line = DiarySpacing.x1.toPx()
    drawLine(colors.lineStrong, Offset(left, y), Offset(right, y), line, StrokeCap.Round)
    drawLine(colors.accentIcon, Offset(if (rtl) right else left, y), handle, line, StrokeCap.Round)
    repeat(count) {
        val x = left + it * step
        val filled = stepFilled(x, handle.x, line, rtl)
        drawCircle(if (filled) colors.accentIcon else colors.lineStrong, line, Offset(x, y))
    }
    val width = DiarySpacing.x10.toPx() + slide.grow * DiarySpacing.x2.toPx()
    val height = DiarySpacing.x6.toPx() + slide.grow * DiarySpacing.x1.toPx()
    glassHandle(handle, Size(width, height), if (opaque) colors.raised else colors.raised.copy(alpha = 0.62f))
}

// 손잡이가 점의 중심을 살짝 지나갔다 돌아와도 닿은 점은 계속 칠함
internal fun stepFilled(x: Float, handle: Float, radius: Float, rtl: Boolean): Boolean =
    if (rtl) x + radius >= handle else x - radius <= handle

/** 색상 띠와 글자 크기 막대 위에 놓는 손잡이. 가운데는 비워 두고 가장자리에만 빛을 그린다. */
internal fun DrawScope.glassHandle(center: Offset, extent: Size, tint: Color) {
    val origin = center - Offset(extent.width / 2, extent.height / 2)
    val radius = CornerRadius(extent.height / 2)
    val edge = DiarySpacing.hairline.toPx()
    drawRoundRect(Color.Black.copy(alpha = 0.12f), origin + Offset(0f, edge), extent, radius, style = Stroke(edge * 2))
    drawRoundRect(tint, origin, extent, radius)
    val shine = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.55f)),
        startY = origin.y,
        endY = origin.y + extent.height
    )
    drawRoundRect(shine, origin, extent, radius, style = Stroke(edge))
}
