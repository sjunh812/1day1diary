package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiaryStateAlpha
import org.sjhstudio.diary.core.designsystem.theme.LocalDiaryColors

// 토스 앱 누름 영상에서 잰 값(`docs/design.md` 상태)
private const val SHRINK_RATIO = 0.04f
private const val LIGHT_MILLIS = 75
private const val SPREAD_MILLIS = 180
private const val FADE_MILLIS = 150

/** 면이 퍼지기 시작하는 크기(다 퍼진 원의 몇 배) */
private const val SPREAD_FROM = 0.6f

// 유리는 반대로 커짐. 긴 변이 이만큼 늘고 짧은 변은 같은 비율. 애플 일기 앱에서 잰 값(`docs/design.md` 상태)
private val GlassGrow = 16.dp

// 면 전체가 밝아지는 빛과 누른 위치에 더해지는 빛
private const val GLASS_LIGHT = 0.1f
private const val GLASS_GLOW = 0.25f
private const val GLASS_HOVER = 0.08f

/** 누른 위치의 빛이 퍼지는 거리(유리 짧은 변의 몇 배) */
private const val GLOW_REACH = 1.6f
private val FocusGap = 2.dp
private val FocusWidth = 3.dp

// 튕기지 않는 스프링. 원래보다 커졌다 줄면 덜컥거려 보임
private val PressSpring = spring<Float>(stiffness = 1200f)
private val ReleaseSpring = spring<Float>(stiffness = 800f)

// 움직이는 동안 그림 한 장에 담을 바깥 여유(그림자)
private val PictureMargin = 24.dp

/**
 * 누름 효과(`docs/design.md` 상태)
 * 옅은 면(`color` 4%, 가리키면 3%)이 가운데에서 [shape] 끝까지 퍼지고 0.96배로 줄었다가
 * 손을 떼면 면이 옅어지며 부드럽게 되돌아옴(토스와 같음)
 * '동작 줄이기'면 크기와 퍼짐 없이 면만 켜짐
 *
 * 칠한 면까지 같이 줄도록 `clip`·`background`보다 앞에 달고, 누르기는 같은 [interactionSource]의
 * `clickable(indication = null)`이 받음
 */
fun Modifier.diaryPress(interactionSource: InteractionSource, color: Color, shape: Shape = DiaryShapes.r12): Modifier =
    this then DiaryPressElement(interactionSource, color, shape, PressLook.Solid) {}

/**
 * 떠 있는 유리의 누름 효과(`docs/design.md` 상태)
 * 누르면 커지면서 면이 밝아지고(누른 위치가 더 밝음) 떼면 되돌아옴. 어두운 면은 깔지 않음
 * '동작 줄이기'면 커지지 않고 밝아지기만 함([LocalReduceMotion])
 * [onTop]은 함께 커지지만 밝아진 면에 덮이지 않는 그림(글쓰기 버튼 아이콘)
 */
internal fun Modifier.diaryGlassPress(interactionSource: InteractionSource, shape: Shape, onTop: DrawScope.() -> Unit = {}): Modifier =
    this then DiaryPressElement(interactionSource, Color.White, shape, PressLook.Glass, onTop)

/** 유리 묶음 안 버튼 하나. 누름은 묶음 전체가 보이고 여기서는 포커스와 가리킴만 그림 */
internal fun Modifier.diaryGlassPartFocus(interactionSource: InteractionSource, color: Color, shape: Shape): Modifier =
    this then DiaryPressElement(interactionSource, color, shape, PressLook.FocusOnly) {}

/** 기기의 '동작 줄이기'. 앱 뿌리가 설정을 지켜보며 넣음 */
val LocalReduceMotion = staticCompositionLocalOf { false }

private enum class PressLook { Solid, Glass, FocusOnly }

/**
 * 보이는 크기대로 자리를 차지하고 누르는 곳만 넓힘
 * 작은 부품의 터치 영역을 48로 넓혀도 옆 내용과의 간격은 규격 그대로
 * 이 수식어 뒤에 `clickable`을 달고, 그 안쪽에 같은 값만큼 패딩을 줘 보이는 면을 제자리에 둠
 */
