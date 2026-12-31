package org.sjhstudio.diary.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetMemory

/** 지난 오늘 쓴 일기 */
class MemoryWidget(start: WidgetSize) : DiaryWidget(WidgetKind.MEMORY, start) {
    @Composable
    override fun Content(frame: WidgetFrame, size: DpSize) {
        val small = size.widgetSize(kind) == WidgetSize.SMALL
        when (val memory = frame.day.memory) {
            is WidgetMemory.None -> Nothing(frame, memory, size)

            is WidgetMemory.Hidden ->
                MoodCard(
                    frame, null, memory.title, memory.note, memory.note, memory.speech, size,
                    open(
                        WidgetTarget.Memory
                    ),
                    R.drawable.widget_lock
                )

            is WidgetMemory.Entry -> {
                val photo = frame.memoryPhoto
                when {
                    photo != null && small -> PhotoSmall(memory, photo, size)

                    photo != null -> PhotoWide(frame, memory, photo, size)

                    memory.text != null -> Written(frame, memory, size, small)

                    else -> MoodCard(
                        frame,
                        memory.mood,
                        memory.title,
                        memory.date,
                        memory.shortDate,
                        memory.speech,
                        size,
                        open(target(memory)),
                        R.drawable.widget_check,
                        wide = !small
                    )
                }
            }
        }
    }

    private fun target(memory: WidgetMemory.Entry) = WidgetTarget.Entry(memory.entry)

    @Composable
    private fun PhotoSmall(memory: WidgetMemory.Entry, photo: Bitmap, size: DpSize) {
        val context = LocalContext.current
        val inner = size.width - WidgetMetrics.Padding * 2
        val texts = textsHeight(context, memory.title, memory.date, memory.shortDate, inner)
        val picture = photo.cropped(
            context,
            size,
            LocalAppWidgetOptions.current.sizeCount(),
            cardCorner(context),
            textsFrom = size.height - WidgetMetrics.Padding - texts
        )
        Card(NoBackground, memory.speech, GlanceModifier.clickable(open(target(memory))), Alignment.BottomStart) {
            // 위젯을 고르는 화면은 칸이 견본보다 길 수 있어 잘라서라도 꽉 채움
            Picture(picture, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(GlanceModifier.fillMaxWidth().padding(WidgetMetrics.Padding)) {
                Texts(memory.title, memory.date, memory.shortDate, inner, size.height - WidgetMetrics.Padding * 2, OnPhoto)
            }
        }
    }

    @Composable
    private fun PhotoWide(frame: WidgetFrame, memory: WidgetMemory.Entry, photo: Bitmap, size: DpSize) {
        val context = LocalContext.current
        val area = DpSize(size.width * PHOTO_SHARE, size.height)
        Card(frame.colors.background, memory.speech, GlanceModifier.clickable(open(target(memory)))) {
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                // 위젯을 고르는 화면은 칸이 견본보다 길 수 있어 잘라서라도 꽉 채움
                Picture(
                    photo.cropped(context, area, LocalAppWidgetOptions.current.sizeCount(), cardCorner(context), end = 0.dp),
                    GlanceModifier.width(area.width).fillMaxHeight(),
                    contentScale = ContentScale.Crop
                )
                Column(
                    GlanceModifier.defaultWeight().fillMaxHeight().padding(WidgetMetrics.Padding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val inner = size.width - area.width - WidgetMetrics.Padding * 2
                    Head(frame, memory, size, inner)
                    Body(frame, memory, size, inner)
                }
            }
        }
    }

    @Composable
    private fun Written(frame: WidgetFrame, memory: WidgetMemory.Entry, size: DpSize, small: Boolean) =
        Card(frame.colors.background, memory.speech, GlanceModifier.clickable(open(target(memory)))) {
            CardColumn {
                val face = memory.mood?.takeUnless { small }?.let { frame.face(it, FACE) }
                val inner = size.width - WidgetMetrics.Padding * 2 - if (face == null) 0.dp else FACE
                Row(GlanceModifier.fillMaxWidth()) {
                    Column(GlanceModifier.defaultWeight()) { Head(frame, memory, size, inner) }
                    if (face != null) Picture(face, GlanceModifier.size(FACE))
                }
                Body(frame, memory, size, inner)
            }
        }

    @Composable
    private fun Head(frame: WidgetFrame, memory: WidgetMemory.Entry, size: DpSize, width: Dp) = Texts(
        memory.title,
        memory.date,
        memory.shortDate,
        width,
        size.height - WidgetMetrics.Padding * 2,
        frame.colors.text,
        frame.colors.secondary
    )

    @Composable
    private fun Body(frame: WidgetFrame, memory: WidgetMemory.Entry, size: DpSize, width: Dp) {
        val text = memory.text ?: return
        val context = LocalContext.current
        val wraps = textWidth(context, memory.title, titleType(context, memory.title, width)) > width
        val room = size.height - TEXT_MARGIN * 2 - HEAD_HEIGHT - if (wraps) TITLE_LINE else 0.dp
        val lines = (room / (WidgetMetrics.BodyLine * context.widgetFontScale())).toInt()
        if (lines < 1) return
        Gap(10.dp)
        Label(text, WidgetType.BODY, frame.colors.text, maxLines = lines.coerceAtMost(MAX_LINES))
    }

    @Composable
    private fun Nothing(frame: WidgetFrame, memory: WidgetMemory.None, size: DpSize) =
        Card(frame.colors.background, memory.speech, GlanceModifier.clickable(open(WidgetTarget.Today()))) {
            CardColumn {
                val context = LocalContext.current
                val inner = DpSize(size.width - WidgetMetrics.Padding * 2, size.height - WidgetMetrics.Padding * 2)
                val type = titleType(context, memory.title, inner.width)
                val room = inner.height - textHeight(context, memory.title, type, inner.width, maxLines = 2) - NOTE_GAP
                val noteType = fittingType(context, memory.note, DpSize(inner.width, room), WidgetType.BODY, WidgetType.CAPTION)
                val note = textHeight(context, memory.note, noteType, inner.width)
                Phrase(memory.title, type, frame.colors.text, maxLines = 2)
                // 낮은 칸은 날짜를, 더 낮으면 안내를 뺌
                if (note > room || note + DATE_HEIGHT <= room) {
                    Gap(TITLE_GAP)
                    Caption(memory.date, inner.width, frame.colors.secondary)
                }
                if (note <= room) {
                    Gap(NOTE_GAP)
                    Phrase(memory.note, noteType, frame.colors.text, maxLines = NOTE_LINES)
                }
            }
        }

    private companion object {
        const val NOTE_LINES = 8
        const val PHOTO_SHARE = 0.44f
        const val MAX_LINES = 5

        val FACE = 36.dp

        /** 글이 카드 위아래를 꽉 채워 보이지 않게 남기는 높이 */
        val TEXT_MARGIN = 20.dp

        /** 제목, 날짜와 글까지의 사이 */
        val HEAD_HEIGHT = 58.dp
        val TITLE_LINE = 24.dp
        val DATE_HEIGHT = 21.dp
        val NOTE_GAP = 12.dp
    }
}
