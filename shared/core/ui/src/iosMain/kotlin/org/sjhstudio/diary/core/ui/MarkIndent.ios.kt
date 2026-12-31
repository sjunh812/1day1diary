package org.sjhstudio.diary.core.ui

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import org.sjhstudio.diary.core.model.Checklist

/** iOS의 줄 상자는 글과 표시의 상자를 합친 것이라, 표시가 글 상자 밖으로 나온 만큼 기준선을 옮겨 겹침 */
internal actual fun TextMeasurer.lineFit(mark: Char, style: TextStyle, density: Density): SpanStyle? {
    val shift = shiftToText(mark, style, density)
    // 체크한 표시는 그림 문자라 빈 표시보다 넓음
    val wider = if (mark == Checklist.DONE) measure("$mark", style).size.width - measure("${Checklist.OPEN}", style).size.width else 0
    if (shift == null && wider <= 0) return null
    return SpanStyle(letterSpacing = if (wider > 0) with(density) { (-wider).toSp() } else TextUnit.Unspecified, baselineShift = shift)
}

private fun TextMeasurer.shiftToText(mark: Char, style: TextStyle, density: Density): BaselineShift? {
    // 이동량은 글자 크기에 대한 비율이라, 크게 재서 픽셀 반올림 오차를 줄임
    val large = Density(density.density * 10, density.fontScale)

    // 글보다 줄이 높은 글꼴이 있어 표시만 재면 글과 합친 높이를 모름
    fun line(shift: BaselineShift?) = measure(
        buildAnnotatedString {
            withStyle(SpanStyle(baselineShift = shift)) { append(mark) }
            append(' ')
        },
        style,
        density = large
    )
    val text = measure(" ", style, density = large)
    fun TextLayoutResult.above() = firstBaseline - text.firstBaseline
    val marked = line(null)
    val taller = marked.size.height - text.size.height
    if (taller <= 0) return null
    val up = taller - 2 * marked.above()
    // 이동 단위(글꼴의 높이)를 바로 알 수 없어 한 단위 더 옮겨 잼
    return BaselineShift(up / (line(BaselineShift(2f)).above() - line(BaselineShift(1f)).above()))
}
