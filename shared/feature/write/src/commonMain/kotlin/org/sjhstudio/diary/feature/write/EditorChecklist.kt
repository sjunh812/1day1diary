package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.ChecklistEdit
import org.sjhstudio.diary.core.model.richtext.BULLET_PREFIX

/** [index]가 닿은 줄의 체크리스트 표시. 항목이 아니면 null */
internal fun RichTextState.checkMarkAt(index: Int): TextRange? {
    val lines = annotatedString.paragraphStyles
    val line = lines.indexOfLast { it.start <= index }
    val start = lines[line].start
    val end = lines.getOrNull(line + 1)?.start?.minus(1) ?: annotatedString.length
    val mark = TextRange(start, start + Checklist.PREFIX.length)
    return mark.takeIf { it.max <= end && Checklist.startsItem(annotatedString.text, start) }
}

/** 표시 바로 뒤에서 다음 줄 앞까지 고르면 줄째 고른 것으로 보고 표시까지 넓힘 */
internal fun RichTextState.withLineMark(range: TextRange): TextRange {
    val mark = checkMarkAt(range.min)
    val wholeLines = !range.collapsed && annotatedString.paragraphStyles.any { it.start == range.max }
    return if (wholeLines && mark?.max == range.min) TextRange(mark.min, range.max) else range
}

/** 표시의 일부만 지우거나 앞줄에 이으면 표시가 글자로 남아, 표시까지 지울 범위로 넓힘 */
internal fun RichTextState.withWholeMarks(range: TextRange): TextRange {
    if (range.collapsed) return range
    val first = checkMarkAt(range.min)
    val start = if (first != null && range.min < first.max) first.min else range.min
    val joins = annotatedString.paragraphStyles.none { it.start == start }
    val last = checkMarkAt(range.max)?.takeIf { joins || range.max > it.min }
    return TextRange(start, maxOf(range.max, last?.max ?: range.max))
}

/**
 * 체크리스트 항목에서 줄을 바꾸면 다음 줄도 항목으로 이어 감. 항목이 아니면 거짓
 * 표시 바로 뒤면 위에 새 항목을 넣어 원래 표시가 글을 따라가게 하고, [endsEmpty]면 빈 항목은 일반 줄로 바꿈
 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.breakCheck(index: Int, endsEmpty: Boolean): Boolean {
    val mark = checkMarkAt(index) ?: return false
    val empty = lineAt(index).body.max == mark.max
    when {
        empty && endsEmpty -> removeTextRange(mark)

        empty || index > mark.max -> addTextAtIndex(maxOf(index, mark.max), "\n" + Checklist.PREFIX)

        else -> history.group {
            addTextAtIndex(mark.min, Checklist.PREFIX + "\n")
            selection = TextRange(mark.max + Checklist.PREFIX.length + 1)
        }
    }
    return true
}

/** 커서가 놓인 항목의 표시. 줄째 복사한 글을 표시 앞에 넣으면 항목 위에 들어가므로 null */
internal fun RichTextState.itemToJoin(pasted: String): TextRange? {
    val at = selection.min
    val above = pasted.endsWith('\n') && !Checklist.startsItem(pasted, 0)
    return checkMarkAt(at)?.takeUnless { at == it.min && above }
}

/** 항목 [mark]의 글에 커서를 둠. 표시로 시작하는 [text]를 글 맨 앞에 넣으면 원래 표시는 지움 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.joinItem(mark: TextRange, text: String) {
    val at = maxOf(selection.min, mark.max)
    val replaces = at == mark.max && Checklist.startsItem(text, 0)
    if (replaces) removeTextRange(mark)
    selection = TextRange(if (replaces) mark.min else at)
}

/** 목록 칸이나 체크리스트 항목([check])에 붙여넣은 [text]의 줄을 같은 꼴로 바꿈. 글자를 치는 동안에는 줄을 찾지 않음 */
internal fun RichTextState.pastedInto(at: Int, check: TextRange?, text: String): String {
    val line = if ('\n' in text || leadingMark(text).isNotEmpty()) lineAt(at) else null
    if (line == null || (check == null && !line.isItem)) return text
    val edits = itemEdits(text, joins = at > (check?.max ?: line.body.min), check = check?.let { annotatedString.text[it.min] })
    return edits.fold(text) { new, edit -> new.replaceRange(edit.start, edit.end, edit.text) }
}

/**
 * 체크리스트 항목이나 목록 칸에 넣는 [text]의 줄을 같은 꼴로 이어 가는 편집. 뒤에서부터 돌려줌
 * 글자로 붙어 온 글머리와 표시는 빼고, 체크리스트면 줄마다 표시를 둠. 표시가 붙어 온 줄은 그 표시를 씀
 * [joins]면 첫 줄이 앞 글에 이어짐. 이때 한 줄만 넣으면 고른 글 그대로 둠
 * [check]는 항목의 표시 글자이고 원래 글과 이어지는 마지막 줄에 둠. 목록 칸이면 null
 */
internal fun itemEdits(text: String, joins: Boolean, check: Char?): List<ChecklistEdit> {
    val lines = text.split('\n')
    if (lines.size == 1 && (joins || leadingMark(text).isEmpty())) return emptyList()
    var next = text.length + 1
    return lines.indices.reversed().mapNotNull { i ->
        val start = next - lines[i].length - 1
        next = start
        val old = leadingMark(lines[i])
        val new = when {
            check == null || (joins && i == 0) -> ""
            Checklist.isItem(old) -> old
            i == lines.lastIndex -> if (joins) Checklist.PREFIX else "$check "
            i > 0 && lines[i].isEmpty() -> ""
            else -> Checklist.PREFIX
        }
        ChecklistEdit(start, start + old.length, new).takeIf { new != old }
    }
}

/** 줄 맨 앞에 글자로 붙어 온 글머리나 체크리스트 표시 */
internal fun leadingMark(line: String): String =
    line.take(BULLET_PREFIX.length).takeIf { it == BULLET_PREFIX || Checklist.isItem(it) }.orEmpty()
