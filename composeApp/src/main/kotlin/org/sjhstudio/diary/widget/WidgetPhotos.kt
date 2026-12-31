package org.sjhstudio.diary.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap

/**
 * [size]를 채우게 가운데를 잘라 그림. 모서리는 왼쪽 [start], 오른쪽 [end]
 * [textsFrom]부터 글이 놓이면 그늘을 깖
 * 위젯은 API 31부터만 모서리를 둥글게 자를 수 있어 그림에 미리 넣음
 * 홈 화면이 쓰는 크기 [sizes]가지를 모두 넘길 수 있게 큰 칸에서는 흐려지더라도 줄임
 */
internal fun Bitmap.cropped(context: Context, size: DpSize, sizes: Int, start: Dp, end: Dp = start, textsFrom: Dp? = null): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = (size.width.value * density).toInt().coerceAtLeast(1)
    val height = (size.height.value * density).toInt().coerceAtLeast(1)
    val source = this
    val scale = maxOf(width / source.width.toFloat(), height / source.height.toFloat())
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader =
                BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(
                        Matrix().apply {
                            setScale(scale, scale)
                            postTranslate((width - source.width * scale) / 2, (height - source.height * scale) / 2)
                        }
                    )
                }
        }
    val outline = Path()
    val left = start.value * density
    val right = end.value * density
    outline.addRoundRect(
        RectF(0f, 0f, width.toFloat(), height.toFloat()),
        floatArrayOf(left, left, right, right, right, right, left, left),
        Path.Direction.CW
    )
    val share = fit(bitmapRoom(context, sizes), width.toFloat() * height * COLOR_BYTES)
    return createBitmap((width * share).toInt().coerceAtLeast(1), (height * share).toInt().coerceAtLeast(1)).also { result ->
        val canvas = Canvas(result)
        canvas.scale(share, share)
        canvas.drawPath(outline, paint)
        textsFrom?.let { canvas.drawPath(outline, shadePaint(height.toFloat(), it.value * density)) }
    }
}

/** 흰 사진 위에서도 흰 글자가 읽히게 아래쪽 75%에 까는 그늘. 글이 더 위에서 시작하면 [textsFrom]에서 이미 짙어지게 올림 */
private fun shadePaint(height: Float, textsFrom: Float) = Paint().apply {
    val start = minOf(height * SHADE_FROM, (textsFrom - height * DARK_STOP) / (1 - DARK_STOP))
    shader = LinearGradient(0f, start, 0f, height, SHADE_COLORS, SHADE_STOPS, Shader.TileMode.CLAMP)
}

private const val SHADE_FROM = 0.25f
private const val DARK_STOP = 0.46f
private val SHADE_STOPS = floatArrayOf(0f, 0.14f, 0.3f, DARK_STOP, 1f)
private val SHADE_COLORS = floatArrayOf(0f, 0.07f, 0.32f, 0.58f, 0.68f).map { alpha ->
    ((alpha * 255).toInt() shl 24) or 0x0F0D1A
}.toIntArray()

/** 카드 바탕(`widget_card`)과 같은 모서리 */
internal fun cardCorner(context: Context): Dp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    (context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / context.resources.displayMetrics.density).dp
} else {
    24.dp
}
