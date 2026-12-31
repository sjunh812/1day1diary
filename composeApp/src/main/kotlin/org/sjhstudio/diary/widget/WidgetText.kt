package org.sjhstudio.diary.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import org.sjhstudio.diary.core.designsystem.component.keepWords

/** 앱이 정한 두 줄 넘는 문구. 낱말 가운데에서 줄이 바뀌지 않음 */
@Composable
internal fun Phrase(
    text: String,
    type: WidgetType,
    color: ColorProvider,
    maxLines: Int,
    align: TextAlign = TextAlign.Start,
    shrink: Float = 1f
) = Label(keepWords(text), type, color, GlanceModifier.fillMaxWidth(), maxLines, align, shrink)

/** [lines]줄 안에서 말줄임표가 붙지 않게 단계와 크기를 맞춘 문구 */
@Composable
internal fun FitPhrase(
    text: String,
    width: Dp,
    lines: Int,
    color: ColorProvider,
    vararg types: WidgetType,
    align: TextAlign = TextAlign.Start
) {
    val (type, shrink) = fitLines(LocalContext.current, text, width, lines, *types)
    Phrase(text, type, color, lines, align, shrink)
}

/** 카드 제목. 한 단계 줄여도 [width]보다 길면 두 줄로, 두 줄이 폭이나 [height]를 넘으면 그만큼 줄임 */
@Composable
internal fun Title(text: String, width: Dp, color: ColorProvider, height: Dp = Dp.Infinity) {
    val context = LocalContext.current
    val type = titleType(context, text, width)
    val shrink =
        minOf(
            fitLines(context, text, width, TITLE_LINES, type).second,
            longWordShrink(context, text, type, width),
            height / textHeight(context, text, type, width, TITLE_LINES)
        )
    Phrase(text, type, color, TITLE_LINES, shrink = shrink)
}

/** 날짜처럼 덜 중요한 글 */
@Composable
internal fun Caption(text: String, width: Dp, color: ColorProvider, short: String = text) {
    val shown = shownCaption(LocalContext.current, text, short, width)
    Label(shown.text, shown.type, color, GlanceModifier.fillMaxWidth(), shown.lines, shrink = shown.shrink)
}

@Composable
internal fun Label(
    text: String,
    type: WidgetType,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
    shrink: Float = 1f
) = Text(
    text = text,
    modifier = modifier,
    style = TextStyle(color = color, fontSize = type.sp(LocalContext.current, shrink), fontWeight = type.weight, textAlign = align),
    maxLines = maxLines
)

/** 한 줄 글. [width]보다 길면 글자를 줄임 */
@Composable
internal fun FitLabel(text: String, type: WidgetType, color: ColorProvider, width: Dp) =
    Label(text, type, color, shrink = shrink(LocalContext.current, text, type, width))

private const val TITLE_LINES = 2
