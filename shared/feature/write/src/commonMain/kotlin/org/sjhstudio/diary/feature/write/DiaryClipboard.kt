package org.sjhstudio.diary.feature.write

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.document.RichTextBlock
import com.mohamedrejeb.richeditor.document.RichTextBlockType
import com.mohamedrejeb.richeditor.document.RichTextSpanMark
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.model.richtext.BULLET_PREFIX
import org.sjhstudio.diary.core.model.richtext.bodyToEditor
import org.sjhstudio.diary.core.model.richtext.editorToBody
import org.sjhstudio.diary.core.model.richtext.lineToClipboard
import org.sjhstudio.diary.core.ui.HiddenMarks

internal expect fun diaryClipboard(editor: EditorClipboard, platform: Clipboard): Clipboard

internal data class ClipboardText(val plain: String, val html: String)

/** 입력칸이 잘라내기나 복사를 마치고 클립보드에 쓰기 전에 선택이 먼저 사라질 수 있음 */
internal class EditorClipboard(
    private val state: RichTextState,
    private val colors: () -> EditorColors,
    private val hidden: () -> HiddenMarks
) {
    class Selection(val raw: String, val content: ClipboardText)

    private var beforeEdit: Selection? = null
    private var pasted: ClipboardText? = null

    /** 지우기 전에 고른 글([picked])을 남김 */
    fun prepareCopy(picked: Selection?) {
        beforeEdit = picked
    }

    /** 지금 고른 글 */
    fun selected(): Selection? {
        val range = state.selection
        if (range.collapsed) return null
        val shown = hidden().shown(range)
        val raw = hidden().shown(state.annotatedString.text).substring(shown.min, shown.max)
        return Selection(raw, state.textIn(range))
    }

    fun copy(text: String?): ClipboardText? {
        val picked = selected() ?: beforeEdit
        beforeEdit = null
        val copied = text?.replace('\n', ' ')
        // 표시만 있는 마지막 줄까지 고르면 커서 뒤에 그린 공백이 붙어 옴
        return picked?.takeIf { it.raw == copied || it.raw + ' ' == copied }?.content
    }

    fun preparePaste(content: ClipboardText?) {
        pasted = content
    }

    @OptIn(ExperimentalRichTextApi::class)
    fun paste(new: TextFieldValue): Boolean {
        val content = pasted
        pasted = null
        val range = state.selection
        val text = state.annotatedString.text
        if (content == null || new.selection != TextRange(range.min + content.plain.length) ||
            new.text != text.replaceRange(range.min, range.max, content.plain)
        ) {
            return false
        }
        val from = state.lineAt(range.min)
        val withBullet = !range.collapsed && range.min < from.body.min
        val paragraph = state.currentParagraphStyle
        state.history.group {
            state.removePicked()
            state.selection = TextRange(maxOf(state.selection.min, state.lineAt(state.selection.min).body.min))
            state.insertHtmlAfterSelection(state.htmlToPaste(content, from, withBullet, colors()))
            // 마지막 줄은 원래 문단 서식을 이어 가고 붙여넣기 한 번으로 되돌림
            state.addParagraphStyle(paragraph)
        }
        return true
    }
}

/**
 * 고른 글. 목록은 줄마다 글머리를 붙이고, 한 칸 안에서 고른 글은 글만 옮김. 체크리스트도 줄째 고르면 표시까지 옮김
 * 라이브러리는 고른 끝의 줄바꿈과 빈 줄을 빼고 칸의 일부만 골라도 목록 한 칸으로 내보내, 줄마다 글만 꺼내 이음
 */
internal fun RichTextState.textIn(selected: TextRange): ClipboardText {
    val range = withLineMark(selected)
    val lines = lines().filter { range.max >= it.start && range.min <= it.body.max }
    val inItem = lines.size == 1 && range.min >= lines.first().body.min
    val plain = ArrayList<String>()
    val html = ArrayList<String>()
    for (line in lines) {
        val body = line.body
        val picked = TextRange(range.min.coerceIn(body.min, body.max), range.max.coerceIn(body.min, body.max))
        // 줄 앞뒤의 줄바꿈만 고른 칸에는 글머리를 붙이지 않음
        val hasBullet = line.isItem && !inItem && range.min < body.max && range.max > line.start
        val bullet = if (hasBullet) BULLET_PREFIX else ""
        plain += bullet + annotatedString.text.substring(picked.min, picked.max)
        html += bullet + if (picked.collapsed) "" else lineToClipboard(toHtml(picked))
    }
    return ClipboardText(plain.joinToString("\n"), html.joinToString("<br>"))
}

