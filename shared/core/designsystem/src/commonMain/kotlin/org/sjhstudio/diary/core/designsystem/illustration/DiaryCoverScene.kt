package org.sjhstudio.diary.core.designsystem.illustration

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 표지 기본 그림(`docs/design.md` 내보내기). 면 색은 테마 색에서, 해·눈·꽃잎만 고정색 */
enum class DiaryCoverScene { SUNSET, HILLS, NIGHT, FLOWERS, SNOW }

/** 표지 기본 그림 한 장을 이 자리 크기에 맞게 그림 */
internal fun DrawScope.drawCoverScene(scene: DiaryCoverScene, p: List<Color>) = when (scene) {
    DiaryCoverScene.SUNSET -> sunset(p)
    DiaryCoverScene.HILLS -> hills(p)
    DiaryCoverScene.NIGHT -> night(p)
    DiaryCoverScene.FLOWERS -> flowers(p)
    DiaryCoverScene.SNOW -> snow(p)
}

private fun DrawScope.sunset(p: List<Color>) {
    val w = size.width
    val h = size.height
    sky(p[0], p[1])
    sun(0.5f, 0.64f, 0.12f)
    wave(p[2], 0.61f, 0.015f)
    drawRect(p[3], Offset(0f, h * 0.66f), Size(w, h * 0.34f))
    listOf(0.70f to 0.26f, 0.725f to 0.16f, 0.75f to 0.08f).forEach { (y, length) ->
        drawLine(SUN, Offset(w * (0.5f - length / 2), h * y), Offset(w * (0.5f + length / 2), h * y), w * 0.008f, StrokeCap.Round)
    }
    wave(p[4], 0.80f, 0.02f)
    wave(p[5], 0.89f, -0.015f)
    listOf(Offset(0.27f, 0.55f), Offset(0.33f, 0.575f), Offset(0.72f, 0.53f)).forEach { bird(it, p[4]) }
}

private fun DrawScope.hills(p: List<Color>) {
    sky(p[0], p[1])
    sun(0.72f, 0.6f, 0.1f)
    wave(p[2], 0.68f, 0.03f)
    listOf(Offset(0.16f, 0.71f), Offset(0.25f, 0.69f), Offset(0.74f, 0.70f), Offset(0.84f, 0.715f)).forEach { tree(it, p[4]) }
    wave(p[3], 0.80f, -0.025f)
    listOf(Offset(0.34f, 0.81f), Offset(0.45f, 0.795f), Offset(0.88f, 0.84f)).forEach { tree(it, p[5]) }
    wave(p[5], 0.91f, 0.015f)
}

private fun DrawScope.night(p: List<Color>) {
    val w = size.width
    val h = size.height
    sky(p[2], p[4])
    STARS.forEach { drawCircle(Color.White.copy(alpha = STAR_ALPHA), w * 0.006f, Offset(w * it.x, h * it.y)) }
    val r = w * 0.075f
    val moon = Path().apply { addOval(Rect(Offset(w * 0.73f, h * 0.53f), r)) }
    val bite = Path().apply { addOval(Rect(Offset(w * 0.765f, h * 0.51f), r * 0.85f)) }
    drawPath(Path.combine(PathOperation.Difference, moon, bite), SUN)
    wave(p[4], 0.70f, 0.02f)
    wave(p[5], 0.80f, -0.02f)
    wave(p[6], 0.91f, 0.015f)
}

private fun DrawScope.flowers(p: List<Color>) {
    val w = size.width
    val h = size.height
    sky(p[0], p[1])
    sun(0.27f, 0.58f, 0.085f)
    wave(p[2], 0.70f, 0.03f)
    wave(p[3], 0.88f, -0.01f)
    FLOWERS.forEachIndexed { index, at ->
        val center = Offset(w * at.x, h * at.y)
        drawLine(p[4], center, center.copy(y = center.y + h * 0.04f), w * 0.006f)
        val petal = PETALS[index % PETALS.size]
        repeat(PETAL_COUNT) { i ->
            val angle = PI * 2 * i / PETAL_COUNT
            val offset = Offset((cos(angle) * w * 0.013f).toFloat(), (sin(angle) * w * 0.013f).toFloat())
            drawCircle(petal, w * 0.011f, center + offset)
        }
        drawCircle(FLOWER_CENTER, w * 0.007f, center)
    }
}

private fun DrawScope.snow(p: List<Color>) {
    val w = size.width
    val h = size.height
    sky(p[0], p[1])
    mountain(0.33f, 0.52f, 0.12f, 0.58f, p[2])
    mountain(0.71f, 0.48f, 0.42f, 1.0f, p[3])
    listOf(Offset(0.17f, 0.73f), Offset(0.26f, 0.715f), Offset(0.8f, 0.73f), Offset(0.89f, 0.745f)).forEach { pine(it, p[4]) }
    wave(SNOW_GROUND, 0.74f, 0.015f)
    wave(p[0], 0.86f, -0.01f)
    wave(SNOW_GROUND, 0.93f, 0.008f)
    SNOWFLAKES.forEach { drawCircle(Color.White, w * 0.005f, Offset(w * it.x, h * it.y)) }
}

/** 책등 음영. 왼쪽 끝이 접힌 것처럼 */
internal fun DrawScope.drawCoverSpine() {
    val w = size.width
    drawRect(
        Brush.horizontalGradient(listOf(SPINE_SHADE, Color.Transparent), endX = w * SPINE_WIDTH),
        size = Size(w * SPINE_WIDTH, size.height)
    )
    drawLine(SPINE_LIGHT, Offset(w * SPINE_LINE, 0f), Offset(w * SPINE_LINE, size.height), w * 0.006f)
    drawLine(SPINE_SHADE, Offset(w * SPINE_WIDTH, 0f), Offset(w * SPINE_WIDTH, size.height), w * 0.004f)
}

private const val STAR_ALPHA = 0.85f
private const val PETAL_COUNT = 5
private const val SPINE_WIDTH = 0.055f
private const val SPINE_LINE = 0.022f

// 테마 색과 상관없는 고정색
private val FLOWER_CENTER = Color(0xFFF7D774)
private val PETALS = listOf(Color.White, Color(0xFFF4B6C8), Color(0xFFF7D774))
private val SNOW_GROUND = Color(0xFFF9F9FD)
private val SPINE_SHADE = Color(0x1F1A1A26)
private val SPINE_LIGHT = Color(0x80FFFFFF)

private val STARS =
    listOf(
        Offset(0.2f, 0.47f),
        Offset(0.3f, 0.55f),
        Offset(0.45f, 0.5f),
        Offset(0.58f, 0.57f),
        Offset(0.86f, 0.46f),
        Offset(0.12f, 0.59f),
        Offset(0.9f, 0.6f),
        Offset(0.38f, 0.62f)
    )
private val FLOWERS =
    listOf(
        Offset(0.13f, 0.79f),
        Offset(0.25f, 0.81f),
        Offset(0.38f, 0.785f),
        Offset(0.52f, 0.805f),
        Offset(0.66f, 0.79f),
        Offset(0.79f, 0.81f),
        Offset(0.91f, 0.785f),
        Offset(0.19f, 0.925f),
        Offset(0.72f, 0.935f)
    )
private val SNOWFLAKES =
    listOf(
        Offset(0.12f, 0.47f),
        Offset(0.22f, 0.44f),
        Offset(0.45f, 0.46f),
        Offset(0.6f, 0.5f),
        Offset(0.86f, 0.45f),
        Offset(0.9f, 0.58f),
        Offset(0.08f, 0.6f),
        Offset(0.55f, 0.62f)
    )
