@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.paragraph.type.UnorderedList

/** 편집기 한 줄의 자리. [start]는 글머리를 포함한 줄 맨 앞, [body]는 글머리를 뺀 글, [level]은 목록 깊이(목록이 아니면 0) */
internal class EditorLine(val start: Int, val body: TextRange, val level: Int) {
    val isItem get() = level > 0
}

internal fun RichTextState.lines(): List<EditorLine> = richParagraphList.map { paragraph ->
    val bullet = paragraph.type.startRichSpan.textRange
    val end = paragraph.children.lastOrNull()?.fullTextRange?.max ?: bullet.max
    EditorLine(bullet.min, TextRange(bullet.max, end), (paragraph.type as? UnorderedList)?.level ?: 0)
}

/** [index]가 닿은 줄 */
internal fun RichTextState.lineAt(index: Int): EditorLine = lines().last { index >= it.start }
