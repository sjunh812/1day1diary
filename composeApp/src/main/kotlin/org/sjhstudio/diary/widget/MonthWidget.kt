package org.sjhstudio.diary.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetMonth

/** 이번 달 기분 달력 */
class MonthWidget(start: WidgetSize) : DiaryWidget(WidgetKind.MONTH, start) {
    @Composable
    override fun Content(frame: WidgetFrame, size: DpSize) =
        Card(frame.colors.background, frame.day.month.speech, GlanceModifier.clickable(open(WidgetTarget.ThisMonth))) {
            val inner = DpSize(size.width - WidgetMetrics.Padding * 2, size.height - WidgetMetrics.Padding * 2)
            when (size.widgetSize(kind)) {
                WidgetSize.LARGE -> Large(frame, frame.day.month, inner)
                WidgetSize.SMALL -> Small(frame, frame.day.month, inner)
                else -> Wide(frame, frame.day.month, inner)
            }
        }

    @Composable
    private fun Small(frame: WidgetFrame, month: WidgetMonth, inner: DpSize) = Together(
        inner.width,
        top = WidgetMetrics.Padding - headSpace(LocalContext.current, month.title, WidgetType.TITLE2)
    ) {
        Head(frame, month, inner.width, WidgetType.CAPTION, WidgetType.TITLE2, WidgetType.HEADLINE)
        val gap = headGap(inner.height) - 4.dp
        Gap(gap)
        val head = textHeight(LocalContext.current, month.title, WidgetType.TITLE2, inner.width, maxLines = 1)
        val height = inner.height - head - gap
        MonthGrid(frame, GridSpec.spread(inner.width, height, month.weeks, gap = 3.dp))
    }

    @Composable
    private fun Wide(frame: WidgetFrame, month: WidgetMonth, inner: DpSize) {
        val grid = GridSpec.square(inner.width * GRID_SHARE, inner.height, month.weeks, want = 30.dp, gap = 4.dp)
        val side = inner.width - grid.width - SIDE_GAP
        val context = LocalContext.current
        Row(
            GlanceModifier.fillMaxSize().padding(WidgetMetrics.Padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(GlanceModifier.width(side).height(grid.height)) {
                val low = grid.height < TOP_FROM
                val (name, type) = nameFor(month, side, if (low) WidgetType.TITLE1 else WidgetType.DISPLAY, WidgetType.TITLE1)
                FitLabel(name, type, frame.colors.text, side)
                Gap(if (month.note == null) 2.dp else 4.dp)
                val under = month.note ?: month.count.orEmpty()
                val room = DpSize(side, grid.height - textHeight(context, name, type, side, maxLines = 1) - 4.dp)
                val underTypes = arrayOf(WidgetType.BODY, WidgetType.CAPTION, WidgetType.MICRO)
                val underType = fittingType(context, under, room, *underTypes.drop(if (low) 1 else 0).toTypedArray())
                if (textHeight(context, under, underType, side) <= room.height) {
                    Phrase(under, underType, frame.colors.secondary, maxLines = UNDER_LINES)
                }
                Spacer(GlanceModifier.defaultWeight())
                val topRoom = side - WidgetMetrics.LineFace - FACE_GAP
                month.top?.takeIf { !low && textWidth(context, it.count, WidgetType.BODY) <= topRoom }?.let { top ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        frame.face(top.mood, WidgetMetrics.LineFace)?.let { Picture(it, GlanceModifier.size(WidgetMetrics.LineFace)) }
                        Spacer(GlanceModifier.width(FACE_GAP))
                        // 기분 이름이 길면 얼굴과 편수만
                        val full = "${top.name} ${top.count}"
                        val fits = textWidth(context, full, WidgetType.BODY) <= topRoom
                        Label(if (fits) full else top.count, WidgetType.BODY, frame.colors.text)
                    }
                }
            }
            Spacer(GlanceModifier.width(SIDE_GAP))
            MonthGrid(frame, grid)
        }
    }

    @Composable
    private fun Large(frame: WidgetFrame, month: WidgetMonth, inner: DpSize) {
        val context = LocalContext.current
        val headSpace = headSpace(context, month.title, WidgetType.DISPLAY)
        val name = textHeight(context, month.title, WidgetType.DISPLAY, inner.width, maxLines = 1)
        val weekday = textHeight(context, month.weekdays.first(), WidgetType.MICRO, inner.width, maxLines = 1)
        val height = inner.height + headSpace - name - LARGE_GAP - weekday - WEEKDAY_GAP
        val cell =
            minOf(LARGE_CELL, (inner.width - 4.dp * 6) / GridSpec.COLUMNS, (height - LARGE_ROW_GAP * (month.weeks - 1)) / month.weeks)
        val pitchX = (inner.width - cell) / (GridSpec.COLUMNS - 1)
        val pitchY = minOf(LARGE_PITCH, (height - cell) / (month.weeks - 1))
        Together(inner.width, top = WidgetMetrics.Padding - headSpace) {
            LargeHead(frame, month, inner.width)
            Gap(LARGE_GAP)
            Weekdays(frame, month, cell)
            Gap(WEEKDAY_GAP)
            MonthGrid(frame, GridSpec(cell, pitchX, pitchY, month.weeks, numbers = true))
        }
    }

