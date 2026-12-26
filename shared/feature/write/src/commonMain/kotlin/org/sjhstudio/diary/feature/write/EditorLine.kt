package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.document.RichTextBlockType
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.model.Checklist

/** 편집기 한 줄의 자리. [start]는 글머리를 포함한 줄 맨 앞, [body]는 글머리를 뺀 글, [level]은 목록 깊이(목록이 아니면 0) */
internal class EditorLine(val start: Int, val body: TextRange, val level: Int) {
    val isItem get() = level > 0
}

@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.lines(): List<EditorLine> {
    val paragraphs = annotatedString.paragraphStyles
    return toRichTextDocument().blocks.mapIndexed { index, block ->
        val start = paragraphs[index].start
        val end = paragraphs.getOrNull(index + 1)?.start?.minus(1) ?: annotatedString.length
        val type = block.type as? RichTextBlockType.ListItem
        val level = if (type == null || type.ordered) 0 else type.indent + 1
        EditorLine(start, TextRange(end - block.text.length, end), level)
    }
}

/** [index]가 닿은 줄 */
internal fun RichTextState.lineAt(index: Int): EditorLine = lines().last { index >= it.start }

/** [line] 맨 앞의 글머리나 체크리스트 표시. 없으면 빈 범위 */
internal fun RichTextState.markOf(line: EditorLine): TextRange {
    val isCheck = line.body.length >= Checklist.PREFIX.length && Checklist.startsItem(annotatedString.text, line.start)
    return TextRange(line.start, if (isCheck) line.start + Checklist.PREFIX.length else line.body.min)
}
