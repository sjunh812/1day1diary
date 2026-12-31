package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing

// 미는 동안은 손가락에 바짝 붙음
private val HeldSpring = FloatSpringSpec(dampingRatio = 1f, stiffness = 2500f)

/** 고른 칸 표시가 칸 사이를 옮겨 가고([travel]) 떠오르는([lift]) 빠르기 */
internal enum class PillMotion(
    val travel: FloatSpringSpec,
    val lift: SpringSpec<Float>,
    /** 짧게 눌러도 떠 있는 시간 */
    val minLiftMillis: Long,
    /** 옮겨 가는 빠르기만큼 늘어나고 눌림 */
    val stretches: Boolean
) {
    // iOS 26 탭 바에서 잰 값. 이동 0.4초, 떠오르기 0.25초 스프링
    TabBar(FloatSpringSpec(dampingRatio = 0.9f, stiffness = 247f), spring(stiffness = 632f), minLiftMillis = 250, stretches = true),
    Handle(FloatSpringSpec(dampingRatio = 0.9f, stiffness = 600f), spring(stiffness = 1500f), minLiftMillis = 0, stretches = false)
}

// 1초에 한 칸을 가는 빠르기마다 폭과 높이가 바뀌는 비율. iOS처럼 오른쪽으로 가면 납작해지고 왼쪽으로 가면 둥글어짐
private const val STRETCH_WIDTH = 0.014f
private const val STRETCH_HEIGHT = 0.018f
private const val MAX_STRETCH_SPEED = 20f
private val StretchSpring = FloatSpringSpec(dampingRatio = 0.5f, stiffness = 158f)
private const val STRETCH_ENDED = 0.3f
private const val ARRIVED = 0.001f
private const val STOPPED = 0.01f

// 칸 번호가 정수인 자리는 칸 가운데
private const val CELL_CENTER = 0.5f

/**
 * 고른 칸 표시의 자리와 떠오른 정도([grow])
 * 드래그 중에는 손가락을 따라가고, 손을 떼면 고른 칸으로 이동
 * [vertical]이면 칸이 위에서 아래로 놓임(레일)
 * 쉴 때 칸보다 앞뒤로 [overhang]만큼 넓고, 떠 있는 동안 사방으로 [outset]만큼 더 커짐
 */
