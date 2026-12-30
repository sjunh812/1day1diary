package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.richtext.BULLET_PREFIX

/** 라이브러리가 둘째, 셋째 깊이부터 쓰는 글머리 */
private val NESTED_BULLETS = listOf("◦ ", "▪ ")

/**
 * 줄 앞 표시의 폭([check]는 "☐ ", [bullet]은 "• ", [nested]는 하위 목록 글머리)과 표시를 글에 맞출 꾸밈([fit])
 * 표시는 왼쪽 선에 두고, 둘째 줄부터 그 폭만큼 들여 써 글이 표시 옆에서 이어짐(메모 앱과 같게)
 * 글꼴에 없는 표시는 다른 글꼴로 그려져 줄 높이와 글자 자리가 밀림
 * 꾸민 표시는 칸이나 글머리를 따로 그려 모양이 그대로임([checklistMarks], [bulletMarks])
 */
@Immutable
data class MarkIndent(
    val check: TextUnit,
    val bullet: TextUnit,
    val nested: Map<String, TextUnit> = emptyMap(),
    val density: Density = Density(1f),
    val fit: (Char) -> SpanStyle? = { null }
) {
    /** 목록 문단의 글머리 폭. 글머리 모양은 목록 깊이마다 다름 */
    fun bulletAt(text: String, at: Int): TextUnit? =
        if (text.startsWith(BULLET_PREFIX, at)) bullet else nested.entries.firstOrNull { text.startsWith(it.key, at) }?.value

    /** [at]에서 시작하는 줄 앞 표시의 폭. 표시가 없으면 null */
    internal fun widthAt(text: String, at: Int): TextUnit? = when {
        Checklist.startsItem(text, at) -> check
        text.startsWith(BULLET_PREFIX, at) -> bullet
        else -> null
    }
}

@Composable
fun rememberMarkIndent(style: TextStyle): MarkIndent {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(style, density) { measurer.markIndent(style, density) }
}

private fun TextMeasurer.markIndent(style: TextStyle, density: Density): MarkIndent = with(density) {
    fun width(mark: String) = measure(mark, style, density = density).size.width.toSp()
    MarkIndent(
        check = width(Checklist.PREFIX),
        bullet = width(BULLET_PREFIX),
        nested = NESTED_BULLETS.associateWith(::width),
        density = density,
        fit = fits(style, density)
    )
}

/** 글에 나온 표시만 처음 한 번 잼 */
private fun TextMeasurer.fits(style: TextStyle, density: Density): (Char) -> SpanStyle? {
    val measured = HashMap<Char, SpanStyle?>()
    return { mark ->
        if (mark !in measured) measured[mark] = lineFit(mark, style, density)?.let { if (mark in BULLETS) it.merge(UNDRAWN) else it }
        measured[mark]
    }
}

private val BULLETS = (NESTED_BULLETS + BULLET_PREFIX).map { it.first() }

/** 자리만 두고 [bulletMarks]가 따로 그리는 글머리 */
private val UNDRAWN = SpanStyle(color = Color.Transparent)

/** [mark]가 든 줄의 높이와 기준선을 글만 있는 줄과 같게 하는 꾸밈. 이미 같으면 null */
internal expect fun TextMeasurer.lineFit(mark: Char, style: TextStyle, density: Density): SpanStyle?

/**
 * 꾸밈으로 비워 둔 글머리를 본문 글꼴의 기준선에 맞춰 그림
 * 글자색만 바뀌면 글을 다시 배치하지 않아 [layout]에는 예전 색이 남으므로 [color]를 따로 받음
 */
@Composable
fun Modifier.bulletMarks(color: Color, layout: () -> TextLayoutResult?): Modifier {
    val measurer = rememberTextMeasurer()
    return drawWithCache {
        val bullets = layout()?.undrawnBullets(measurer).orEmpty()
        onDrawWithContent {
            drawContent()
            for ((letter, place) in bullets) drawText(letter, color, place)
        }
    }
}

private fun TextLayoutResult.undrawnBullets(measurer: TextMeasurer): List<Pair<TextLayoutResult, Offset>> {
    val text = layoutInput.text
    return text.spanStyles.filter { it.item.color == UNDRAWN.color }.map { mark ->
        // 직접 친 글머리에 준 글자색과 굵기는 그대로 그림. 형광펜은 글이 이미 그림
        val own = text.spanStyles.filter { it !== mark && it.start <= mark.start && it.end >= mark.end }
            .map { AnnotatedString.Range(it.item.copy(background = Color.Unspecified), 0, mark.end - mark.start) }
        val letter = measurer.measure(AnnotatedString(text.text.substring(mark.start, mark.end), own), layoutInput.style)
        val top = getLineBaseline(getLineForOffset(mark.start)) - letter.firstBaseline
        letter to Offset(getBoundingBox(mark.start).left, top)
    }
}

/**
 * 표시가 있는 줄에 둘째 줄 들여쓰기를 더함. 글자 수와 자리는 그대로라 저장하는 본문은 바뀌지 않음
 * 편집기 글은 문단마다 문단 스타일이 있어 그 문단에 더하고, 읽기 글은 줄마다 문단을 둠
 */
