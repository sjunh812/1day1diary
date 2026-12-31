package org.sjhstudio.diary.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.TextAlign
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetToday

/** 오늘. 쓰기 전에는 기분을 고르고, 쓴 뒤에는 오늘 일기를 보임 */
class TodayWidget(start: WidgetSize) : DiaryWidget(WidgetKind.TODAY, start) {
    @Composable
    override fun Content(frame: WidgetFrame, size: DpSize) {
        val small = size.widgetSize(kind) == WidgetSize.SMALL
        when (val today = frame.day.today) {
            is WidgetToday.Before -> if (small) Ask(frame, today, size) else PickMood(frame, today, size)
            is WidgetToday.Written -> if (small) WrittenSmall(frame, today, size) else WrittenWide(frame, today, size)
        }
    }

    @Composable
    private fun Ask(frame: WidgetFrame, today: WidgetToday.Before, size: DpSize) =
        Card(frame.colors.background, today.speech, GlanceModifier.clickable(open(WidgetTarget.Today()))) {
            val margin = verticalPadding(size.height)
            CardColumn(top = margin, bottom = margin) {
                val context = LocalContext.current
                val inner = DpSize(size.width - WidgetMetrics.Padding * 2, size.height - margin * 2)
                val type = questionType(context, today.title, inner)
                val text = textHeight(context, today.title, type, inner.width)
                // 낮은 칸에서는 글만
                markFit(PEN_GAP, inner.height, text)?.let {
                    Mark(R.drawable.widget_pen, frame.colors, it.size)
                    Gap(it.gap)
                }
                // 가장 좁은 칸의 긴 언어는 칸 높이와 가장 긴 낱말에 맞춰 줄임
                val shrink = minOf(inner.height / text, longWordShrink(context, today.title, type, inner.width))
                Phrase(today.title, type, frame.colors.text, ASK_LINES, shrink = shrink)
            }
        }

