@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichSpan
import com.mohamedrejeb.richeditor.model.RichSpanStyle
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.paragraph.type.DefaultParagraph
import com.mohamedrejeb.richeditor.paragraph.type.OrderedList
import com.mohamedrejeb.richeditor.paragraph.type.ParagraphType.Companion.startText
import com.mohamedrejeb.richeditor.paragraph.type.UnorderedList
import com.mohamedrejeb.richeditor.utils.customMerge
import com.mohamedrejeb.richeditor.utils.diff
import com.mohamedrejeb.richeditor.utils.isSpecifiedFieldsEquals
import com.mohamedrejeb.richeditor.utils.unmerge

/** 입력을 편집기에 넣고 문단을 이 앱의 모양으로 맞춤 */
internal fun RichTextState.input(new: TextFieldValue) {
    val bullet = bulletBrokenBy(new)
    pendingClipboardHtml = pendingClipboardHtml?.let(::htmlToPaste)
    if (bullet < 0) onTextFieldValueChange(new) else breakBullet(bullet)
    normalize()
}

/**
 * 커서가 글머리 기호에 닿은 [index]번째 줄에서 줄을 바꿈. 빈 줄이면 목록을 끝냄
 * 라이브러리는 커서를 기호나 버린 줄바꿈만큼 밀린 자리로 계산해, 다음 줄의 글자를 지우거나 커서를 다음 줄로 옮김
 */
private fun RichTextState.breakBullet(index: Int) {
    val line = richParagraphList[index]
    val start = line.type.startRichSpan.textRange.max
    selection = TextRange(start)
    if (line.isEmpty()) {
        removeUnorderedList()
    } else {
        val text = textFieldValue.text
        onTextFieldValueChange(TextFieldValue(text.substring(0, start) + "\n" + text.substring(start), TextRange(start + 1)))
    }
}

/** [new]가 글머리 기호의 앞, 가운데, 바로 뒤에서 한 줄바꿈이면 그 줄의 번호, 아니면 -1 */
private fun RichTextState.bulletBrokenBy(new: TextFieldValue): Int {
    val old = textFieldValue
    if (!old.selection.collapsed || typed(old, new) != "\n") return -1
    return richParagraphList.indexOfFirst { line ->
        val bullet = line.type.startRichSpan.textRange
        line.type is UnorderedList && old.selection.min in bullet.min..bullet.max
    }
}

/**
 * 도구로 서식을 바꿈. [add]가 있으면 같은 종류의 서식을 [add]로 바꾸고, 없으면 [remove]를 풂
 * 고른 글이 있으면 그 글에, 없으면 다음에 칠 글자에 적용
 * 서식 하나를 풀 때마다 되돌리기가 하나씩 쌓여, 고른 글에 있는 서식만 풂
 * 조합 중인 글자는 먼저 확정해 고른 서식이 되돌아가지 않게 함
 */
internal fun RichTextState.restyle(remove: List<SpanStyle> = emptyList(), add: SpanStyle? = null) {
    commitComposition()
    val range = selection
    if (range.collapsed) {
        typeWith(remove.fold(currentSpanStyle) { style, removed -> style.unmerge(removed) }.customMerge(add))
        return
    }
    if (add != null) {
        addSpanStyle(add, range)
        normalize()
        return
    }
    val worn = annotatedString.spanStyles.filter { it.start < range.max && it.end > range.min }
    for (removed in remove.filter { style -> worn.any { it.item.isSpecifiedFieldsEquals(style) } }) {
        removeSpanStyle(removed, range)
        normalize()
    }
}

/** 켜져 있으면 끄고 꺼져 있으면 켬 */
internal fun RichTextState.toggleStyle(style: SpanStyle) =
    if (currentSpanStyle.isSpecifiedFieldsEquals(style)) restyle(remove = listOf(style)) else restyle(add = style)

/** 다음에 칠 글자의 서식을 [style]로 맞춤 */
internal fun RichTextState.typeWith(style: SpanStyle) {
    if (currentSpanStyle == style) return
    // 앞서 고른 서식을 비워야 커서 앞 글자의 서식과 정확히 견줌
    selection = selection
    removeSpanStyle(currentSpanStyle.diff(style))
    addSpanStyle(style)
}

/** 라이브러리가 바꾼 문단을 이 앱의 모양으로 맞춤. 번호 목록은 글자 줄로, 겹친 서식은 한 겹으로 */
internal fun RichTextState.normalize() {
    val numbered = flattenOrderedLists()
    val nested = flattenSpans()
    if (!numbered && !nested) return
    val picked = currentSpanStyle
    // 글은 같고 문단 모양만 바뀌어 같은 선택을 다시 넣어 다시 그림
    selection = selection
    typeWith(picked)
}

/**
 * 번호 목록을 글자 줄로 풂. 줄 맨 앞에 `1. `을 치거나 번호 목록을 붙여넣으면 라이브러리가 번호 목록을 만듦
 * 이 앱의 형식에는 번호 목록이 없어(contracts/rich-text-html.md) 그 자리에서 `1. 글`로 두고, 줄을 바꿔도 다음 번호가 붙지 않음
 * 앞 글자가 문단의 글로 옮겨질 뿐 보이는 글과 길이는 같아 커서가 그대로임
 */
private fun RichTextState.flattenOrderedLists(): Boolean {
    val numbered = richParagraphList.filter { it.type is OrderedList }
    for (paragraph in numbered) {
        val marker = paragraph.type.startText
        paragraph.type = DefaultParagraph()
        val first = paragraph.children.firstOrNull()
        if (first == null) {
            paragraph.children.add(RichSpan(paragraph = paragraph, text = marker))
        } else {
            first.text = marker + first.text
        }
    }
    return numbered.isNotEmpty()
}

/**
 * 글자 안에 겹친 서식을 한 겹으로 폄
 * 라이브러리는 겹친 글의 서식을 풀거나 바꿔 넣을 때 뒤따르는 글자의 자리와 서식을 섞음
 */
private fun RichTextState.flattenSpans(): Boolean {
    val nested = richParagraphList.filter { paragraph -> paragraph.children.any { it.children.isNotEmpty() } }
    for (paragraph in nested) {
        val flat = mutableListOf<RichSpan>()
        paragraph.children.forEach { it.collectTo(flat) }
        paragraph.children.clear()
        paragraph.children.addAll(flat)
    }
    return nested.isNotEmpty()
}

private fun RichSpan.collectTo(flat: MutableList<RichSpan>) {
    val style = fullSpanStyle
    val rich = fullStyle
    val inner = children.toList()
    val last = flat.lastOrNull()
    val joins = last != null && last.spanStyle == style && last.richSpanStyle is RichSpanStyle.Default && rich is RichSpanStyle.Default
    when {
        joins -> last.text += text

        text.isNotEmpty() || inner.isEmpty() ->
            flat +=
                RichSpan(paragraph = paragraph, text = text, textRange = textRange, spanStyle = style, richSpanStyle = rich)
    }
    inner.forEach { it.collectTo(flat) }
}
