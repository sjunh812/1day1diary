package org.sjhstudio.diary.core.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/** 글 높이를 픽셀로 반올림해도 다시 넘지 않게 더 줄이는 비율 */
private const val MARGIN = 0.9f

/** 안드로이드는 표시를 그린 글꼴의 높이까지 넣어 글자 자리를 정하고 기준선 이동은 보지 않음. 글 높이 안에 들 만큼 줄이고 폭은 도로 늘림 */
internal actual fun TextMeasurer.lineFit(mark: Char, style: TextStyle, density: Density): SpanStyle? {
    // 크게 재서 픽셀 반올림 오차를 줄임
    val large = Density(density.density * 10, density.fontScale)
    val bare = style.copy(lineHeight = TextUnit.Unspecified, lineHeightStyle = null)
    fun measured(letter: Char) = measure(AnnotatedString("$letter"), bare, density = large)
    val text = measured(' ')
    val alone = measured(mark)
    val above = text.firstBaseline / alone.firstBaseline
    val below = (text.size.height - text.firstBaseline) / (alone.size.height - alone.firstBaseline)
    val fitting = minOf(above, below)
    if (fitting >= 1f) return null
    // 기기 글자를 키우면 작은 sp일수록 더 커져, 본문에 대한 비율로 줄임
    val small = SpanStyle(fontSize = (fitting * MARGIN).em)

    // 글자 폭은 크기마다 따로 반올림되어, 줄인 비율이 아니라 잰 폭으로 늘림
    fun width(span: SpanStyle) = measure(AnnotatedString("$mark", span), style, density = density).size.width
    val stretch = width(SpanStyle()).toFloat() / width(small).coerceAtLeast(1)
    // 폭 없는 공백은 늘릴 폭이 없음
    return if (stretch > 0) small.copy(textGeometricTransform = TextGeometricTransform(stretch)) else small
}
