package org.sjhstudio.diary.widget

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.text.StaticLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import org.sjhstudio.diary.core.designsystem.component.keepWords

private const val MAX_LAYOUT_WIDTH = 100_000f

internal fun textWidth(context: Context, text: String, type: WidgetType, shrink: Float = 1f): Dp =
    (textPixels(context, text, type, shrink) / context.density).dp

internal fun textPixels(context: Context, text: String, type: WidgetType, shrink: Float): Int =
    ceil(type.paint(context, shrink).measureText(text)).toInt()

/** 글을 놓을 수 있는 온전한 픽셀 */
internal fun Dp.roomPixels(context: Context): Int = (value * context.density).coerceIn(1f, MAX_LAYOUT_WIDTH).toInt()

/** [Phrase]로 놓았을 때의 높이. 줄 높이는 언어의 글꼴마다 다름 */
internal fun textHeight(
    context: Context,
    text: String,
    type: WidgetType,
    width: Dp,
    maxLines: Int = Int.MAX_VALUE,
    shrink: Float = 1f
): Dp {
    val layout = layout(context, text, type, width, shrink)
    return (layout.getLineBottom(minOf(maxLines, layout.lineCount) - 1) / context.density).dp
}

private fun layout(context: Context, text: String, type: WidgetType, width: Dp, shrink: Float = 1f): StaticLayout {
    val shown = keepWords(text)
    return StaticLayout.Builder.obtain(shown, 0, shown.length, type.paint(context, shrink), width.roomPixels(context))
        .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setUseLineSpacingFromFallbacks(true) }
        .build()
}

internal fun lineCount(context: Context, text: String, type: WidgetType, width: Dp, shrink: Float = 1f): Int =
    layout(context, text, type, width, shrink).lineCount

internal fun lineHeight(context: Context, text: String, type: WidgetType): Dp = textHeight(context, text, type, Dp.Infinity, maxLines = 1)

/** 한 줄 안에서 글자 위에 비는 높이. 글자가 클수록 커져 그대로 두면 내용이 아래로 쏠려 보임 */
internal fun headSpace(context: Context, text: String, type: WidgetType): Dp {
    val paint = type.paint(context)
    val drawn = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
    val space = layout(context, text, type, Dp.Infinity).getLineBaseline(0) + drawn.top
    return (space / context.density).coerceIn(0f, WidgetMetrics.Padding.value).dp
}
