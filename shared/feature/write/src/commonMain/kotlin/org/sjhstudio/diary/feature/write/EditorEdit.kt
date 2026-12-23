package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState

/** 같은 글자가 이어져도 커서 앞에서 바뀐 범위를 먼저 찾음 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.applyKeyboardValue(new: TextFieldValue) {
    val old = annotatedString.text
    if (old == new.text) {
        if (selection != new.selection) selection = new.selection
        return
    }
    val typed = if (selection.collapsed) null else replacedWith(new)
    if (typed != null) history.group { replacePicked(typed) } else editText(old, new)
}

@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.editText(old: String, new: TextFieldValue) {
    val edit = replacement(old, new.text, new.selection.min)
    val inserted = new.text.substring(edit.min, new.text.length - (old.length - edit.max))
    if (inserted == "\n" && edit.collapsed && breakBullet(edit.min)) return
    when {
        edit.collapsed -> insertStyled(edit.min, inserted)

        inserted.isEmpty() -> erase(edit)

        else -> {
            val typing = if (selection.collapsed) currentSpanStyle else getSpanStyle(TextRange(selection.min, selection.min + 1))
            history.group {
                erase(edit)
                typeWith(typing)
                insertStyled(edit.min.coerceAtMost(annotatedString.length), inserted)
            }
        }
    }
    if (annotatedString.text == new.text && selection != new.selection) selection = new.selection
}

/** 같은 글자가 이어지면 편집기는 뒤쪽을 지움. 앞쪽에 남은 글자에 뒷글자의 서식을 옮김 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.erase(range: TextRange) {
    val text = annotatedString.text
    // 줄바꿈도 공백이라 글만 비교하면 지우려던 공백 대신 다음 줄까지 합쳐짐
    val lines = annotatedString.paragraphStyles
    val start = range.min
    val end = range.max
    val ambiguous = text[start] == ' ' && text.getOrNull(end) == ' ' &&
        lines.any { it.start == start + 1 } != lines.any { it.start == end + 1 }
    val split = if (ambiguous) (start until end).firstOrNull { text[it] != text[start] } else null
    if (split != null) {
        history.group {
            val tail = text.length - end
            removeTextRange(TextRange(start, split))
            removeTextRange(TextRange(start, annotatedString.length - tail))
        }
        return
    }
    var shared = 0
    while (range.max + shared < text.length && text[range.min + shared] == text[range.max + shared]) shared++
    if (shared == 0) {
        removeTextRange(range)
        return
    }
    val kept = styleRuns(TextRange(end, end + shared)).map { it to getSpanStyle(it) }
    history.group {
        removeTextRange(range)
        for ((part, style) in kept) {
            val moved = TextRange(part.min - range.length, part.max - range.length)
            for (run in styleRuns(moved)) applyStyle(run, style)
        }
    }
}

/** 서식이 달라지는 지점에서는 앞 글자의 서식 안에 새 글자를 넣지 않고 별도로 칠함 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.insertStyled(at: Int, text: String) {
    val base = getSpanStyle(TextRange(at))
    val style = currentSpanStyle
    val repeated = annotatedString.text.getOrNull(at) == text.first()
    val simple = !repeated && (base == style || base == SpanStyle())
    if (simple || '\n' in text) {
        addTextAtIndex(at, text)
        return
    }
    history.group {
        val content = RichTextState().setText(text).toHtml()
        insertHtml(content, at)
        val range = TextRange(at, selection.end)
        if (style == SpanStyle()) clearSpanStyles(range) else addSpanStyle(style, range)
    }
}

internal fun replacement(old: String, new: String, caret: Int): TextRange {
    var end = old.length
    var next = new.length
    while (end > 0 && next > caret && old[end - 1] == new[next - 1]) {
        end--
        next--
    }
    var start = 0
    while (start < end && start < next && old[start] == new[start]) start++
    return TextRange(start, end)
}

/** [new]가 고른 글이나 커서 자리에 넣은 글. 다른 곳이 바뀌었으면 null */
private fun RichTextState.replacedWith(new: TextFieldValue): String? {
    val text = keyboardValue.text
    val before = text.take(selection.min)
    val after = text.drop(selection.max)
    if (new.text.length < before.length + after.length || !new.text.startsWith(before) || !new.text.endsWith(after)) return null
    return new.text.substring(before.length, new.text.length - after.length)
}

/** 여러 줄을 덮어써도 첫 글자의 서식과 뒤에 남는 글자의 위치를 유지 */
private fun RichTextState.replacePicked(typed: String) {
    val start = selection.min
    val letter = maxOf(start, lineAt(start).body.min)
    val style = getSpanStyle(TextRange(letter, (letter + 1).coerceAtMost(annotatedString.length)))
    removePicked()
    if (typed.isEmpty()) return
    typeWith(style)
    insertStyled(selection.min, typed)
}

/**
 * 고른 글을 지우고 뒤에 남은 글 바로 앞에 커서를 둠. 글머리는 일부만 골라도 모두 지움
 * 라이브러리는 글머리가 함께 빠져도 커서를 당기지 않음
 */
internal fun RichTextState.removePicked() {
    if (selection.collapsed) return
    val first = lineAt(selection.min)
    val last = lineAt(selection.max)
    val start = if (selection.min < first.body.min) first.start else selection.min
    val rest = maxOf(selection.max, last.body.min)
    val column = (start - first.body.min).coerceAtLeast(0)
    if (start == selection.min && selection.max <= first.body.max && start >= first.body.min) {
        erase(selection)
        return
    }
    val paragraph = currentParagraphStyle
    val end = if (selection.max > last.start) rest else selection.max
    erase(TextRange(start, end))
    val kept = lineAt(first.start)
    selection = TextRange((kept.body.min + column).coerceAtMost(kept.body.max))
    // 다시 실행해도 커서가 이 자리에 놓임
    addParagraphStyle(paragraph)
}
