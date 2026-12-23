@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.paragraph.type.DefaultParagraph
import com.mohamedrejeb.richeditor.paragraph.type.UnorderedList
import org.sjhstudio.diary.core.model.richtext.lineToClipboard

/**
 * 일기 편집기의 클립보드. 복사와 잘라내기는 [copied]를 올림
 * iOS 붙여넣기는 글을 꺼낼 때만 HTML을 읽음
 */
internal expect fun diaryClipboard(state: RichTextState, platform: Clipboard, copied: () -> CopiedText?): Clipboard

/**
 * 클립보드에 올릴 글. HTML은 줄을 `br`로 이음([textIn])
 * 라이브러리는 줄마다 `p`를 올려 다른 앱에 붙여넣으면 줄 사이에 빈 줄이 생김
 */
internal class CopiedText(val plain: String, val html: String)

/**
 * 고른 글. 목록은 줄마다 글머리를 붙이고, 한 칸 안에서 고른 글은 글만 옮김
 * 라이브러리는 고른 끝의 줄바꿈과 빈 줄을 빼고 칸의 일부만 골라도 목록 한 칸으로 내보내, 줄마다 글만 꺼내 이음
 */
internal fun RichTextState.textIn(range: TextRange): CopiedText {
    val lines = lines().filter { range.max >= it.start && range.min <= it.body.max }
    val inItem = lines.size == 1 && range.min >= lines.first().body.min
    val plain = ArrayList<String>()
    val html = ArrayList<String>()
    for (line in lines) {
        val body = line.body
        val picked = TextRange(range.min.coerceIn(body.min, body.max), range.max.coerceIn(body.min, body.max))
        // 줄 앞뒤의 줄바꿈만 고른 칸에는 글머리를 붙이지 않음
        val hasBullet = line.isItem && !inItem && range.min < body.max && range.max > line.start
        val bullet = if (hasBullet) BULLET else ""
        plain += bullet + annotatedString.text.substring(picked.min, picked.max)
        html += bullet + if (picked.collapsed) "" else lineToClipboard(toHtml(picked))
    }
    return CopiedText(plain.joinToString("\n"), html.joinToString("<br>"))
}

/**
 * [from]줄에서 시작한 자리에 붙여넣을 줄. 목록 칸이었으면 줄마다 목록 칸으로 바꾸고 글자로 붙어 온 글머리를 뺌
 * 글머리까지 고르고 바꾸면([withBullet]) 글머리가 없던 줄은 목록으로 만들지 않음
 * 칸 중간에 넣는 한 줄은 고른 글 그대로 둠
 * 라이브러리는 빈 칸에 붙여넣으면 목록을 풀고, 여러 줄이면 둘째 줄부터 글머리를 붙이지 않음
 */
internal fun RichTextState.linesToPaste(html: String, from: EditorLine, withBullet: Boolean): RichTextState {
    val pasted = RichTextState().apply { setHtml(html) }
    val lines = pasted.richParagraphList
    // 이 표시가 남으면 앞줄을 목록으로 바꿨을 때 뒷줄까지 한 칸으로 저장됨
    lines.forEach { it.isFromLineBreak = false }
    if (!from.isItem) return pasted
    val landing = lineAt(selection.min)
    val ownsItem = selection.min <= landing.body.min || lines.size > 1
    for (line in lines.filter { it.type is DefaultParagraph }) {
        val text = line.getFirstNonEmptyChild()
        // 줄바꿈으로 끝나는 글의 마지막 빈 줄은 뒤에 남은 줄과 이어짐
        val joins = line === lines.last() && text == null && landing.isItem
        if (withBullet && !joins && text?.text?.startsWith(BULLET) != true) continue
        line.type = UnorderedList(initialLevel = from.level)
        if (ownsItem) text?.let { it.text = it.text.removePrefix(BULLET) }
    }
    return pasted
}

private const val BULLET = "• "
