package org.sjhstudio.diary.core.ui.badge

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.ui.rememberReduceMotion

/**
 * 끌어서 돌리는 배지(Apple 피트니스 어워드처럼)
 * 두께가 있는 배지로 그림: 앞면과 뒷면은 두께만큼 떨어진 평면, 옆면은 윤곽을 따라 세운 금속 띠([BadgeSolid])
 * 각도는 그리기 단계에서만 읽어 돌리는 동안 다시 구성하지 않음
 * 놓으면 속도만큼 더 돌다 앞이나 뒤에 멈추고, 면이 바뀔 때 가볍게 떨림
 */
@Composable
fun SpinningBadge(
    front: ImageBitmap,
    back: ImageBitmap,
    contentDescription: String,
    flipLabel: String,
    modifier: Modifier = Modifier,
    /** 처음 열 때 한 바퀴 돌며 들어옴 */
    introSpin: Boolean = true,
    /** 뒷면 위에 앱이 새기는 글 */
    engraving: @Composable BoxScope.() -> Unit = {}
) {
    val angle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val backShown by remember { derivedStateOf { facesBack(angle.value) } }
    // 보이는 면만 각도를 따라 다시 담음. 안 보이는 면은 돌아도 그대로
    val frontAngle by remember { derivedStateOf { angle.value.takeUnless { facesBack(it) } } }
    val backAngle by remember { derivedStateOf { angle.value.takeIf { facesBack(it) } } }
    val outline by produceState<BadgeSilhouette?>(null, front) { value = withContext(Dispatchers.Default) { front.outline() } }
    val backBounds by produceState<Rect?>(null, back) { value = withContext(Dispatchers.Default) { back.opaqueBounds() } }
    val frontLayer = rememberGraphicsLayer()
    val backLayer = rememberGraphicsLayer()

    // 화면이 다시 만들어져도 처음 한 바퀴는 한 번만
    var introPlayed by rememberSaveable { mutableStateOf(!introSpin || reduceMotion) }
    LaunchedEffect(Unit) {
        if (introPlayed) return@LaunchedEffect
        // 도는 중에 끌어 멈춰도 본 것으로 남김
        try {
            angle.animateTo(FULL_TURN, tween(INTRO_MS, easing = FastOutSlowInEasing))
            angle.snapTo(0f)
        } finally {
            introPlayed = true
        }
    }
    // 진동은 직접 돌릴 때만. 처음 한 바퀴에는 없음
    LaunchedEffect(introPlayed) {
        if (!introPlayed) return@LaunchedEffect
        snapshotFlow { backShown }.drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }

    fun settle(velocity: Float) = scope.launch {
        // 속도로 갈 곳을 미리 보고 가까운 면에 멈춤
        val projected = angle.value + velocity * FLING_REACH
        val target = (projected / HALF_TURN).roundToInt() * HALF_TURN
        angle.animateTo(target, spring(dampingRatio = SETTLE_DAMPING, stiffness = Spring.StiffnessLow), initialVelocity = velocity)
    }

    // 누르면 반 바퀴
    fun flip() = scope.launch {
        angle.animateTo(nearestFace(angle.value) + HALF_TURN, spring(dampingRatio = SETTLE_DAMPING, stiffness = Spring.StiffnessLow))
    }

    Box(
        modifier =
            modifier
                // 그리지 않고 층에만 담는 뒷면 글자가 따로 읽히지 않게
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                    onClick(flipLabel) {
                        flip()
                        true
                    }
                }.pointerInput(Unit) {
                    val tracker = VelocityTracker()

                    // 회전·창 크기 변경 뒤에도 지금 너비로 셈
                    fun degreesPerPx() = HALF_TURN / size.width
                    detectHorizontalDragGestures(
                        onDragStart = {
                            tracker.resetTracking()
                            scope.launch { angle.stop() }
                        },
                        onDragEnd = { settle(tracker.calculateVelocity().x * degreesPerPx()) },
                        onDragCancel = { settle(0f) }
                    ) { change, dx ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        scope.launch { angle.snapTo(angle.value + dx * degreesPerPx()) }
                    }
                }.pointerInput(Unit) { detectTapGestures { flip() } }
    ) {
        // 두 면은 화면에 그리지 않고 층에만 담아 두고, 아래 캔버스가 각도에 맞춰 놓음
        FaceRecorder(frontLayer, {
            frontAngle
        }) { Image(front, contentDescription = null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium) }
        FaceRecorder(backLayer, { backAngle }) {
            Image(
                back,
                contentDescription = null,
                Modifier.fillMaxSize().graphicsLayer { fitBack(outline?.bounds, backBounds) },
                filterQuality = FilterQuality.Medium
            )
            engraving()
        }
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                // 옆면 경로는 돌 때마다 새로 만들지 않고 다시 씀
                val path = Path()
                onDrawBehind {
                    val silhouette = outline
                    val solid = BadgeSolid(size.width, angle.value)
                    silhouette?.let { rim(path, solid.rim(it)) }
                    when {
                        solid.frontVisible -> face(frontLayer, solid.faceMatrix(solid.thickness / 2f, mirrored = false))
                        solid.backVisible -> face(backLayer, solid.faceMatrix(-solid.thickness / 2f, mirrored = true))
                    }
                }
            }
        )
    }
}

