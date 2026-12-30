package org.sjhstudio.diary.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.unit.ColorProvider
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.widget.WidgetPortrait

/** 기분 색을 채운 카드. 큰 표정 아래 글 두 줄, [wide]면 글 옆에 표정. 기분이 없으면 [icon] */
@Composable
internal fun MoodCard(
    frame: WidgetFrame,
    mood: Mood?,
    title: String,
    caption: String,
    shortCaption: String,
    speech: String,
    size: DpSize,
    action: Action,
    @DrawableRes icon: Int,
    wide: Boolean = false
) {
    val context = LocalContext.current
    val portrait = mood?.let { frame.portrait(it, if (wide) WidgetPortrait.MEDIUM else WidgetPortrait.SMALL) }
    if (mood == null || portrait == null) {
        val inner = size.width - WidgetMetrics.Padding * 2
        Card(frame.colors.background, speech, GlanceModifier.clickable(action)) {
            val margin = verticalPadding(size.height)
            CardColumn(top = margin, bottom = margin) {
                val texts = textsHeight(context, title, caption, inner)
                if (size.height >= texts + WidgetMetrics.Padding * 2 + WidgetMetrics.Mark + MARK_GAP) {
                    Mark(icon, frame.colors)
                    Gap(MARK_GAP)
                }
                Texts(title, caption, shortCaption, inner, size.height - margin * 2, frame.colors.text, frame.colors.secondary)
            }
        }
        return
    }
    val density = context.resources.displayMetrics.density
    val full = DpSize((portrait.day.width / density).dp, (portrait.day.height / density).dp)
    Card(frame.colors.mood(mood), speech, GlanceModifier.clickable(action)) {
        if (wide) {
            val share = minOf(1f, (size.height - WidgetMetrics.Padding * 2) / full.height)
            val face = DpSize(full.width * share, full.height * share)
            val room = size.width - WidgetMetrics.Padding * 2 - face.width - PORTRAIT_GAP
            val spare = (room - textsWidth(context, title, caption, room)).coerceAtLeast(0.dp)
            val inset = (PORTRAIT_CENTER - face.width / 2).coerceIn(0.dp, spare)
            Row(GlanceModifier.fillMaxSize().padding(WidgetMetrics.Padding), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Texts(title, caption, shortCaption, room - inset, size.height - WidgetMetrics.Padding * 2, frame.colors.onMood(mood))
                }
                Picture(portrait, GlanceModifier.size(face.width, face.height))
                Spacer(GlanceModifier.width(inset))
            }
        } else {
            val inner = size.width - WidgetMetrics.Padding * 2
            val margin = verticalPadding(size.height)
            val room = size.height - WidgetMetrics.Padding * 2 - textsHeight(context, title, caption, inner) - PORTRAIT_GAP
            val share = minOf(1f, room / full.height)
            CardColumn(top = margin, bottom = margin) {
                // 제목 위에 자리가 없는 낮은 칸은 기분 색과 글만
                if (share >= PORTRAIT_FROM) {
                    Box(
                        GlanceModifier.defaultWeight().fillMaxWidth().padding(bottom = PORTRAIT_GAP),
                        contentAlignment = Alignment.Center
                    ) { Picture(portrait, GlanceModifier.size(full.width * share, full.height * share)) }
                }
                Texts(title, caption, shortCaption, inner, size.height - margin * 2, frame.colors.onMood(mood))
            }
        }
    }
}

/** 제목과 그 아래 날짜. 높이가 모자라면 날짜를 빼고, 제목도 두 줄이 안 되면 한 줄로 줄임 */
@Composable
private fun Texts(
    title: String,
    caption: String,
    shortCaption: String,
    width: Dp,
    height: Dp,
    color: ColorProvider,
    captionColor: ColorProvider = color
) {
    val context = LocalContext.current
    val type = titleType(context, title, width)
    if (textHeight(context, title, type, width, maxLines = 2) > height) {
        FitPhrase(title, width, 1, color, type, WidgetType.SUBHEAD)
    } else {
        Title(title, width, color)
    }
    if (textsHeight(context, title, caption, width) > height) return
    Gap(2.dp)
    Caption(caption, width, captionColor, shortCaption)
}

private fun textsHeight(context: Context, title: String, caption: String, width: Dp): Dp =
    textHeight(context, title, titleType(context, title, width), width, maxLines = 2) + 2.dp +
        textHeight(context, caption, WidgetType.CAPTION, width, maxLines = 1)

/** [width]에 맞춘 제목과 [caption] 가운데 긴 쪽 */
private fun textsWidth(context: Context, title: String, caption: String, width: Dp): Dp =
    maxOf(textWidth(context, title, titleType(context, title, width)), textWidth(context, caption, WidgetType.CAPTION))

private val MARK_GAP = 17.dp

/** 글 옆 그림의 가운데에서 안쪽 여백까지. 표정과 테마 그림이 같은 선에 놓임. 글 자리가 모자라면 좁힘 */
private val PORTRAIT_CENTER = 58.dp

/** 표정과 글 사이에 적어도 남기는 자리 */
private val PORTRAIT_GAP = 12.dp

/** 표정을 이보다 작게는 줄이지 않음(원래 크기의 몇 배) */
private const val PORTRAIT_FROM = 0.4f