fun Modifier.diaryTouchOutset(horizontal: Dp = Dp.Hairline, vertical: Dp = Dp.Hairline): Modifier =
    diaryTouchOutset(horizontal, top = vertical, bottom = vertical)

/** 위아래를 다르게 넓힘. 바로 위에 누르는 것이 있으면 아래로 더 넓혀 48을 채움 */
fun Modifier.diaryTouchOutset(horizontal: Dp, top: Dp, bottom: Dp): Modifier = layout { measurable, constraints ->
    val sides = horizontal.roundToPx()
    val above = top.roundToPx()
    val ends = above + bottom.roundToPx()
    val placeable = measurable.measure(constraints.offset(sides * 2, ends))
    layout(placeable.width - sides * 2, placeable.height - ends) { placeable.placeRelative(-sides, -above) }
}

/** 누르는 칸 전체가 터치를 받고, 누른 칸에만 효과를 만든다. */
data class DiaryCellPress(
    val ink: () -> Color,
    val shape: Shape,
    val horizontalPadding: Dp = Dp.Hairline,
    val diameter: Dp = Dp.Unspecified
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatingNode =
        DiaryPressNode(interactionSource, Color.Unspecified, shape, PressLook.Solid, {}, this)
}

private inline fun DrawScope.pressArea(cell: DiaryCellPress?, draw: DrawScope.() -> Unit) {
    when {
        cell == null -> draw()

        cell.diameter == Dp.Unspecified -> inset(cell.horizontalPadding.roundToPx().toFloat(), 0f, draw)

        else -> {
            val side = minOf(cell.diameter.roundToPx().toFloat(), size.minDimension)
            inset((size.width - side) / 2, (size.height - side) / 2, draw)
        }
    }
}

private data class DiaryPressElement(
    val interactionSource: InteractionSource,
    val color: Color,
    val shape: Shape,
    val look: PressLook,
    val onTop: DrawScope.() -> Unit
) : ModifierNodeElement<DiaryPressNode>() {
    override fun create(): DiaryPressNode = DiaryPressNode(interactionSource, color, shape, look, onTop)

    override fun update(node: DiaryPressNode) = node.update(interactionSource, color, shape, look, onTop)

    override fun InspectorInfo.inspectableProperties() {
        name = "diaryPress"
    }
}

/** 누르면 밝아지고 커지거나 줄었다가, 떼면 돌아오는 움직임 */
private class PressMotion {
    private val light = Animatable(0f)
    private val size = Animatable(0f)
    private val reach = Animatable(SPREAD_FROM)
    private var lighting: Job? = null
    private var releasing: Job? = null

    val pressed: Float get() = light.value

    /** 면이 퍼진 정도. 1이면 끝까지 */
    val spread: Float get() = reach.value
    val stretch: Float get() = size.value
    val isMoving: Boolean get() = pressed != 0f || stretch != 0f

    fun press(scope: CoroutineScope, onFrame: () -> Unit) {
        releasing?.cancel()
        lighting = scope.launch { light.animateTo(1f, tween(LIGHT_MILLIS, easing = LinearEasing)) { onFrame() } }
        scope.launch { size.animateTo(1f, PressSpring) { onFrame() } }
        scope.launch {
            reach.snapTo(SPREAD_FROM)
            reach.animateTo(1f, tween(SPREAD_MILLIS)) { onFrame() }
        }
    }

    fun release(scope: CoroutineScope, onFrame: () -> Unit) {
        val lit = lighting
        releasing =
            scope.launch {
                // 톡 치고 바로 떼도 누른 모습이 보이게 면이 다 켜진 뒤 돌아옴
                lit?.join()
                launch { size.animateTo(0f, ReleaseSpring) { onFrame() } }
                light.animateTo(0f, tween(FADE_MILLIS, easing = LinearEasing)) { onFrame() }
            }
    }
}

/** 누른 위치만 알림. 터치는 가로채지 않음 */
private class FingerNode(private val onMove: (Offset) -> Unit) :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial) pointerEvent.changes.firstOrNull { it.pressed }?.let { onMove(it.position) }
    }

    override fun onCancelPointerInput() = Unit
}

