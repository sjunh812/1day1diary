@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import com.mohamedrejeb.richeditor.clipboard.createRichTextClipboardManager
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.cinterop.BetaInteropApi
import org.sjhstudio.diary.core.model.richtext.editorToClipboard
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding

internal actual fun diaryClipboard(state: RichTextState, platform: Clipboard): Clipboard =
    DiaryIosClipboard(state, platform, createRichTextClipboardManager(richTextState = state, clipboard = platform))

/**
 * 붙여넣을 글이 있는지 볼 때는 내용을 읽지 않고, 글을 꺼낼 때(붙여넣기) HTML을 함께 읽음
 * 라이브러리는 확인만 해도 내용을 읽어 다른 앱 글이면 iOS가 붙여넣기 허용을 물음
 */
private class DiaryIosClipboard(private val state: RichTextState, private val platform: Clipboard, private val rich: Clipboard) :
    Clipboard by rich {
    @OptIn(ExperimentalComposeUiApi::class)
    override suspend fun getClipEntry(): ClipEntry? {
        val entry = platform.getClipEntry()
        if (entry == null || !state.config.richClipboardEnabled) return entry
        val readText = entry.getPlainTextLambda
        entry.getPlainTextLambda = {
            pickUpHtml()
            readText()
        }
        return entry
    }

    @OptIn(BetaInteropApi::class)
    private fun pickUpHtml() {
        val pasteboard = platform.nativeClipboard
        val data = pasteboard.dataForPasteboardType(HTML_TYPE) ?: return
        val html = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString() ?: return
        state.pendingClipboardHtml = html
        state.pendingClipboardPlainText = pasteboard.string
    }

    @OptIn(ExperimentalComposeUiApi::class, BetaInteropApi::class)
    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val copied = state.copySelection
        if (clipEntry == null || copied == null || copied.collapsed) return rich.setClipEntry(clipEntry)
        val text = state.toText(copied)
        val html = NSString.create(string = editorToClipboard(state.toHtml(copied))).dataUsingEncoding(NSUTF8StringEncoding)
        val plain = NSString.create(string = text).dataUsingEncoding(NSUTF8StringEncoding)
        if (html == null || plain == null) return rich.setClipEntry(clipEntry)
        platform.nativeClipboard.items = listOf(mapOf(HTML_TYPE to html, PLAIN_TYPE to plain))
    }

    private companion object {
        const val HTML_TYPE = "public.html"
        const val PLAIN_TYPE = "public.utf8-plain-text"
    }
}
