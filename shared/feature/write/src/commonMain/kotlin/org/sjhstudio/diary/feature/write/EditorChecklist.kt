package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.model.Checklist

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

/** [pasted]를 넣을 자리에 커서를 둠. 표시가 달린 글은 그 표시를 쓰고, 줄째 붙이면 항목 위에 넣음 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.placeByCheck(pasted: String) {
    val at = selection.min
    val mark = checkMarkAt(at)?.takeIf { at <= it.max } ?: return
    val hasMark = Checklist.startsItem(pasted, 0)
    val above = pasted.endsWith('\n') && (hasMark || at == mark.min)
    if (hasMark && !above) removeTextRange(mark)
    selection = TextRange(if (hasMark || above) mark.min else mark.max)
}
