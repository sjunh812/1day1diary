package org.sjhstudio.diary.widget

import android.content.Context
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize

/** 이보다 작으면 읽기 어려움 */
private const val MIN_SHRINK = 0.7f
private const val SHRINK_STEP = 0.05f

/** 칸이 아주 좁아도 글자가 사라지지는 않게 */
private const val LEAST_SHRINK = 0.3f

/** [room]에 다 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, room: DpSize, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textHeight(context, text, it, room.width) <= room.height } ?: types.last()

/** 한 줄에 들어가는 가장 큰 단계 */
internal fun fittingType(context: Context, text: String, width: Dp, vararg types: WidgetType): WidgetType =
    types.firstOrNull { textWidth(context, text, it) <= width } ?: types.last()

/** 가장 작은 단계로도 [width]보다 길 때 줄이는 배율 */
internal fun shrink(context: Context, text: String, type: WidgetType, width: Dp): Float {
    var shrink = 1f
    while (shrink > LEAST_SHRINK) {
        val shown = textWidth(context, text, type, shrink)
        if (shown <= width) break
        shrink *= width / shown
    }
    return shrink.coerceAtLeast(LEAST_SHRINK)
}

/** [lines]줄에 다 들어가는 가장 큰 단계와 배율. [MIN_SHRINK]까지 줄여도 넘치면 말줄임표가 붙음 */
internal fun fitLines(context: Context, text: String, width: Dp, lines: Int, vararg types: WidgetType): Pair<WidgetType, Float> {
    fun fits(type: WidgetType, shrink: Float): Boolean =
        lineCount(context, text, type, width, shrink) <= lines && words(text).all { textWidth(context, it, type, shrink) <= width }
    types.firstOrNull { fits(it, 1f) }?.let { return it to 1f }
    var shrink = 1f
    while (shrink > MIN_SHRINK && !fits(types.last(), shrink)) shrink -= SHRINK_STEP
    return types.last() to shrink
}

/** 가장 긴 낱말이 [width]에 들어가는 배율 */
internal fun longWordShrink(context: Context, text: String, type: WidgetType, width: Dp): Float =
    words(text).minOfOrNull { shrink(context, it, type, width) } ?: 1f

/** 줄 안에서 끊기면 안 되는 낱말. 한자·가나는 글자마다 줄이 바뀌어 뺌 */
private fun words(text: String): List<String> = text.split(' ').filter { word -> word.none(Char::isIdeographic) }

private fun Char.isIdeographic(): Boolean = this in '\u3040'..'\u30FF' || this in '\u4E00'..'\u9FFF'

/** 두 줄에 들어가는 가장 큰 단계. 없으면 [room]에 다 들어가는 단계 */
internal fun questionType(context: Context, text: String, room: DpSize): WidgetType {
    val types = arrayOf(WidgetType.TITLE2, WidgetType.HEADLINE, WidgetType.SUBHEAD)
    return types.firstOrNull { lineCount(context, text, it, room.width) <= 2 && textHeight(context, text, it, room.width) <= room.height }
        ?: fittingType(context, text, room, *types)
}

/** 한 줄에 들어가는 제목 단계. 두 줄로도 넘치는 좁은 칸은 한 단계 더 줄임 */
internal fun titleType(context: Context, text: String, width: Dp): WidgetType {
    val type = fittingType(context, text, width, WidgetType.TITLE2, WidgetType.HEADLINE)
    val overflows = textHeight(context, text, type, width) > textHeight(context, text, type, width, maxLines = 2)
    return if (overflows) WidgetType.SUBHEAD else type
}
