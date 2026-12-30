package org.sjhstudio.diary.widget

import android.content.Context
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** 이보다 작으면 읽기 어려움 */
private const val MIN_SHRINK = 0.7f
private const val SHRINK_STEP = 0.05f

private val SHRINK_SPARE = 3.dp

/** [room]에 다 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, room: DpSize, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textHeight(context, text, it, room.width) <= room.height } ?: types.last()

/** 한 줄에 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, width: Dp, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textWidth(context, text, it) <= width } ?: types.last()

/** 가장 작은 단계로도 [width]보다 길 때 줄이는 배율. 글자마다 픽셀에 맞추며 넓어지는 만큼 남겨 둠 */
internal fun shrink(context: Context, text: String, type: WidgetType, width: Dp): Float =
    ((width - SHRINK_SPARE) / textWidth(context, text, type)).coerceAtMost(1f)

/** [lines]줄에 다 들어가는 가장 큰 단계와 배율. [MIN_SHRINK]까지 줄여도 넘치면 말줄임표가 붙음 */
internal fun fitLines(context: Context, text: String, width: Dp, lines: Int, vararg types: WidgetType): Pair<WidgetType, Float> {
    fun fits(type: WidgetType, shrink: Float): Boolean =
        lineCount(context, text, type, width / shrink) <= lines && longWordShrink(context, text, type, width / shrink) == 1f
    types.firstOrNull { fits(it, 1f) }?.let { return it to 1f }
    var shrink = 1f
    while (shrink > MIN_SHRINK && !fits(types.last(), shrink)) shrink -= SHRINK_STEP
    return types.last() to shrink
}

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
