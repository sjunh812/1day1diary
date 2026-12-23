package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.richtext.BULLET_PREFIX

/** 라이브러리가 둘째, 셋째 깊이부터 쓰는 글머리 */
private val NESTED_BULLETS = listOf("◦ ", "▪ ")

/**
 * 줄 앞 표시의 폭([check]는 "☐ ", [bullet]은 "• ", [nested]는 하위 목록 글머리)과 끝낸 표시를 맞출 자간
 * 표시는 왼쪽 선에 두고, 둘째 줄부터 그 폭만큼 들여 써 글이 표시 옆에서 이어짐(메모 앱과 같게)
 * iOS의 `☑`은 그림 문자라 `☐`보다 넓음. 표시는 칸으로 덮어 그리니 자간을 줄여 글이 같은 자리에서 시작하게 함
 */
@Immutable
data class MarkIndent(
    val check: TextUnit,
    val bullet: TextUnit,
    val doneSpacing: TextUnit,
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
        val done = width("${Checklist.DONE} ")
        with(density) {
            MarkIndent(
                check = open.toSp(),
                bullet = width(BULLET_PREFIX).toSp(),
                doneSpacing = (open - done).coerceAtMost(0).toSp(),
                nested = NESTED_BULLETS.associateWith { width(it).toSp() }
            )
        }
    }
}

/**
 * 표시가 있는 줄에 둘째 줄 들여쓰기를 더함. 글자 수와 자리는 그대로라 저장하는 본문은 바뀌지 않음
 * 편집기 글은 문단마다 문단 스타일이 있어 그 문단에 더하고, 읽기 글은 줄마다 문단을 둠
 */
fun AnnotatedString.withMarkIndent(indent: MarkIndent): AnnotatedString {
    val indented = if (paragraphStyles.isNotEmpty()) indentParagraphs(indent) else indentLines(indent)
    return indented.alignDoneMarks(indent)
}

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

/** 끝낸 표시의 자간을 줄여 빈 표시와 폭을 같게 함. 문단 시작은 위에서 정한 문단 스타일로 찾음 */
private fun AnnotatedString.alignDoneMarks(indent: MarkIndent): AnnotatedString {
    val marks =
        if (indent.doneSpacing.value == 0f) {
            emptyList()
        } else {
            paragraphStyles.map { it.start }.filter { Checklist.startsItem(text, it) && text[it] == Checklist.DONE }
        }
    if (marks.isEmpty()) return this
    val builder = AnnotatedString.Builder(this)
    for (at in marks) builder.addStyle(SpanStyle(letterSpacing = indent.doneSpacing), at, at + 1)
    return builder.toAnnotatedString()
}
