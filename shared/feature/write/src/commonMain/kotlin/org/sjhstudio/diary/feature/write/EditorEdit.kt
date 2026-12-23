@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.history.CommitTrigger
import com.mohamedrejeb.richeditor.paragraph.type.UnorderedList

/** 입력을 편집기에 넣고 문단을 이 앱의 모양으로 맞춤 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.input(new: TextFieldValue) {
    val bullet = bulletBrokenBy(new)
    val typed = replacedWith(new)
    val pasted = pendingClipboardHtml.takeIf { isPaste(typed, new) }
    // 라이브러리는 복사한 글을 다시 고르고 커서만 옮겨도 붙여넣기로 보아, 붙여넣기인지는 여기서만 정함
    pendingClipboardHtml = null
    when {
        bullet >= 0 -> breakBullet(bullet)
        pasted != null -> history.group { paste(pasted) }
        typed != null && picksLines(new) -> history.group { replace(typed, new) }
        else -> onTextFieldValueChange(new)
    }
    normalize()
}

/** [new]가 고른 글이나 커서 자리에 넣은 글. 다른 곳이 바뀌었으면 null */
private fun RichTextState.replacedWith(new: TextFieldValue): String? {
    val text = textFieldValue.text
    val before = text.take(selection.min)
    val after = text.drop(selection.max)
    if (new.text.length < before.length + after.length || !new.text.startsWith(before) || !new.text.endsWith(after)) return null
    return new.text.substring(before.length, new.text.length - after.length)
}

/** 클립보드에서 읽은 글을 넣고 커서가 그 끝에 있으면 붙여넣기 */
private fun RichTextState.isPaste(typed: String?, new: TextFieldValue): Boolean =
    !typed.isNullOrEmpty() && pendingClipboardPlainText?.lines() == typed.lines() &&
        new.selection == TextRange(selection.min + typed.length)

/** 여러 줄이나 글머리에 걸쳐 고른 글이 바뀜 */
private fun RichTextState.picksLines(new: TextFieldValue): Boolean {
    val body = lineAt(selection.min).body
    return new.text != textFieldValue.text && !selection.collapsed && (selection.min < body.min || selection.max > body.max)
}

/**
 * 고른 글을 지운 뒤 [typed]를 넣음. 커서와 조합 중인 글자는 [new]를, 서식은 고른 첫 글자를 따름
 * 라이브러리는 한 번에 바꾸면서 글만 견주어 바뀐 곳을 찾아, 글머리가 함께 빠지면 넣은 글이나 커서가 다른 자리로 감
 */
private fun RichTextState.replace(typed: String, new: TextFieldValue) {
    val start = selection.min
    val letter = maxOf(start, lineAt(start).body.min)
    val style = getSpanStyle(TextRange(letter, letter + 1))
    removePicked()
    if (typed.isEmpty()) return
    typeWith(style)
    val moved = selection.min - start

    fun TextRange.moved() = TextRange(this.start + moved, end + moved)
    val text = textFieldValue.text.replaceRange(selection.min, selection.min, typed)
    onTextFieldValueChange(TextFieldValue(text, new.selection.moved(), new.composition?.moved()))
}

/**
 * 고른 글을 지우고 뒤에 남은 글 바로 앞에 커서를 둠. 글머리는 일부만 골라도 모두 지움
 * 라이브러리는 글머리가 함께 빠져도 커서를 당기지 않음
 */
private fun RichTextState.removePicked() {
    if (selection.collapsed) return
    val first = lineAt(selection.min)
    val last = lineAt(selection.max)
    val start = if (selection.min < first.body.min) first.start else selection.min
    val rest = maxOf(selection.max, last.body.min)
    val restLength = textFieldValue.text.length - rest
    removeTextRange(TextRange(start, if (selection.max > last.start) rest else selection.max))
    normalize()
    selection = TextRange(textFieldValue.text.length - restLength)
    // 다시 실행해도 커서가 이 자리에 놓임
    history.onAfterCommit(CommitTrigger.Structural)
}

/**
 * 고른 글을 지운 뒤 커서 자리에 붙여넣음. 되돌리기 한 번으로 돌아감
 * 라이브러리는 지우기 전 자리에 넣어, 지우면서 글머리가 빠지면 뒤에 남은 글자 사이로 들어감
 */
private fun RichTextState.paste(html: String) {
    history.onCommit(CommitTrigger.Paste, history.captureForCommit(0))
    val from = lineAt(selection.min)
    val withBullet = !selection.collapsed && selection.min < from.body.min
    removePicked()
    selection = TextRange(maxOf(selection.min, lineAt(selection.min).body.min))
    insertParagraphs(linesToPaste(html, from, withBullet).richParagraphList, selection.min)
    history.onAfterCommit(CommitTrigger.Paste)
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
