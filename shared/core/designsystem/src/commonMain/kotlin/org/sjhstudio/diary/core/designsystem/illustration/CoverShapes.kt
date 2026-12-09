package org.sjhstudio.diary.core.designsystem.illustration

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

// 표지 그림 조각. 좌표는 모두 쪽 크기에 대한 비율
internal fun DrawScope.sky(top: Color, bottom: Color) = drawRect(Brush.verticalGradient(listOf(top, bottom)))

internal fun DrawScope.sun(x: Float, y: Float, radius: Float) {
    val center = Offset(size.width * x, size.height * y)
    val r = size.width * radius
    drawCircle(Brush.radialGradient(listOf(SUN.copy(alpha = GLOW_ALPHA), Color.Transparent), center, r * GLOW), r * GLOW, center)
    drawCircle(SUN, r, center)
}

/** [top] 높이에서 한 번 출렁이는 언덕·물결. [lift]가 음수면 반대로 출렁임 */
internal fun DrawScope.wave(color: Color, top: Float, lift: Float) {
    val w = size.width
    val h = size.height
    val y = h * top
    val a = h * lift
    val path = Path().apply {
        moveTo(0f, y)
        cubicTo(w * WAVE_1, y - a, w * WAVE_2, y + a, w, y - a * WAVE_END)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(path, color)
}

internal fun DrawScope.bird(at: Offset, color: Color) {
    val w = size.width
    val x = w * at.x
    val y = size.height * at.y
    val span = w * 0.03f
    val path = Path().apply {
        moveTo(x - span, y)
        quadraticTo(x - span / 2, y - span * 0.6f, x, y)
        quadraticTo(x + span / 2, y - span * 0.6f, x + span, y)
    }
    drawPath(path, color, style = Stroke(w * 0.007f, cap = StrokeCap.Round))
}

internal fun DrawScope.tree(at: Offset, color: Color) {
    val w = size.width
    val center = Offset(w * at.x, size.height * at.y)
    drawLine(color, center, center.copy(y = center.y + size.height * 0.07f), w * 0.012f)
    drawCircle(color, w * 0.05f, center)
}

/** 꼭대기([x], [peak])에서 [left]~[right]로 내려오는 산과 눈 덮인 꼭대기 */
internal fun DrawScope.mountain(x: Float, peak: Float, left: Float, right: Float, color: Color) {
    val w = size.width
    val h = size.height
    val base = h * 0.77f
    val top = Offset(w * x, h * peak)
    drawPath(
        Path().apply {
            moveTo(w * left, base)
            lineTo(top.x, top.y)
            lineTo(w * right, base)
            close()
        },
        color
    )
    val cap = SNOW_CAP
    val capLeft = Offset(top.x + (w * left - top.x) * cap, top.y + (base - top.y) * cap)
    val capRight = Offset(top.x + (w * right - top.x) * cap, top.y + (base - top.y) * cap)
    drawPath(
        Path().apply {
            moveTo(top.x, top.y)
            lineTo(capRight.x, capRight.y)
            lineTo((top.x + capRight.x) / 2, capRight.y - (capRight.y - top.y) * 0.25f)
            lineTo(top.x, capRight.y)
            lineTo((top.x + capLeft.x) / 2, capLeft.y - (capLeft.y - top.y) * 0.25f)
            lineTo(capLeft.x, capLeft.y)
            close()
        },
        Color.White
    )
}

internal fun DrawScope.pine(at: Offset, color: Color) {
    val w = size.width
    val h = size.height
    val tip = Offset(w * at.x, h * (at.y - 0.06f))
    drawPath(
        Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x + w * 0.03f, h * at.y)
            lineTo(tip.x - w * 0.03f, h * at.y)
            close()
        },
        color
    )
}

private const val WAVE_1 = 0.32f
private const val WAVE_2 = 0.66f
private const val WAVE_END = 0.3f
private const val GLOW = 2.2f
private const val GLOW_ALPHA = 0.55f
private const val SNOW_CAP = 0.22f

// 테마 색과 상관없는 고정색
internal val SUN = Color(0xFFFCE7B0)