internal class PillSlide(
    private val count: Int,
    start: Int,
    private val outset: Dp,
    private val overhang: Dp,
    val vertical: Boolean = false,
    private val motion: PillMotion = PillMotion.Handle
) {
    private var position by mutableFloatStateOf(start.toFloat())
    private var velocity = 0f

    private val stretch = Stretch()
    private val lift = Animatable(0f)
    var rest by mutableIntStateOf(start)
        private set
    private var finger by mutableStateOf<Float?>(null)
    private val goal: Float get() = finger ?: rest.toFloat()
    private val moving: Boolean get() = position != goal || stretch.speed != 0f
    val previewIndex: Int get() = goal.roundToInt()
    private var sliding = false
    private var presses by mutableIntStateOf(0)

    var onSelect: (Int) -> Unit = {}

    val grow: Float get() = lift.value

    /** 칸 줄의 앞뒤 안쪽 여백 */
    val inset: Dp = DiarySpacing.x1 + overhang

    /** 누른 칸으로 떠서 출발. [sliding]이면 손가락에 붙어 따라감 */
    fun hold(at: Float, sliding: Boolean = false) {
        if (finger == null) presses++
        this.sliding = sliding
        finger = at.coerceIn(0f, count - 1f)
    }

    fun settle(at: Int) {
        rest = at
    }

    /** 손을 떼면 [pick] 칸을 고름. null이면 취소라 원래 칸으로 */
    fun release(pick: Int?) {
        if (pick != null) rest = pick
        finger = null
        sliding = false
        if (pick != null) onSelect(pick)
    }

    /**
     * 가는 곳이 프레임마다 바뀌어도 속도를 이어 가며 좇음
     * 바뀔 때마다 `animateTo`를 새로 부르면 늘 첫 프레임에 머물러, 손가락이 움직이는 동안 표시가 멈춤
     */
    suspend fun move(reduceMotion: Boolean) {
        while (true) {
            snapshotFlow { moving }.first { it }
            if (reduceMotion) {
                jump()
                continue
            }
            var last = withFrameNanos { it }
            while (moving) {
                withFrameNanos { now ->
                    step(now - last)
                    last = now
                }
            }
        }
    }

    private fun jump() {
        position = goal
        velocity = 0f
        stretch.stop()
    }

    private fun step(nanos: Long) {
        val goal = goal
        val spring = if (sliding) HeldSpring else motion.travel
        val nextVelocity = spring.getVelocityFromNanos(nanos, position, goal, velocity)
        val next = spring.getValueFromNanos(nanos, position, goal, velocity)
        val arrived = abs(next - goal) < ARRIVED && abs(nextVelocity) < STOPPED
        position = if (arrived) goal else next
        velocity = if (arrived) 0f else nextVelocity
        if (motion.stretches && !vertical) stretch.follow(velocity, nanos)
    }

    /** 누르는 동안 떠오름. 동작 줄이기면 뜨지 않고 고른 칸만 바뀜 */
    suspend fun rise(reduceMotion: Boolean) {
        if (reduceMotion) return lift.snapTo(0f)
        // 한 프레임 안에 눌렀다 떼도 놓치지 않게 누른 횟수를 봄
        snapshotFlow { presses }.drop(1).collectLatest {
            coroutineScope {
                val rising = launch { lift.animateTo(1f, motion.lift) }
                delay(motion.minLiftMillis)
                snapshotFlow { finger }.first { it == null }
                rising.cancel()
            }
            lift.animateTo(0f, motion.lift)
        }
    }

    /** [bar] 안에서 표시가 있는 곳 */
    fun bounds(bar: Size, direction: LayoutDirection, density: Density): Rect = with(density) {
        val cell = cellLength(if (vertical) bar.height else bar.width)
        val at = if (!vertical && direction == LayoutDirection.Rtl) count - 1 - position else position
        val edge = DiarySpacing.x1.toPx()
        val start = inset.toPx() + cell * at - overhang.toPx()
        val length = cell + overhang.toPx() * 2
        val thickness = ((if (vertical) bar.width else bar.height) - edge * 2).coerceAtLeast(0f)
        val pill = if (vertical) Rect(Offset(edge, start), Size(thickness, length)) else Rect(Offset(start, edge), Size(length, thickness))
        val forward = if (direction == LayoutDirection.Rtl) -stretch.speed else stretch.speed
        val wide = outset.toPx() * grow + pill.width * STRETCH_WIDTH * forward / 2
        val tall = outset.toPx() * grow - pill.height * STRETCH_HEIGHT * forward / 2
        Rect(pill.left - wide, pill.top - tall, pill.right + wide, pill.bottom + tall)
    }

    /** 손가락 자리([at])를 칸 번호로. 칸 가운데가 정수 */
    fun positionAt(at: Offset, bar: IntSize, density: Density, rtl: Boolean): Float = with(density) {
        val length = if (vertical) bar.height else bar.width
        val along = if (rtl && !vertical) length - at.x else along(at)
        (along - inset.toPx()) / cellLength(length.toFloat()) - CELL_CENTER
    }

    fun cellAt(at: Offset, bar: IntSize, density: Density, rtl: Boolean): Int =
        positionAt(at, bar, density, rtl).roundToInt().coerceIn(0, count - 1)

    // 접는 순간 바가 여백보다 작게 재져도 칸은 1픽셀
    private fun Density.cellLength(length: Float): Float = (length - inset.toPx() * 2).coerceAtLeast(count.toFloat()) / count
}

/** 이동 빠르기를 늦게 따라가 표시를 늘이는 값. 멈춘 뒤 한 번 되튐 */
private class Stretch {
    /** 칸/초 */
    var speed by mutableFloatStateOf(0f)
        private set
    private var velocity = 0f

    fun follow(travel: Float, nanos: Long) {
        val target = travel.coerceIn(-MAX_STRETCH_SPEED, MAX_STRETCH_SPEED)
        val nextVelocity = StretchSpring.getVelocityFromNanos(nanos, speed, target, velocity)
        val next = StretchSpring.getValueFromNanos(nanos, speed, target, velocity)
        val ended = target == 0f && abs(next) < STRETCH_ENDED && abs(nextVelocity) < 1f
        speed = if (ended) 0f else next
        velocity = if (ended) 0f else nextVelocity
    }

    fun stop() {
        speed = 0f
        velocity = 0f
    }
}

/** 칸이 놓인 방향의 자리 */
private fun PillSlide.along(at: Offset): Float = if (vertical) at.y else at.x