fun AnnotatedString.withMarkIndent(indent: MarkIndent): AnnotatedString {
    val indented = if (paragraphStyles.isNotEmpty()) withPlainBullets(indent).indentParagraphs(indent) else indentLines(indent)
    return indented.alignMarks(indent)
}

/** 라이브러리가 첫 글자를 따라 글머리에 준 굵기와 색을 뺌. 읽기 화면의 글머리는 늘 보통 글자 */
private fun AnnotatedString.withPlainBullets(indent: MarkIndent): AnnotatedString {
    val bodies = paragraphStyles.filter { it.isList && indent.bulletAt(text, it.start) != null }
        .associate { it.start to it.start + BULLET_PREFIX.length }
    if (spanStyles.none { it.start in bodies }) return this
    return flatMapAnnotations { range ->
        val body = if (range.item is SpanStyle) bodies[range.start] else null
        when {
            body == null -> listOf(range)
            body >= range.end -> emptyList()
            else -> listOf(AnnotatedString.Range(range.item, body, range.end, range.tag))
        }
    }
}

/** 라이브러리는 목록 문단의 첫 줄만 안쪽으로 밂 */
private val AnnotatedString.Range<ParagraphStyle>.isList: Boolean
    get() = item.textIndent?.firstLine?.let { it.isSp && it.value > 0 } == true

private fun AnnotatedString.indentParagraphs(indent: MarkIndent): AnnotatedString = mapAnnotations { range ->
    val style = range.item as? ParagraphStyle
    val listIndent = style?.textIndent?.firstLine?.takeIf { it.isSp && it.value > 0 }
    val width = indent.widthAt(text, range.start) ?: listIndent?.let { indent.bulletAt(text, range.start) }
    if (style == null || width == null) {
        range
    } else {
        // 라이브러리는 목록 문단을 안쪽으로 밀어 그려 읽기 화면과 어긋남. 하위 목록만 그대로 밀어 둠
        val first = listIndent?.takeIf { !text.startsWith(BULLET_PREFIX, range.start) } ?: 0.sp
        // 첫 줄 들여쓰기가 있는 문단도 둘째 줄이 첫 줄 글과 맞게 그만큼 더함
        // 글자를 키우면 sp는 값에 비례하지 않아 화소로 더함
        val rest = with(indent.density) { (first.toPx() + width.toPx()).toSp() }
        AnnotatedString.Range(style.merge(ParagraphStyle(textIndent = TextIndent(first, rest))), range.start, range.end, range.tag)
    }
}

/**
 * 표시가 있는 줄이 있을 때만 줄마다 문단을 둠
 * 문단 끝 줄바꿈은 빈 줄로 그려져 편집기 라이브러리처럼 공백으로 바꿈. 낭독기도 공백을 낱말 경계로 읽음
 * 형광펜과 밑줄은 그 공백에서 끊어 줄 끝까지 그려지지 않게 함. 줄을 나눌 때는 원래 글을 씀
 */
private fun AnnotatedString.indentLines(indent: MarkIndent): AnnotatedString {
    val lines = text.split('\n')
    if (lines.none { indent.widthAt(it, 0) != null }) return this
    val paragraphs = ArrayList<AnnotatedString.Range<ParagraphStyle>>(lines.size)
    val ends = ArrayList<Int>(lines.size)
    var start = 0
    for (line in lines) {
        val end = minOf(start + line.length + 1, text.length)
        val style = ParagraphStyle(textIndent = indent.widthAt(line, 0)?.let { TextIndent(restLine = it) })
        paragraphs += AnnotatedString.Range(style, start, end)
        if (start + line.length < text.length) ends += start + line.length
        start += line.length + 1
    }
    return AnnotatedString(text.replace('\n', ' '), spanStyles.flatMap { it.withoutPaintAt(ends) }, paragraphs)
}

/** 글자 밖까지 그리는 꾸밈(바탕색, 밑줄) 구간에서 문단 끝 자리를 뺌. 굵게·글자색은 그대로 */
private fun AnnotatedString.Range<SpanStyle>.withoutPaintAt(ends: List<Int>): List<AnnotatedString.Range<SpanStyle>> {
    if (!item.background.isSpecified && item.textDecoration == null) return listOf(this)
    val pieces = ArrayList<AnnotatedString.Range<SpanStyle>>()
    var from = start
    val first = ends.binarySearch(start).let { if (it < 0) it.inv() else it }
    for (index in first until ends.size) {
        val at = ends[index]
        if (at >= end) break
        if (at > from) pieces += AnnotatedString.Range(item, from, at, tag)
        from = at + 1
    }
    if (from < end) pieces += AnnotatedString.Range(item, from, end, tag)
    return pieces
}

/** 표시의 폭과 줄 자리를 글에 맞춤. 문단 시작은 위에서 정한 문단 스타일로 찾음 */
private fun AnnotatedString.alignMarks(indent: MarkIndent): AnnotatedString {
    val marks = paragraphStyles.filter { indent.widthAt(text, it.start) != null || (it.isList && indent.bulletAt(text, it.start) != null) }
        .mapNotNull { line -> indent.fit(text[line.start])?.let { line.start to it } }
    if (marks.isEmpty()) return this
    val builder = AnnotatedString.Builder(this)
    for ((at, fit) in marks) builder.addStyle(fit, at, at + 1)
    return builder.toAnnotatedString()
}
