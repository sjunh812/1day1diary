package org.sjhstudio.diary.feature.write

import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.RichTextState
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

internal fun RichTextState.textIn(range: TextRange) = CopiedText(toText(range), editorToClipboard(toHtml(range)))