@Composable
internal fun rememberPillSlide(
    count: Int,
    selected: Int,
    outset: Dp,
    onSelect: (Int) -> Unit,
    reduceMotion: Boolean,
    overhang: Dp = Dp.Hairline,
    vertical: Boolean = false,
    motion: PillMotion = PillMotion.Handle
): PillSlide {
    val slide = remember(count, vertical) { PillSlide(count, selected, outset, overhang, vertical, motion) }
    SideEffect { slide.onSelect = onSelect }
    LaunchedEffect(slide, selected) { slide.settle(selected) }
    LaunchedEffect(slide, reduceMotion) {
        launch { slide.move(reduceMotion) }
        launch { slide.rise(reduceMotion) }
    }
    return slide
}

/** 바와 같은 크기의 자리 안에서 고른 칸 표시가 있는 곳에 둠 */
internal fun Modifier.placeOnPill(slide: PillSlide): Modifier = layout { measurable, constraints ->
    val pill = slide.bounds(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), layoutDirection, this)
    val placeable = measurable.measure(Constraints.fixed(pill.width.roundToInt(), pill.height.roundToInt()))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(pill.left.roundToInt(), pill.top.roundToInt()) }
}

/** 고른 칸 표시의 안쪽만([ClipOp.Intersect]) 또는 바깥만([ClipOp.Difference]) 그림 */
internal fun Modifier.clipToPill(slide: PillSlide, op: ClipOp): Modifier = drawWithCache {
    val path = Path()
    onDrawWithContent {
        val pill = slide.bounds(size, layoutDirection, this)
        path.rewind()
        path.addRoundRect(RoundRect(pill, CornerRadius(pill.minDimension / 2)))
        clipPath(path, op) { this@onDrawWithContent.drawContent() }
    }
}

/** 누르면 표시가 떠서 그 칸으로 가고 밀면 손가락을 따라감. 바 밖으로 벗어나도 뗄 때 가장 가까운 칸을 고름(UITabBar와 같음) */
internal fun Modifier.pressAndSlide(slide: PillSlide, rtl: Boolean): Modifier = pointerInput(slide, rtl) {
    awaitEachGesture {
        // 화면 읽기와 키보드는 칸의 클릭을 그대로 씀
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        down.consume()
        slide.hold(slide.cellAt(down.position, size, this, rtl).toFloat())
        var pick: Int? = null
        try {
            pick = followFinger(down.id, down.position, slide, rtl)
        } finally {
            slide.release(pick)
        }
    }
}

/** 누르기만 했으면 처음 누른 칸, 밀었으면 손을 뗀 칸. 시스템이 손가락을 가져가면 null */
private suspend fun AwaitPointerEventScope.followFinger(id: PointerId, start: Offset, slide: PillSlide, rtl: Boolean): Int? {
    var sliding = false
    while (true) {
        val changes = awaitPointerEvent(PointerEventPass.Initial).changes
        val finger = changes.firstOrNull { it.id == id } ?: return null
        if (!finger.pressed) return if (finger.isConsumed) null else slide.cellAt(if (sliding) finger.position else start, size, this, rtl)
        if (!sliding && abs(slide.along(finger.position - start)) > viewConfiguration.touchSlop) sliding = true
        if (sliding) slide.hold(slide.positionAt(finger.position, size, this, rtl), sliding = true)
        // 끄는 동안 다른 손가락은 받지 않음
        changes.forEach { it.consume() }
    }
}

/**
 * 고른 칸을 잡으면 표시가 떠오르고, 옆으로 밀면 따라옴(본문 안의 구간 선택, iOS와 같음)
 * 다른 칸 누르기는 칸이, 세로 스크롤은 화면이 받음
 */
internal fun Modifier.slideSideways(slide: PillSlide, rtl: Boolean): Modifier = pointerInput(slide, rtl) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        slide.cellAt(down.position, size, this, rtl).let { if (slide.rest == it) slide.hold(it.toFloat()) }
        var pick: Int? = null
        try {
            pick = dragSideways(down.id, slide, rtl)
        } finally {
            slide.release(pick)
        }
    }
}

/** 옆으로 밀다 손을 뗀 칸. 밀지 않았거나 화면이 스크롤하면 null */
private suspend fun AwaitPointerEventScope.dragSideways(id: PointerId, slide: PillSlide, rtl: Boolean): Int? {
    val start = awaitHorizontalTouchSlopOrCancellation(id) { change, _ -> change.consume() } ?: return null
    var at = start.position
    slide.hold(slide.positionAt(at, size, this, rtl), sliding = true)
    val finished =
        horizontalDrag(start.id) {
            at = it.position
            slide.hold(slide.positionAt(at, size, this, rtl), sliding = true)
            it.consume()
        }
    return if (finished) slide.cellAt(at, size, this, rtl) else null
}
