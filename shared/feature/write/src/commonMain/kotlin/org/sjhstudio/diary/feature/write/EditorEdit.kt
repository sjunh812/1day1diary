package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.model.Checklist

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
    val changed = replacement(old, new.text, new.selection.min)
    val inserted = new.text.substring(changed.min, new.text.length - (old.length - changed.max))
    val edit = withWholeMarks(changed)
    // 표시에 닿은 글자는 표시 뒤에 넣어 입력칸의 커서보다 뒤에 커서를 둠
    val touchesMark = checkMarkAt(edit.min).let { it != null && edit.min < it.max }
    // 커서와 떨어진 글자는 그 자리의 서식을 따름
    if (selection.max < edit.min || selection.min > edit.max) selection = TextRange(edit.max)
    when {
        edit.collapsed && inserted == "\n" -> if (!breakBullet(edit.min)) insertTyped(edit.min, inserted, endsEmpty = true)

        edit.collapsed && inserted == " " && startBullet(edit.min) -> return

        edit.collapsed -> insertTyped(edit.min, inserted)

        inserted.isEmpty() -> erase(edit)

        else -> {
            val typing = if (selection.collapsed) currentSpanStyle else getSpanStyle(TextRange(selection.min, selection.min + 1))
            history.group {
                erase(edit)
                typeWith(typing)
                insertTyped(edit.min.coerceAtMost(annotatedString.length), inserted)
            }
        }
    }
    if (!touchesMark && annotatedString.text == new.text && selection != new.selection) selection = new.selection
}

/**
 * 라이브러리는 글만 비교해 바뀐 자리를 찾고 줄 사이도 공백으로 셈
 * 같은 글자가 이어지면 고른 자리 대신 뒤쪽을 바꿔 다음 줄이 합쳐지므로, 본문에 없는 글자를 앞에 두어 자리를 정함
 */
private const val ANCHOR = "\uE000"

@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.erase(range: TextRange) {
    if (!repeats(range.max, annotatedString.text[range.min])) {
        removeTextRange(range)
        return
    }
    history.group {
        addTextAtIndex(range.min, ANCHOR)
        removeTextRange(TextRange(range.min, range.max + ANCHOR.length))
    }
}

private fun RichTextState.repeats(index: Int, letter: Char): Boolean = annotatedString.text.getOrNull(index) == letter

/** 체크리스트 표시에 닿은 글자는 표시 뒤에 넣음 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.insertTyped(at: Int, text: String, endsEmpty: Boolean = false) {
    if (text == "\n") {
        if (!breakCheck(at, endsEmpty)) insertStyled(at, text)
        return
    }
    val check = checkMarkAt(at)
    val letters = pastedInto(at, check, text.replace("\r\n", "\n"))
    when {
        // 목록 칸에 표시만 붙여넣음
        letters.isEmpty() -> Unit

        check == null || !Checklist.startsItem(letters, 0) -> insertStyled(maxOf(at, check?.max ?: at), letters)

        else -> history.group {
            // 원래 표시를 지우고 커서를 옮기면 이어 쓸 서식이 풀림
            val style = currentSpanStyle
            selection = TextRange(at)
            joinItem(check, letters)
            typeWith(style)
            insertStyled(selection.min, letters)
        }
    }
}

/** 앞 글자와 다른 서식으로 바로 넣으면 라이브러리가 글자를 다른 자리에 둠. 앞 글자의 서식으로 넣고 그 글만 칠함 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.insertStyled(at: Int, text: String) {
    if (repeats(at, text.first())) {
        insertAnchored(at, text)
        return
    }
    val base = getSpanStyle(TextRange(at))
    val style = currentSpanStyle
    if (base == style || base == SpanStyle() || '\n' in text) {
        addTextAtIndex(at, text)
        return
    }
    history.group {
        typeWith(base)
        addTextAtIndex(at, text)
        for (run in styleRuns(TextRange(selection.max - text.length, selection.max))) applyStyle(run, style)
    }
}

@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.insertAnchored(at: Int, text: String) {
    // 글머리 기호 사이에 넣은 글은 기호 뒤로 감
    val start = maxOf(at, lineAt(at).body.min)
    history.group {
        insertStyled(start, ANCHOR + text)
        val caret = selection.max - ANCHOR.length
        removeTextRange(TextRange(start, start + ANCHOR.length))
        selection = TextRange(caret)
    }
}

/** [old]에서 바뀐 범위. 같은 글자가 이어지면 글만 견주어서는 자리를 알 수 없어 [caret] 앞에서 바뀐 것으로 봄 */
internal fun replacement(old: String, new: String, caret: Int): TextRange {
    val shorter = minOf(old.length, new.length)
    val before = old.commonPrefixWith(new).length
    val after = old.commonSuffixWith(new).length
    val kept = (new.length - caret).coerceIn(minOf(shorter - before, after), after)
    return TextRange(minOf(before, shorter - kept), old.length - kept)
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
    insertTyped(selection.min, typed)
}

/**
 * 고른 글을 지우고 뒤에 남은 글 바로 앞에 커서를 둠. 글머리는 일부만 골라도 모두 지움
 * 라이브러리는 글머리가 함께 빠져도 커서를 당기지 않음
 */
internal fun RichTextState.removePicked() {
    if (selection.collapsed) return
    val range = withLineMark(selection)
    val first = lineAt(range.min)
    val picked = withWholeMarks(TextRange(if (range.min < first.body.min) first.start else range.min, range.max))
    if (picked.min >= first.body.min && picked.max <= first.body.max) {
        erase(picked)
        return
    }
    val last = lineAt(picked.max)
    val column = (picked.min - first.body.min).coerceAtLeast(0)
    val paragraph = currentParagraphStyle
    val end = if (picked.max > last.start) maxOf(picked.max, last.body.min) else picked.max
    erase(TextRange(picked.min, end))
    val kept = lineAt(first.start)
    selection = TextRange((kept.body.min + column).coerceAtMost(kept.body.max))
    // 다시 실행해도 커서가 이 자리에 놓임
    addParagraphStyle(paragraph)
}