@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.htmlToPaste(content: ClipboardText, from: EditorLine, withBullet: Boolean, colors: EditorColors): String {
    // 본문에 넣지 못하는 그림은 빈 글자로 남음
    val html = content.html.replace(IMAGE, "")
    val literal = if (html.contains("<ol", ignoreCase = true)) bodyToEditor(editorToBody(html)) else html
    // 마지막 br은 편집기가 닫는 표시로 읽으므로 빈 문단으로 넘김
    val pasted = RichTextState().apply { setHtml(if (literal.endsWith("<br>")) literal + "<br>" else literal) }
    itemToJoin(content.plain)?.let { return checksToPaste(pasted, it, colors) }
    val lines = pasted.lines()
    val items = itemsToPaste(pasted, lines, from, withBullet)
    if (selection.min <= lineAt(selection.min).body.min || lines.size > 1) pasted.removeCopiedMarks(lines, items)
    val doc = pasted.toRichTextDocument()
    val blocks = doc.blocks.mapIndexed { i, block ->
        val type = if (items[i]) RichTextBlockType.ListItem(ordered = false, indent = (from.level - 1).coerceAtLeast(0)) else block.type
        block.pastedAs(type, colors)
    }
    return pasted.setRichTextDocument(doc.copy(blocks = blocks)).toHtml()
}

/** 그림 태그. 설명에 든 `>`는 태그 끝이 아님 */
private val IMAGE = Regex("""<img\b[^>"']*(?:"[^"]*"[^>"']*|'[^']*'[^>"']*)*>""", RegexOption.IGNORE_CASE)

/**
 * 다른 앱에서 복사한 줄에서 일기에 저장하는 서식만 지금 테마의 색으로 남김
 * 나머지는 저장하면 사라지고, 웹의 검은 글자는 다크 바탕에 묻혀 쓰는 동안 보이지 않음
 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextBlock.pastedAs(type: RichTextBlockType, colors: EditorColors): RichTextBlock {
    val kept = spans.mapNotNull { span ->
        when (span) {
            is RichTextSpanMark.Bold, is RichTextSpanMark.Underline -> span
            is RichTextSpanMark.FontWeight -> RichTextSpanMark.Bold(span.range).takeIf { span.weight >= FontWeight.SemiBold.weight }
            is RichTextSpanMark.TextColor -> colors.inkOf(span.argb.toInt())?.let { RichTextSpanMark.TextColor(span.range, it.argb()) }
            is RichTextSpanMark.Highlight -> colors.markOf(span.argb.toInt())?.let { RichTextSpanMark.Highlight(span.range, it.argb()) }
            else -> null
        }
    }
    // 제목은 굵은 글로 저장함
    val bold = if (headingLevel > 0 && text.isNotEmpty()) listOf(RichTextSpanMark.Bold(text.indices)) else emptyList()
    return RichTextBlock(text = text, type = type, spans = bold + kept)
}

private fun Color.argb(): Long = toArgb().toUInt().toLong()

/** 항목 [mark]에 붙여넣을 [pasted]의 줄을 항목으로 만들고 커서를 둠 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.checksToPaste(pasted: RichTextState, mark: TextRange, colors: EditorColors): String {
    val doc = pasted.toRichTextDocument()
    pasted.setRichTextDocument(doc.copy(blocks = doc.blocks.map { it.pastedAs(RichTextBlockType.Paragraph, colors) }))
    pasted.applyEdits(itemEdits(pasted.toText(), joins = selection.min > mark.max, check = annotatedString.text[mark.min]))
    joinItem(mark, pasted.toText())
    return pasted.toHtml()
}

/**
 * 붙여넣는 [lines]에서 줄마다 목록 칸으로 만들지 정함
 * 목록에 붙여넣으면 줄마다 한 칸으로 만들고, 일반 글에 붙여넣으면 줄 맨 앞에 오는 목록 줄만 칸으로 만듦
 */
private fun RichTextState.itemsToPaste(
    pasted: RichTextState,
    lines: List<EditorLine>,
    from: EditorLine,
    withBullet: Boolean
): List<Boolean> {
    val landing = lineAt(selection.min)
    return lines.mapIndexed { i, line ->
        val bullet = pasted.annotatedString.text.startsWith(BULLET_PREFIX, line.start)
        val joins = i == lines.lastIndex && line.body.collapsed && landing.isItem
        when {
            line.isItem -> false
            from.isItem -> !withBullet || joins || bullet
            else -> bullet && (i > 0 || selection.min <= landing.body.min)
        }
    }
}

private fun RichTextState.removeCopiedMarks(lines: List<EditorLine>, items: List<Boolean>) {
    for (i in lines.indices.reversed()) {
        val body = lines[i].body
        val mark = if (items[i]) leadingMark(annotatedString.text.substring(body.min, body.max)) else ""
        if (mark.isNotEmpty()) removeTextRange(TextRange(body.min, body.min + mark.length))
    }
}