    /** 위젯을 고르는 화면은 칸이 견본보다 넓을 수 있어, 달력과 그 위의 글을 같은 폭으로 묶어 가운데에 */
    @Composable
    private fun Together(width: Dp, top: Dp, content: @Composable ColumnScope.() -> Unit) =
        CardColumn(top, horizontalAlignment = Alignment.CenterHorizontally) { Column(GlanceModifier.width(width), content = content) }

    @Composable
    private fun LargeHead(frame: WidgetFrame, month: WidgetMonth, width: Dp) {
        month.note?.let { NoteHead(frame, month, it, width) }
            ?: Head(frame, month, width, WidgetType.BODY, WidgetType.DISPLAY, WidgetType.TITLE1)
    }

    /** 요일은 얼굴 가운데에 */
    @Composable
    private fun Weekdays(frame: WidgetFrame, month: WidgetMonth, cell: Dp) = Row(GlanceModifier.fillMaxWidth()) {
        val context = LocalContext.current
        val shrink = month.weekdays.minOf { shrink(context, it, WidgetType.MICRO, cell) }
        month.weekdays.forEachIndexed { index, name ->
            val last = index == month.weekdays.lastIndex
            val slot = if (last) GlanceModifier.width(cell) else GlanceModifier.defaultWeight()
            Box(slot, contentAlignment = Alignment.CenterStart) {
                Label(name, WidgetType.MICRO, frame.colors.secondary, GlanceModifier.width(cell), align = TextAlign.Center, shrink = shrink)
            }
        }
    }

    /** 달 이름과 오른쪽 편수 */
    @Composable
    private fun Head(frame: WidgetFrame, month: WidgetMonth, width: Dp, countType: WidgetType, vararg types: WidgetType) =
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val context = LocalContext.current
            val room = width - textWidth(context, month.count.orEmpty(), countType) - 8.dp
            // 줄인 이름과도 나란히 안 들어가면 편수를 뺌
            val count = month.count.takeIf { textWidth(context, month.shortTitle, types.last()) <= room }
            val (name, type) = nameFor(month, if (count == null) width else room, *types)
            Label(name, type, frame.colors.text)
            Spacer(GlanceModifier.defaultWeight())
            count?.let { Label(it, countType, frame.colors.secondary) }
        }

    /** 첫 일기 안내도 편수 자리에 */
    @Composable
    private fun NoteHead(frame: WidgetFrame, month: WidgetMonth, note: String, width: Dp) =
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val (name, type) = nameFor(month, width / 2, WidgetType.DISPLAY, WidgetType.TITLE1)
            Label(name, type, frame.colors.text)
            Spacer(GlanceModifier.width(NOTE_GAP))
            Box(GlanceModifier.defaultWeight()) {
                val room = width - textWidth(LocalContext.current, name, type) - NOTE_GAP
                FitPhrase(note, room, 2, frame.colors.secondary, WidgetType.CAPTION, WidgetType.MICRO, align = TextAlign.End)
            }
        }

    /** 긴 달 이름은 줄인 이름으로(September → Sep) */
    @Composable
    private fun nameFor(month: WidgetMonth, width: Dp, vararg types: WidgetType): Pair<String, WidgetType> {
        val context = LocalContext.current
        val name = if (textWidth(context, month.title, types.first()) <= width) month.title else month.shortTitle
        return name to fittingType(context, name, width, *types)
    }

    private companion object {
        /** 4×2에서 달력이 차지하는 폭 */
        const val GRID_SHARE = 0.66f
        const val UNDER_LINES = 6
        val SIDE_GAP = 12.dp
        val FACE_GAP = 6.dp
        val NOTE_GAP = 16.dp

        /** 달 이름과 편수 아래에 가장 많은 기분까지 들어가는 달력 높이 */
        val TOP_FROM = 100.dp
        val LARGE_GAP = 16.dp
        val LARGE_CELL = 34.dp
        val LARGE_PITCH = 60.dp

        /** 낮은 칸이나 여섯 주인 달에도 얼굴이 위아래로 붙지 않게 */
        val LARGE_ROW_GAP = 8.dp
        val WEEKDAY_GAP = 8.dp
    }
}