/**
 * 누르는 동안의 내용을 담는 그림 한 장. 크기를 바꾸는 쪽은 이 그림만 늘이고 줄임
 * 그대로 줄이면 Android가 배율마다 글자를 픽셀에 새로 맞춰 글자가 계단처럼 커지고 좌우로 흔들림
 * 커질 때는 다 커진 크기([detail]배)로 담아 번지지 않게 함
 */
private class PressPicture {
    private var layer: GraphicsLayer? = null

    fun draw(scope: ContentDrawScope, graphics: GraphicsContext, detail: Float = 1f) = with(scope) {
        val picture = layer ?: graphics.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            layer = it
        }
        // 다 커졌을 때 그림이 픽셀에 딱 맞게 놓을 자리. 어긋나면 다시 번짐
        val margin = PictureMargin.toPx() * detail
        val corner = center * (1f - detail)
        val origin = Offset(floor(corner.x - margin), floor(corner.y - margin))
        val end = Offset(size.width, size.height) - corner + Offset(margin, margin) - origin
        picture.record(IntSize(ceil(end.x).toInt(), ceil(end.y).toInt())) {
            translate(corner.x - origin.x, corner.y - origin.y) {
                scale(detail, pivot = Offset.Zero) { scope.drawContent() }
            }
        }
        scale(1f / detail, pivot = center) { translate(origin.x, origin.y) { drawLayer(picture) } }
    }

    fun release(graphics: GraphicsContext) {
        layer?.let(graphics::releaseGraphicsLayer)
        layer = null
    }
}

