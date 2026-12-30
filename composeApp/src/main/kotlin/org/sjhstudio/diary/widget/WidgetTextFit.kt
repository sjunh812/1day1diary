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
    val room = width.roomPixels(context)
    var shrink = 1f
    while (shrink > LEAST_SHRINK) {
        val shown = textPixels(context, text, type, shrink)
        if (shown <= room) break
        shrink *= room.toFloat() / shown
    }
    return shrink.coerceAtLeast(LEAST_SHRINK)
}

/** [room]에 다 들어가는 가장 큰 단계와 배율 */
internal fun fitRoom(context: Context, text: String, room: DpSize, vararg types: WidgetType): Pair<WidgetType, Float> {
    val type = fittingType(context, text, room, *types)
    var shrink = longWordShrink(context, text, type, room.width)
    while (shrink > LEAST_SHRINK && textHeight(context, text, type, room.width, shrink = shrink) > room.height) shrink -= SHRINK_STEP
    return type to shrink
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

/** 두 줄에 들어가는 가장 큰 단계. 없으면 그림을 두고 세 줄에, 그래도 없으면 [room]에 다 들어가는 단계 */
internal fun questionType(context: Context, text: String, room: DpSize): WidgetType {
    val types = arrayOf(WidgetType.TITLE2, WidgetType.HEADLINE, WidgetType.SUBHEAD)
    fun fitting(lines: Int, height: Dp): WidgetType? =
        types.firstOrNull { lineCount(context, text, it, room.width) <= lines && textHeight(context, text, it, room.width) <= height }
    return fitting(lines = 2, room.height) ?: fitting(lines = 3, room.height - LEAST_MARK) ?: fittingType(context, text, room, *types)
}

/** 한 줄에 들어가는 제목 단계. 두 줄로도 넘치는 좁은 칸은 한 단계 더 줄임 */
internal fun titleType(context: Context, text: String, width: Dp): WidgetType {
    val type = fittingType(context, text, width, WidgetType.TITLE2, WidgetType.HEADLINE)
    val overflows = textHeight(context, text, type, width) > textHeight(context, text, type, width, maxLines = 2)
    return if (overflows) WidgetType.SUBHEAD else type
}

internal class ShownCaption(val text: String, val type: WidgetType, val lines: Int, val shrink: Float)

/** 한 줄로 두고 넘치면 [short]로, 그래도 길면 글자를 조금 줄이고, 많이 길면 띄어 쓴 곳에서 두 줄로 */
internal fun shownCaption(context: Context, text: String, short: String, width: Dp): ShownCaption {
    val fitting = if (textWidth(context, text, WidgetType.CAPTION) <= width) text else short
    val type = fittingType(context, fitting, width, WidgetType.CAPTION, WidgetType.MICRO)
    val shrink = shrink(context, fitting, type, width)
    if (shrink >= SLIGHT_SHRINK) return ShownCaption(fitting, type, lines = 1, shrink)
    // 통째로 묶인 날짜는 풀지 않으면 숫자 가운데서 끊김
    val bound = words(fitting).any { textWidth(context, it, type) > width }
    return ShownCaption(if (bound) fitting.replace(NO_BREAK_SPACE, ' ') else fitting, type, lines = 2, shrink = 1f)
}

private const val NO_BREAK_SPACE = '\u00A0'

/** 이만큼까지는 두 줄로 나누는 것보다 줄이는 편이 나음 */
private const val SLIGHT_SHRINK = 0.85f
