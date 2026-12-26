package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState

/** 글머리에서 줄을 바꿀 때는 기호 뒤에서 나누고, 빈 줄이면 목록만 끝냄 */
internal fun RichTextState.breakBullet(index: Int): Boolean {
    val line = lineAt(index)
    val body = line.body
    if (!line.isItem || index > body.min) return false
    selection = TextRange(body.min)
    if (body.collapsed) removeUnorderedList() else addTextAtIndex(body.min, "\n")
    return true
}

/** 줄에 `-`나 `*`만 있을 때 공백을 넣으면 목록으로 바꿈 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.startBullet(index: Int): Boolean {
    val line = lineAt(index)
    val body = line.body
    if (line.isItem || index != body.max || annotatedString.text.substring(body.min, body.max) !in BULLET_KEYS) return false
    history.group {
        removeTextRange(body)
        addUnorderedList()
    }
    return true
}

private val BULLET_KEYS = setOf("-", "*")

/** 선택한 글의 서식을 바꾸거나, 커서만 있으면 다음 글자의 서식을 지정 */
internal fun RichTextState.restyle(remove: List<SpanStyle> = emptyList(), add: SpanStyle? = null) {
    val range = selection
    if (range.collapsed) {
        val before = currentSpanStyle
        val after = remove.fold(before) { current, style -> current.without(style) }
        typeWith(after.merge(add))
    } else {
        styleSelection(range, remove, add)
    }
}

@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.styleSelection(range: TextRange, remove: List<SpanStyle>, add: SpanStyle?) {
    history.group {
        for (part in styleRuns(range)) {
            val before = getSpanStyle(part)
            val after = remove.fold(before) { current, style -> current.without(style) }.merge(add)
            applyStyle(part, after)
        }
    }
}

/** 서식이 바뀌는 자리에서 끊어 옆 글자에 서식이 겹치지 않게 함 */
internal fun RichTextState.styleRuns(range: TextRange): List<TextRange> {
    val edges = annotatedString.spanStyles.flatMap { listOf(it.start, it.end) }
        .filter { it > range.min && it < range.max }.distinct().sorted()
    return (listOf(range.min) + edges + range.max).zipWithNext { start, end -> TextRange(start, end) }
}

internal fun RichTextState.applyStyle(part: TextRange, style: SpanStyle) {
    val before = getSpanStyle(part)
    if (before == style) return
    if (before != SpanStyle()) removeSpanStyle(before, part)
    addSpanStyle(style, part)
}

internal fun RichTextState.toggleStyle(style: SpanStyle) =
    if (currentSpanStyle.matches(style)) restyle(remove = listOf(style)) else restyle(add = style)

private fun SpanStyle.matches(style: SpanStyle): Boolean = merge(style) == this

private fun SpanStyle.without(style: SpanStyle): SpanStyle {
    val empty = SpanStyle()
    return copy(
        color = if (color == style.color) empty.color else color,
        background = if (background == style.background) empty.background else background,
        fontWeight = if (fontWeight == style.fontWeight) null else fontWeight,
        textDecoration = if (textDecoration == style.textDecoration) null else textDecoration
    )
}

internal fun RichTextState.typeWith(style: SpanStyle) {
    if (currentSpanStyle == style) return
    // 도구로 고른 서식을 먼저 비운 뒤 커서 앞 글자의 서식도 풀어야 기본색으로 돌아감
    clearSpanStyles()
    val base = getSpanStyle(selection)
    addSpanStyle(base)
    clearSpanStyles()
    addSpanStyle(style)
}