    @Composable
    private fun PickMood(frame: WidgetFrame, today: WidgetToday.Before, size: DpSize) {
        val context = LocalContext.current
        val slots = Slots(size.width, MOODS_ON_PAGE + 1, WidgetMetrics.PickFace, minGap = 7.dp)
        val names = frame.moods.map { it.name } + frame.more
        val questionType = lineType(context, today.question, size.width - WidgetMetrics.Padding * 2)
        val head = headHeight(context, today.date, today.question, questionType)
        val named = WidgetMetrics.PickFace + NAME_GAP + names.maxOf { lineHeight(context, it, WidgetType.MICRO) }
        val namedGap =
            headGap(size.height, head + named).takeIf { names.all { textWidth(context, it, WidgetType.MICRO) <= slots.pitch } }
        val gap = namedGap ?: headGap(size.height, head + MOOD_CELL)
        // 얼굴과 [더보기]는 따로 눌리고, 나머지는 어디를 눌러도 기분 없이 씀
        Card(frame.colors.background, "${today.date}, ${today.question}", GlanceModifier.clickable(open(WidgetTarget.Today()))) {
            // [더보기]의 누르는 면은 위 사이와 아래 여백으로 넓어져 얼굴과 글의 자리는 그대로
            val moreInset = if (namedGap == null) CELL_INSET else NAMED_INSET
            Column(
                if (gap == null) {
                    GlanceModifier.fillMaxSize()
                } else {
                    GlanceModifier.fillMaxSize().padding(top = WidgetMetrics.Padding, bottom = WidgetMetrics.Padding - moreInset)
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (gap != null) {
                    Question(frame, today, questionType, size.width - WidgetMetrics.Padding * 2)
                    Gap(gap - moreInset)
                }
                Moods(frame, slots, size, showNames = namedGap != null, moreInset)
            }
        }
    }

    @Composable
    private fun Question(frame: WidgetFrame, today: WidgetToday.Before, type: WidgetType, width: Dp) = Column(
        GlanceModifier.fillMaxWidth().padding(horizontal = WidgetMetrics.Padding)
    ) {
        FitLabel(today.date, WidgetType.CAPTION, frame.colors.secondary, width)
        Gap(DATE_GAP)
        FitLabel(today.question, type, frame.colors.text, width)
    }

    @Composable
    private fun Moods(frame: WidgetFrame, slots: Slots, size: DpSize, showNames: Boolean, moreInset: Dp) {
        // 견본에는 넘긴 상태가 없음
        val page = currentState<Preferences?>()?.moodPage(frame.day.date.toString()) ?: 0
        val pager = moodPager(LocalContext.current, frame, MoodPagerSpec(page, slots.size, size.widgetSize(kind), showNames))
        Row(GlanceModifier.fillMaxWidth().padding(horizontal = slots.sidePadding.coerceAtLeast(0.dp))) {
            // 칸이 견본보다 넓으면 남는 폭을 얼굴 사이에 고르게 나눔
            Box(GlanceModifier.defaultWeight().padding(vertical = moreInset)) {
                AndroidRemoteViews(pager, GlanceModifier.fillMaxWidth())
                Fades(frame, slots)
            }
            More(frame, slots, showNames, moreInset)
        }
    }

    /** 넘어가는 얼굴이 카드 안에서 뚝 잘려 보이지 않게 양옆을 바탕색으로 풀어 줌 */
    @Composable
    private fun Fades(frame: WidgetFrame, slots: Slots) = Row(GlanceModifier.fillMaxWidth().height(WidgetMetrics.PickFace)) {
        val width = ((slots.pitch - slots.size) / 2).coerceAtLeast(1.dp)
        Fade(R.drawable.widget_fade_start, frame, width)
        Spacer(GlanceModifier.defaultWeight())
        Fade(R.drawable.widget_fade_end, frame, width)
    }

    @Composable
    private fun Fade(@DrawableRes drawable: Int, frame: WidgetFrame, width: Dp) = Image(
        ImageProvider(drawable),
        contentDescription = null,
        modifier = GlanceModifier.width(width).fillMaxHeight(),
        contentScale = ContentScale.FillBounds,
        colorFilter = ColorFilter.tint(frame.colors.background)
    )

    @Composable
    private fun More(frame: WidgetFrame, slots: Slots, showNames: Boolean, inset: Dp) = Column(
        GlanceModifier.width(slots.pitch).clickable(actionRunCallback<MoreMoods>(), R.drawable.widget_press).padding(vertical = inset)
            .semantics { contentDescription = frame.more },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 얼굴 칸(`widget_mood_cell`)과 높이를 맞춤
        Box(
            GlanceModifier.fillMaxWidth().height(if (showNames) WidgetMetrics.PickFace else MOOD_CELL),
            contentAlignment = Alignment.Center
        ) {
            Tinted(R.drawable.widget_circle, frame.colors.empty, slots.size)
            Tinted(R.drawable.widget_chevron, frame.colors.secondary, CHEVRON)
        }
        if (showNames) {
            Gap(NAME_GAP)
            Label(frame.more, WidgetType.MICRO, frame.colors.secondary, align = TextAlign.Center)
        }
    }

    @Composable
    private fun WrittenSmall(frame: WidgetFrame, today: WidgetToday.Written, size: DpSize) {
        val action = open(WidgetTarget.Today())
        MoodCard(frame, today.mood, today.title, today.date, today.shortDate, today.speech, size, action, R.drawable.widget_check)
    }

    @Composable
    private fun WrittenWide(frame: WidgetFrame, today: WidgetToday.Written, size: DpSize) =
        Card(frame.colors.background, today.speech, GlanceModifier.clickable(open(WidgetTarget.Today()))) {
            val context = LocalContext.current
            val inner = size.width - WidgetMetrics.Padding * 2
            val type = lineType(context, today.sentence, inner)
            val gap =
                headGap(size.height, headHeight(context, today.date, today.sentence, type) + weekRowHeight(context, today.days))
            if (gap == null) {
                WrittenRow(frame, today, inner)
            } else {
                CardColumn {
                    FitLabel(today.date, WidgetType.CAPTION, frame.colors.secondary, inner)
                    Gap(DATE_GAP)
                    FitLabel(today.sentence, type, frame.colors.text, inner)
                    Gap(gap)
                    WeekRow(frame, today.days, size.width)
                }
            }
        }

    /** 4×1처럼 낮은 칸 */
    @Composable
    private fun WrittenRow(frame: WidgetFrame, today: WidgetToday.Written, width: Dp) = Row(
        GlanceModifier.fillMaxSize().padding(horizontal = WidgetMetrics.Padding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val context = LocalContext.current
        val room = width - WidgetMetrics.PickFace - 12.dp
        val type = lineType(context, today.sentence, room)
        MoodOrCheck(frame, today, WidgetMetrics.PickFace)
        Spacer(GlanceModifier.width(12.dp))
        Column {
            FitLabel(today.sentence, type, frame.colors.text, room)
            Gap(DATE_GAP)
            FitLabel(today.date, WidgetType.CAPTION, frame.colors.secondary, room)
        }
    }

    @Composable
    private fun MoodOrCheck(frame: WidgetFrame, today: WidgetToday.Written, size: Dp) {
        val face = today.mood?.let { frame.face(it, size) }
        if (face != null) Picture(face, GlanceModifier.size(size)) else CheckMark(frame.colors, size)
    }

    /** 한 줄로 놓는 제목 */
    private fun lineType(context: Context, text: String, width: Dp): WidgetType =
        fittingType(context, text, width, WidgetType.TITLE2, WidgetType.HEADLINE, WidgetType.SUBHEAD)

    /** 날짜와 그 아래 제목 한 줄 */
    private fun headHeight(context: Context, date: String, title: String, type: WidgetType): Dp =
        lineHeight(context, date, WidgetType.CAPTION) + DATE_GAP + lineHeight(context, title, type)

    private companion object {
        const val ASK_LINES = 5
        val PEN_GAP = 20.dp
        val DATE_GAP = 2.dp
        val NAME_GAP = 6.dp

        /** [더보기]의 누르는 면이 동그라미와 이름보다 위아래로 넓은 만큼. 이름 없는 칸은 이미 위아래로 2가 남음 */
        val NAMED_INSET = 6.dp
        val CELL_INSET = 4.dp

        /** 이름 없는 얼굴 칸(`widget_mood_cell`)의 높이 */
        val MOOD_CELL = 48.dp
        val CHEVRON = 20.dp
    }
}
