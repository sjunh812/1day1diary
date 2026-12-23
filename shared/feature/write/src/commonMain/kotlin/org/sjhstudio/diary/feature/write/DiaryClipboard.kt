@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.paragraph.type.DefaultParagraph
import com.mohamedrejeb.richeditor.paragraph.type.UnorderedList
import org.sjhstudio.diary.core.model.richtext.editorToClipboard

/**
 * 일기 편집기의 클립보드. 복사와 잘라내기는 [copied]를 올림
 * iOS 붙여넣기는 글을 꺼낼 때만 HTML을 읽음
 */
internal expect fun diaryClipboard(state: RichTextState, platform: Clipboard, copied: () -> CopiedText?): Clipboard

/**
 * 클립보드에 올릴 글. HTML은 줄을 `br`로 이음([editorToClipboard])
 * 라이브러리는 줄마다 `p`를 올려 다른 앱에 붙여넣으면 줄 사이에 빈 줄이 생김
 */
internal class CopiedText(val plain: String, val html: String)

/**
 * 고른 글. 목록은 줄마다 글머리를 붙이고, 한 칸 안에서 고른 글은 글만 옮김
 * 라이브러리는 칸의 일부만 골라도 목록 한 칸으로 내보냄
 */
internal fun RichTextState.textIn(range: TextRange): CopiedText {
    val inItem = isInListItem(range)
    val plain = if (inItem) annotatedString.text.substring(range.min, range.max) else toText(range)
    return CopiedText(plain, editorToClipboard(toHtml(range), bullets = !inItem))
}

/** 글머리와 줄바꿈을 빼고 목록 한 칸의 글 안에서 골랐는지 */
private fun RichTextState.isInListItem(range: TextRange): Boolean {
    val item = listItemAt(range.min)
    return item >= 0 && range.max <= bodyOf(item).max
}

/** [index]가 글에 닿은 목록 칸의 줄 번호. 없으면 -1 */
private fun RichTextState.listItemAt(index: Int): Int = richParagraphList.indices.firstOrNull { line ->
    val body = bodyOf(line)
    richParagraphList[line].type is UnorderedList && index in body.min..body.max
} ?: -1

/** [line]번째 줄에서 글머리를 뺀 글 */
private fun RichTextState.bodyOf(line: Int): TextRange {
    val paragraph = richParagraphList[line]
    val start = paragraph.type.startRichSpan.textRange.max
    return TextRange(start, paragraph.children.lastOrNull()?.fullTextRange?.max ?: start)
}

/**
 * 붙여넣을 HTML. 목록 칸에 붙여넣으면 줄마다 목록 칸으로 바꾸고 글자로 붙어 온 글머리를 뺌
 * 칸 중간에 넣는 한 줄은 고른 글 그대로 둠
 * 라이브러리는 빈 칸에 붙여넣으면 목록을 풀고, 여러 줄이면 둘째 줄부터 글머리를 붙이지 않음
 */
internal fun RichTextState.htmlToPaste(html: String): String {
    val item = listItemAt(selection.min)
    if (item < 0) return html
    val level = (richParagraphList[item].type as UnorderedList).level
    val pasted = RichTextState().apply { setHtml(html) }
    val ownsItem = selection.min == bodyOf(item).min || pasted.richParagraphList.size > 1
    for (line in pasted.richParagraphList) {
        if (line.type !is DefaultParagraph) continue
        line.type = UnorderedList(initialLevel = level)
        line.isFromLineBreak = false
        if (ownsItem) line.getFirstNonEmptyChild()?.let { it.text = it.text.removePrefix(BULLET) }
    }
    return pasted.toHtml()
}

private const val BULLET = "• "
