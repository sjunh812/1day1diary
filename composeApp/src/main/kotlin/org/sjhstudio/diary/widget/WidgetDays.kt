package org.sjhstudio.diary.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.widget.WidgetCell
import org.sjhstudio.diary.core.widget.WidgetCellState

/** 벡터는 선도 함께 줄어 작은 칸의 그림을 따로 둠 */
@DrawableRes
private fun checkFor(size: Dp) = if (size < SMALL_MARK) R.drawable.widget_check_small else R.drawable.widget_check

@DrawableRes
private fun ringFor(size: Dp) = if (size < SMALL_MARK) R.drawable.widget_ring_small else R.drawable.widget_ring

private val SMALL_MARK = 30.dp

@Composable
internal fun CheckMark(colors: WidgetColors, size: Dp) = Mark(checkFor(size), colors, size)

/** 날 하나 */
@Composable
internal fun DayFace(cell: WidgetCell, frame: WidgetFrame, size: Dp) = when (cell.state) {
    WidgetCellState.EMPTY -> Tinted(R.drawable.widget_circle, frame.colors.empty, size)

    WidgetCellState.TODAY -> Tinted(ringFor(size), frame.colors.ring, size)

    WidgetCellState.WRITTEN -> CheckMark(frame.colors, size)

    WidgetCellState.MOOD -> cell.mood?.let { frame.face(it, size) }?.let { Picture(it, GlanceModifier.size(size)) }
        ?: CheckMark(frame.colors, size)
}

/** 첫 칸과 끝 칸이 여백 선에 붙도록 칸을 똑같이 나눔 */
internal class Slots(width: Dp, count: Int, want: Dp, minGap: Dp = 2.5.dp) {
    private val inner = width - WidgetMetrics.Padding * 2
    val size: Dp = minOf(want, (inner - minGap * (count - 1)) / count)
    val pitch: Dp = (inner - size) / (count - 1)
    val sidePadding: Dp = WidgetMetrics.Padding - (pitch - size) / 2
}

/** 최근 며칠. 첫 얼굴과 끝 얼굴이 여백 선에 붙음 */
@Composable
internal fun RecentDays(frame: WidgetFrame, cells: List<WidgetCell>, slots: Slots, showLabels: Boolean) {
    val context = LocalContext.current
    // 긴 "오늘"(Heute)이 얼굴 폭을 넘으면 요일을 모두 같은 크기로 줄임
    val shrink = cells.minOf { shrink(context, it.label, WidgetType.MICRO, slots.size) }
    Row(GlanceModifier.fillMaxWidth()) {
        cells.forEachIndexed { index, cell ->
            val last = index == cells.lastIndex
            // 칸마다 폭을 정하면 반올림이 쌓여 끝 얼굴이 잘림
            val slot = if (last) GlanceModifier.width(slots.size) else GlanceModifier.defaultWeight()
            Box(slot, contentAlignment = Alignment.TopStart) {
                Column(GlanceModifier.width(slots.size), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (showLabels) {
                        val color = if (last) frame.colors.text else frame.colors.secondary
                        Label(cell.label, WidgetType.MICRO, color, align = TextAlign.Center, shrink = shrink)
                        Gap(LABEL_GAP)
                    }
                    DayFace(cell, frame, slots.size)
                }
            }
        }
    }
}

private val LABEL_GAP = 8.dp

internal fun weekRowHeight(context: Context, cells: List<WidgetCell>): Dp =
    cells.maxOf { lineHeight(context, it.label, WidgetType.MICRO) } + LABEL_GAP + WidgetMetrics.WeekFace

/** 요일이 있는 최근 7일 */
@Composable
internal fun WeekRow(frame: WidgetFrame, cells: List<WidgetCell>, width: Dp) =
    RecentDays(frame, cells, Slots(width, cells.size, WidgetMetrics.WeekFace), showLabels = true)
