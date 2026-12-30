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

/** 카드 제목. 한 단계 줄여도 [width]보다 길면 두 줄로 */
@Composable
internal fun Title(text: String, width: Dp, color: ColorProvider) {
    val context = LocalContext.current
    val type = titleType(context, text, width)
    Phrase(text, type, color, maxLines = 2, shrink = longWordShrink(context, text, type, width))
}

/** 날짜처럼 덜 중요한 한 줄. 넘치면 [short]로, 그래도 길면 글자를 조금 줄이고, 많이 길면 띄어 쓴 곳에서 두 줄로 */
@Composable
internal fun Caption(text: String, width: Dp, color: ColorProvider, short: String = text) {
    val context = LocalContext.current
    val fitting = if (textWidth(context, text, WidgetType.CAPTION) <= width) text else short
    val type = fittingType(context, fitting, width, WidgetType.CAPTION, WidgetType.MICRO)
    val shrink = shrink(context, fitting, type, width)
    if (shrink >= SLIGHT_SHRINK) {
        Label(fitting, type, color, GlanceModifier.fillMaxWidth(), shrink = shrink)
    } else {
        // 날짜는 줄바꿈 없는 공백으로 묶여 있어 그대로 두면 숫자 가운데서 끊김
        Label(fitting.replace(NO_BREAK_SPACE, ' '), type, color, GlanceModifier.fillMaxWidth(), maxLines = 2)
    }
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

private const val NO_BREAK_SPACE = '\u00A0'

/** 이만큼까지는 두 줄로 나누는 것보다 줄이는 편이 나음 */
private const val SLIGHT_SHRINK = 0.85f
