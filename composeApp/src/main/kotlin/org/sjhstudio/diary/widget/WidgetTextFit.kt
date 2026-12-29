package org.sjhstudio.diary.widget

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.text.StaticLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.layout.height
import androidx.glance.layout.width
import kotlin.math.ceil
import org.sjhstudio.diary.core.designsystem.component.keepWords

private const val MAX_LAYOUT_WIDTH = 100_000f

internal fun textWidth(context: Context, text: String, type: WidgetType): Dp =
    (ceil(type.paint(context).measureText(text)) / context.density).dp

/** [Phrase]로 놓았을 때의 높이. 줄 높이는 언어의 글꼴마다 다름 */
internal fun textHeight(context: Context, text: String, type: WidgetType, width: Dp, maxLines: Int = Int.MAX_VALUE): Dp {
    val layout = layout(context, text, type, width)
    return (layout.getLineBottom(minOf(maxLines, layout.lineCount) - 1) / context.density).dp
}

private fun layout(context: Context, text: String, type: WidgetType, width: Dp): StaticLayout {
    val shown = keepWords(text)
    val room = (width.value * context.density).coerceIn(1f, MAX_LAYOUT_WIDTH).toInt()
    return StaticLayout.Builder.obtain(shown, 0, shown.length, type.paint(context), room)
        .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setUseLineSpacingFromFallbacks(true) }
        .build()
}

internal fun lineHeight(context: Context, text: String, type: WidgetType): Dp = textHeight(context, text, type, Dp.Infinity, maxLines = 1)

/** 한 줄 안에서 글자 위에 비는 높이. 글자가 클수록 커져 그대로 두면 내용이 아래로 쏠려 보임 */
internal fun headSpace(context: Context, text: String, type: WidgetType): Dp {
    val paint = type.paint(context)
    val drawn = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
    return (
        (
            layout(
                context,
                text,
                type,
                Dp.Infinity
            ).getLineBaseline(0) + drawn.top
            ) / context.density
        ).coerceIn(0f, WidgetMetrics.Padding.value).dp
}

/** [room]에 다 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, room: DpSize, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textHeight(context, text, it, room.width) <= room.height } ?: types.last()

/** 한 줄에 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, width: Dp, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textWidth(context, text, it) <= width } ?: types.last()

/** 가장 작은 단계로도 [width]보다 길 때 줄이는 배율. 글자마다 픽셀에 맞추며 넓어지는 만큼 남겨 둠 */
internal fun shrink(context: Context, text: String, type: WidgetType, width: Dp): Float =
    ((width - 1.dp) / textWidth(context, text, type)).coerceAtMost(1f)

/** 가장 긴 낱말이 [width]에 들어가는 배율. 한자·가나는 글자마다 줄이 바뀌어 빼고 봄 */
internal fun longWordShrink(context: Context, text: String, type: WidgetType, width: Dp): Float =
    text.split(' ').filter { word -> word.none(Char::isIdeographic) }.minOfOrNull { shrink(context, it, type, width) } ?: 1f

private fun Char.isIdeographic(): Boolean = this in '\u3040'..'\u30FF' || this in '\u4E00'..'\u9FFF'

/** 한 줄에 들어가는 제목 단계. 두 줄로도 넘치는 좁은 칸은 한 단계 더 줄임 */
internal fun titleType(context: Context, text: String, width: Dp): WidgetType {
    val type = fittingType(context, text, width, WidgetType.TITLE2, WidgetType.HEADLINE)
    val overflows = textHeight(context, text, type, width) > textHeight(context, text, type, width, maxLines = 2)
    return if (overflows) WidgetType.SUBHEAD else type
}