/** 면 하나를 층에 담음. 보이는 동안은 각도를 따라 지나가는 흰빛 띠까지(그림이 있는 곳에만) */
@Composable
private fun FaceRecorder(layer: GraphicsLayer, angle: () -> Float?, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().drawWithContent {
            layer.compositingStrategy = CompositingStrategy.Offscreen
            layer.record {
                this@drawWithContent.drawContent()
                val turn = (angle() ?: return@record) / HALF_TURN
                val across = turn - turn.roundToInt()
                val center = size.width * (0.5f + across * SHEEN_TRAVEL)
                // 멈춰 있으면 0. 돌 때만 지나가 앞면 색이 바래 보이지 않게
                val strength = SHEEN_ALPHA * abs(sin(across * 2f * PI.toFloat()))
                drawRect(
                    brush =
                        Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = strength),
                            1f to Color.Transparent,
                            start = Offset(center - size.width * SHEEN_WIDTH, 0f),
                            end = Offset(center + size.width * SHEEN_WIDTH, size.height)
                        ),
                    blendMode = BlendMode.SrcAtop
                )
            }
        },
        contentAlignment = Alignment.Center,
        content = content
    )
}

private fun DrawScope.face(layer: GraphicsLayer, matrix: Matrix) {
    val canvas = drawContext.canvas
    canvas.save()
    canvas.concat(matrix)
    drawLayer(layer)
    canvas.restore()
}

private fun DrawScope.rim(path: Path, pieces: List<RimPiece>) {
    pieces.forEach { piece ->
        path.rewind()
        val c = piece.corners
        path.moveTo(c[0].x, c[0].y)
        for (i in 1 until c.size) path.lineTo(c[i].x, c[i].y)
        path.close()
        drawPath(path, piece.color)
    }
}

/** 큰 그림에서 윤곽 읽기. 화면 밖 스레드에서 */
private fun ImageBitmap.outline(): BadgeSilhouette? {
    val side = minOf(width, height)
    val pixels = IntArray(side * side)
    readPixels(pixels, width = side, height = side)
    return BadgeSilhouette.of(pixels, side)
}

/** 불투명한 곳을 감싼 상자(칸 대비). 화면 밖 스레드에서 */
private fun ImageBitmap.opaqueBounds(): Rect? {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (pixels[y * width + x] ushr ALPHA_SHIFT < OPAQUE_ALPHA) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    if (right < 0) return null
    return Rect(left.toFloat() / width, top.toFloat() / height, (right + 1f) / width, (bottom + 1f) / height)
}

/**
 * 뒷면 렌더는 뒤에서 기울여 찍어 앞면보다 조금 위·안쪽에 있음. 그대로 두면 돌릴 때 테와 뒷면 사이로 바탕이 비침
 * 좌우를 뒤집어 놓으니 앞면 자리도 뒤집어서 상자를 맞춤. 둘 다 읽기 전엔 그대로
 */
private fun GraphicsLayerScope.fitBack(front: Rect?, back: Rect?) {
    if (front == null || back == null) return
    scaleX = front.width / back.width
    scaleY = front.height / back.height
    transformOrigin = TransformOrigin(0f, 0f)
    translationX = (1f - front.right - back.left * scaleX) * size.width
    translationY = (front.top - back.top * scaleY) * size.height
}

private fun facesBack(angle: Float): Boolean {
    val turned = ((angle % FULL_TURN) + FULL_TURN) % FULL_TURN
    return turned > QUARTER_TURN && turned < HALF_TURN + QUARTER_TURN
}

private fun nearestFace(angle: Float) = (angle / HALF_TURN).roundToInt() * HALF_TURN

private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180f
private const val FULL_TURN = 360f
private const val ALPHA_SHIFT = 24
private const val OPAQUE_ALPHA = 128
private const val INTRO_MS = 1100

/** 놓은 속도(도/초)를 몇 초어치 더 돌릴지 */
private const val FLING_REACH = 0.18f
private const val SETTLE_DAMPING = 0.62f
private const val SHEEN_ALPHA = 0.55f
private const val SHEEN_WIDTH = 0.22f
private const val SHEEN_TRAVEL = 1.6f
