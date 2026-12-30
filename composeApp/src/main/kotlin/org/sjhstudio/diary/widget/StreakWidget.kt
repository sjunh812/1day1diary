package org.sjhstudio.diary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetStreak

/** 며칠째 썼는지와 최근 기분 */
class StreakWidget(start: WidgetSize) : DiaryWidget(WidgetKind.STREAK, start) {
    @Composable
    override fun Content(frame: WidgetFrame, size: DpSize) {
        val streak = frame.day.streak
        Card(frame.colors.background, streak.speech, GlanceModifier.clickable(open(WidgetTarget.Today()))) {
            if (size.widgetSize(kind) == WidgetSize.SMALL) Small(frame, streak, size) else Wide(frame, streak, size)
        }
    }

    @Composable
    private fun Small(frame: WidgetFrame, streak: WidgetStreak, size: DpSize) {
        val context = LocalContext.current
        val inner = size.width - WidgetMetrics.Padding * 2
        val faces = headGap(size.height) + WidgetMetrics.RecentFace
        val headline = streak.headline
        val texts =
            headline?.let {
                textHeight(context, it, WidgetType.DISPLAY, inner, maxLines = 1) +
                    textHeight(context, streak.caption, WidgetType.CAPTION, inner, maxLines = 2)
            } ?: textHeight(context, streak.caption, WidgetType.MICRO, inner)
        val showsFaces = texts + faces <= size.height - WidgetMetrics.Padding * 2
        CardColumn(top = top(context, streak, showsFaces)) {
            Headline(frame, streak, inner)
            if (headline == null) {
                val room = DpSize(inner, size.height - WidgetMetrics.Padding * 2 - if (showsFaces) faces else 0.dp)
                val types = arrayOf(WidgetType.BODY, WidgetType.CAPTION, WidgetType.MICRO)
                val (type, shrink) = fitRoom(context, streak.caption, room, *types)
                Phrase(streak.caption, type, frame.colors.text, maxLines = 8, shrink = shrink)
            } else {
                val head = lineHeight(context, headline, headlineType(context, streak, inner))
                val room = DpSize(inner, size.height - WidgetMetrics.Padding * 2 - head)
                val types = arrayOf(WidgetType.CAPTION, WidgetType.MICRO)
                if (showsFaces) {
                    FitPhrase(streak.caption, inner, 2, frame.colors.secondary, *types)
                } else {
                    FitPhrase(streak.caption, inner, 3, frame.colors.secondary, fittingType(context, streak.caption, room, *types))
                }
            }
            if (showsFaces) {
                Gap(headGap(size.height))
                // 칸이 넓으면 얼굴을 키우지 않고 사이를 벌림
                RecentDays(
                    frame,
                    streak.days.takeLast(SMALL_DAYS),
                    Slots(size.width, SMALL_DAYS, WidgetMetrics.RecentFace),
                    showLabels = false
                )
            }
        }
    }

    @Composable
    private fun Wide(frame: WidgetFrame, streak: WidgetStreak, size: DpSize) {
        val context = LocalContext.current
        val inner = size.width - WidgetMetrics.Padding * 2
        val head =
            streak.headline?.let { lineHeight(context, it, WidgetType.DISPLAY) }
                ?: textHeight(context, streak.caption, WidgetType.BODY, inner, maxLines = 2)
        val gap = headGap(size.height, head + weekRowHeight(context, streak.days))
        CardColumn(top = top(context, streak, showsFaces = gap != null)) {
            if (streak.headline == null) {
                FitPhrase(streak.caption, inner, 2, frame.colors.text, WidgetType.BODY, WidgetType.CAPTION, WidgetType.MICRO)
            } else {
                // 한 줄로 나란히 안 들어가면 남는 폭에 두 줄로
                val caption = minOf(textWidth(context, streak.caption, WidgetType.CAPTION), inner / 2 - CAPTION_GAP)
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Headline(frame, streak, inner - caption - CAPTION_GAP)
                    Spacer(GlanceModifier.width(CAPTION_GAP))
                    Box(GlanceModifier.defaultWeight()) {
                        FitPhrase(
                            streak.caption,
                            caption,
                            2,
                            frame.colors.secondary,
                            WidgetType.CAPTION,
                            WidgetType.MICRO,
                            align = TextAlign.End
                        )
                    }
                }
            }
            if (gap != null) {
                Gap(gap)
                WeekRow(frame, streak.days, size.width)
            }
        }
    }

    /** 숫자로 시작해 얼굴로 끝날 때만 */
    private fun top(context: Context, streak: WidgetStreak, showsFaces: Boolean): Dp {
        val headline = streak.headline?.takeIf { showsFaces } ?: return WidgetMetrics.Padding
        return WidgetMetrics.Padding - headSpace(context, headline, WidgetType.DISPLAY)
    }

    @Composable
    private fun Headline(frame: WidgetFrame, streak: WidgetStreak, width: Dp) {
        val headline = streak.headline ?: return
        val context = LocalContext.current
        val lit = shownFlame(context, streak, width)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (lit != null) {
                Picture(frame.flame, GlanceModifier.size(FLAME_WIDTH, FLAME_HEIGHT), alpha = if (lit) null else UNLIT)
                Spacer(GlanceModifier.width(FLAME_GAP))
            }
            FitLabel(headline, headlineType(context, streak, width), frame.colors.text, headlineRoom(context, streak, width))
        }
    }

    /** 네 자리 수가 좁은 칸에 안 들어가면 불꽃을 뺌 */
    private fun shownFlame(context: Context, streak: WidgetStreak, width: Dp): Boolean? =
        streak.lit.takeIf { textWidth(context, streak.headline.orEmpty(), WidgetType.HEADLINE) <= width - FLAME_WIDTH - FLAME_GAP }

    private fun headlineRoom(context: Context, streak: WidgetStreak, width: Dp): Dp =
        if (shownFlame(context, streak, width) == null) width else width - FLAME_WIDTH - FLAME_GAP

    private fun headlineType(context: Context, streak: WidgetStreak, width: Dp): WidgetType = fittingType(
        context,
        streak.headline.orEmpty(),
        headlineRoom(context, streak, width),
        WidgetType.DISPLAY,
        WidgetType.TITLE1,
        WidgetType.HEADLINE
    )

    private companion object {
        const val SMALL_DAYS = 5
        const val UNLIT = 0.4f
        val FLAME_WIDTH = 24.dp
        val FLAME_HEIGHT = 28.dp
        val FLAME_GAP = 6.dp
        val CAPTION_GAP = 12.dp
    }
}