private class DiaryPressNode(
    private var interactionSource: InteractionSource,
    private var color: Color,
    private var shape: Shape,
    private var look: PressLook,
    private var onTop: DrawScope.() -> Unit,
    private val cell: DiaryCellPress? = null
) : DelegatingNode(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    // 달력의 42칸처럼 한꺼번에 뜨는 버튼은 실제로 누른 칸만 애니메이션을 만듦
    private var motion: PressMotion? = null
    private var hovered = false
    private var focused = false

    /** 누른 위치. 키보드로 누르면 없어서 가운데를 밝힘 */
    private var touch = Offset.Unspecified
    private var collecting: Job? = null
    private val picture = PressPicture()
    private val spreadPath by lazy(LazyThreadSafetyMode.NONE) { Path() }

    // 누른 위치가 밝아지는 유리만 터치를 봄. 나머지까지 보면 겹쳐 둔 그림이 아래 칸의 터치를 막음
    private var finger: FingerNode? = fingerFor(look)

    private fun fingerFor(look: PressLook): FingerNode? = if (look == PressLook.Glass) delegate(FingerNode(::follow)) else null

    private fun follow(position: Offset) {
        touch = position
        if (motion?.isMoving == true) invalidateDraw()
    }

    fun update(source: InteractionSource, color: Color, shape: Shape, look: PressLook, onTop: DrawScope.() -> Unit) {
        this.color = color
        this.shape = shape
        if (look != this.look) {
            this.look = look
            finger?.let(::undelegate)
            finger = fingerFor(look)
        }
        this.onTop = onTop
        if (source != interactionSource) {
            interactionSource = source
            if (isAttached) collect()
        }
        invalidateDraw()
    }

    // 화면을 바꿔 옮겨 붙으면(탭 바) 도중에 멈춘 효과를 마저 끝냄
    override fun onAttach() {
        collect()
        motion?.takeIf { it.isMoving }?.release(coroutineScope, ::invalidateDraw)
    }

    override fun onDetach() {
        hovered = false
        focused = false
        picture.release(requireGraphicsContext())
    }

    // 목록에서 다른 줄로 다시 쓰일 때 줄어든 채로 나오지 않게 되돌림
    override fun onReset() {
        motion = null
    }

    private fun collect() {
        collecting?.cancel()
        collecting =
            coroutineScope.launch {
                val presses = mutableListOf<PressInteraction.Press>()
                fun release(press: PressInteraction.Press) {
                    presses.remove(press)
                    if (presses.isEmpty()) motion?.release(coroutineScope, ::invalidateDraw)
                }
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            presses += interaction
                            val active = motion ?: PressMotion().also { motion = it }
                            active.press(coroutineScope, ::invalidateDraw)
                        }

                        is PressInteraction.Release -> release(interaction.press)

                        is PressInteraction.Cancel -> release(interaction.press)

                        is HoverInteraction.Enter -> hovered = true

                        is HoverInteraction.Exit -> hovered = false

                        is FocusInteraction.Focus -> focused = true

                        is FocusInteraction.Unfocus -> focused = false

                        else -> return@collect
                    }
                    invalidateDraw()
                }
            }
    }

    override fun ContentDrawScope.draw() {
        val amount = motion?.pressed ?: 0f
        val squeeze = motion?.stretch ?: 0f
        val hover = if (hovered) DiaryStateAlpha.HOVERED else 0f
        if (amount == 0f && squeeze == 0f && hover == 0f) {
            picture.release(requireGraphicsContext())
            drawContent()
            if (focused) pressArea(cell) { drawFocusRing() }
            onTop()
            return
        }
        when (look) {
            PressLook.Solid -> drawShrunk(amount, squeeze, hover)

            PressLook.Glass -> drawGrown(amount, squeeze, if (hovered) GLASS_HOVER else 0f)

            PressLook.FocusOnly -> {
                drawContent()
                if (focused) drawFocusRing()
                drawOutline(shape.createOutline(size, layoutDirection, this), color, alpha = hover)
            }
        }
    }

    private fun ContentDrawScope.drawShrunk(amount: Float, squeeze: Float, hover: Float) {
        val still = currentValueOf(LocalReduceMotion)
        scale(if (still) 1f else 1f - SHRINK_RATIO * squeeze, pivot = center) {
            picture.draw(this@drawShrunk, requireGraphicsContext())
            pressArea(cell) {
                val color = cell?.ink?.invoke() ?: color
                if (focused) drawFocusRing()
                val outline = shape.createOutline(size, layoutDirection, this)
                // 누르는 동안 가리킴 면은 누름 면으로 바뀜
                if (hover > 0f) drawOutline(outline, color, alpha = hover * (1f - amount))
                spreadPath.rewind()
                spreadPath.addOval(Rect(center, hypot(size.width, size.height) / 2 * if (still) 1f else motion?.spread ?: 1f))
                clipPath(spreadPath) { drawOutline(outline, color, alpha = DiaryStateAlpha.PRESSED * amount) }
            }
            onTop()
        }
    }

    private fun ContentDrawScope.drawGrown(amount: Float, stretch: Float, hover: Float) {
        val still = currentValueOf(LocalReduceMotion)
        val ratio = if (still) 0f else GlassGrow.toPx() / max(size.width, size.height)
        scale(1f + ratio * stretch, pivot = center) {
            picture.draw(this@drawGrown, requireGraphicsContext(), detail = 1f + ratio)
            if (focused) drawFocusRing()
            val outline = shape.createOutline(size, layoutDirection, this)
            val glow =
                Brush.radialGradient(
                    listOf(color, color.copy(alpha = 0f)),
                    center = if (touch.isSpecified) touch else center,
                    radius = size.minDimension * GLOW_REACH
                )
            drawOutline(outline, color, alpha = GLASS_LIGHT * amount)
            drawOutline(outline, glow, alpha = max(hover, GLASS_GLOW * amount))
            onTop()
        }
    }

    /** 하드웨어 키보드로 옮겨 다닐 때 지금 자리 표시. 터치에서는 포커스가 생기지 않아 안 보임 */
    private fun DrawScope.drawFocusRing() {
        val gap = FocusGap.toPx()
        val outline = shape.createOutline(Size(size.width + gap * 2, size.height + gap * 2), layoutDirection, this)
        // 누름 면 색이 아니라 브랜드색(`docs/design.md` 포커스)
        val accent = currentValueOf(LocalDiaryColors).accent
        translate(-gap, -gap) { drawOutline(outline, accent, style = Stroke(FocusWidth.toPx())) }
    }
}
