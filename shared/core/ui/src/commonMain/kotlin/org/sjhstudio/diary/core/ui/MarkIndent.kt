package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.richtext.BULLET_PREFIX

/** 라이브러리가 둘째, 셋째 깊이부터 쓰는 글머리 */
private val NESTED_BULLETS = listOf("◦ ", "▪ ")

/**
 * 줄 앞 표시의 폭([check]는 "☐ ", [bullet]은 "• ", [nested]는 하위 목록 글머리)과 체크 표시를 글에 맞출 꾸밈([open], [done])
 * 표시는 왼쪽 선에 두고, 둘째 줄부터 그 폭만큼 들여 써 글이 표시 옆에서 이어짐(메모 앱과 같게)
 * iOS는 `☐`와 `☑`을 본문과 다른 글꼴로 그려 폭과 줄 높이가 달라짐
 * 표시는 칸으로 덮어 그리니 자간과 기준선을 옮겨, 체크해도 글과 아랫줄이 같은 자리에 있게 함
 */
@Immutable
data class MarkIndent(
    val check: TextUnit,
    val bullet: TextUnit,
    val open: SpanStyle = SpanStyle(),
    val done: SpanStyle = SpanStyle(),
    val nested: Map<String, TextUnit> = emptyMap()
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
    return remember(style, density) {
        fun width(mark: String) = measurer.measure(mark, style).size.width
        val open = width(Checklist.PREFIX)
        val wider = width("${Checklist.DONE} ") - open
        with(density) {
            MarkIndent(
                check = open.toSp(),
                bullet = width(BULLET_PREFIX).toSp(),
                open = SpanStyle(baselineShift = measurer.shiftToText(Checklist.OPEN, style, density)),
                done = SpanStyle(
                    letterSpacing = if (wider > 0) (-wider).toSp() else TextUnit.Unspecified,
                    baselineShift = measurer.shiftToText(Checklist.DONE, style, density)
                ),
                nested = NESTED_BULLETS.associateWith { width(it).toSp() }
            )
        }
    }
}

/**
 * [mark]가 든 줄이 글만 있는 줄보다 높아질 때 표시에 줄 기준선 이동. 높아지지 않으면 null
 * 줄 상자는 글과 표시의 상자를 합친 것이라, 표시가 글 상자 밖으로 나온 만큼 옮겨 겹침
 */
private fun TextMeasurer.shiftToText(mark: Char, style: TextStyle, density: Density): BaselineShift? {
    // 이동량은 글자 크기에 대한 비율이라, 크게 재서 픽셀 반올림 오차를 줄임
    val large = Density(density.density * 10, density.fontScale)
    fun measured(shift: BaselineShift?, letter: Char = mark) =
        measure(AnnotatedString("$letter", SpanStyle(baselineShift = shift)), style, density = large)
    val text = measured(null, ' ')
    fun TextLayoutResult.above() = firstBaseline - text.firstBaseline
    val alone = measured(null)
    val taller = alone.size.height - text.size.height
    if (taller <= 0) return null
    val up = taller - 2 * alone.above()
    // 이동 단위(글꼴의 높이)를 바로 알 수 없어 한 단위 옮겨 잼
    return BaselineShift(up / (measured(BaselineShift(1f)).above() + up))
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
        val rest = (first.value + width.value).sp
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

/** 체크 표시의 폭과 줄 높이를 글에 맞춤. 문단 시작은 위에서 정한 문단 스타일로 찾음 */
private fun AnnotatedString.alignMarks(indent: MarkIndent): AnnotatedString {
    val marks = paragraphStyles.map { it.start }.filter { Checklist.startsItem(text, it) }
        .map { AnnotatedString.Range(if (text[it] == Checklist.DONE) indent.done else indent.open, it, it + 1) }
        .filter { it.item != SpanStyle() }
    if (marks.isEmpty()) return this
    val builder = AnnotatedString.Builder(this)
    for (mark in marks) builder.addStyle(mark.item, mark.start, mark.end)
    return builder.toAnnotatedString()
}
