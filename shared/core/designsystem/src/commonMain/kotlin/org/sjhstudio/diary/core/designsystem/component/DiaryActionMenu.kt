package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryRadius
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalDiaryColors

/** 화면 밀도와 관계없이 시트와 메뉴에 한 픽셀만 긋는다. */
@Composable
fun DiaryActionDivider(modifier: Modifier = Modifier) {
    val thickness = with(LocalDensity.current) { 1.toDp() }
    Spacer(modifier.fillMaxWidth().height(thickness).background(DiaryTheme.colors.modalLine))
}

/** 누른 항목 아래에 자리가 없으면 위로 연다. 가로 화면에서 자리가 모자라면 메뉴 안에서 스크롤한다. */
@Composable
fun DiaryActionMenu(onDismiss: () -> Unit, endInset: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    val glass = if (rememberOpaqueGlass()) null else LocalWindowGlass.current
    val base = DiaryTheme.colors
    val colors = remember(base, glass) { if (glass == null) base else base.sheetColors(glass.dark) }
    val tint = base.menuTint(glass?.dark == true)
    val gap = with(LocalDensity.current) { DiarySpacing.x2.roundToPx() }
    val inset = with(LocalDensity.current) { endInset.roundToPx() }
    val margin = with(LocalDensity.current) { DiarySpacing.x5.roundToPx() }
    val position = remember(gap, inset, margin) { ActionMenuPosition(gap, inset, margin) }
    val maxWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } - DiarySpacing.x5 * 2
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Column(
            Modifier
                // 큰 글자와 긴 언어에서 낱말이 쪼개지지 않게 가장 긴 줄만큼 넓힘
                .widthIn(min = MenuMinWidth, max = maxWidth)
                .width(IntrinsicSize.Max)
                .menuEntrance { position.above }
                .modalGlass(glass, DiaryRadius.r28, tint)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DiarySpacing.x5, vertical = DiarySpacing.x2)
        ) {
            CompositionLocalProvider(LocalDiaryColors provides colors) { content() }
        }
    }
}

private val MenuMinWidth = 232.dp

internal fun DiaryColors.menuTint(dark: Boolean) = if (dark) sheetTint(true) else surface.copy(alpha = 0.95f)

@Composable
internal fun Modifier.menuEntrance(above: () -> Boolean = { false }): Modifier {
    if (LocalReduceMotion.current) return this

    val layoutDirection = LocalLayoutDirection.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(DiaryMotion.MENU_MILLIS, easing = DiaryMotion.decelerate))
    }
    // 그림자까지 한 번에 흐려지게 레이어에만 여백을 줌. 팝업 위치와 터치 영역은 그대로 둠
    return this
        .layout { measurable, constraints ->
            val edge = GlassShadowSpace.roundToPx()
            val layer = measurable.measure(constraints.offset(edge * 2, edge * 2))
            layout(layer.width - edge * 2, layer.height - edge * 2) { layer.place(-edge, -edge) }
        }
        .graphicsLayer {
            val edge = GlassShadowSpace.toPx()
            val x = edge / size.width
            val y = edge / size.height
            transformOrigin = TransformOrigin(if (layoutDirection == LayoutDirection.Ltr) 1f - x else x, if (above()) 1f - y else y)
            alpha = progress.value
            scaleX = lerp(DiaryMotion.MENU_FROM, 1f, progress.value)
            scaleY = scaleX
        }
        .padding(GlassShadowSpace)
}

internal class ActionMenuPosition(private val gap: Int, private val endInset: Int = 0, private val margin: Int = 0) :
    PopupPositionProvider {
    var above by mutableStateOf(false)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.right - endInset - popupContentSize.width
        } else {
            anchorBounds.left + endInset
        }
        val below = anchorBounds.bottom + gap
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        above = below > maxY && anchorBounds.top > windowSize.height - anchorBounds.bottom
        val y = if (above) anchorBounds.top - gap - popupContentSize.height else below
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val gutter = margin.coerceAtMost(maxX / 2)
        return IntOffset(x.coerceIn(gutter, maxX - gutter), y.coerceIn(0, maxY))
    }
}
