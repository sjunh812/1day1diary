package org.sjhstudio.diary.feature.write

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.UIKit.UIPasteboard

internal actual val iosInput = true

internal actual fun diaryClipboard(editor: EditorClipboard, platform: Clipboard): Clipboard =
    DiaryIosClipboard(editor, platform, UIPasteboard.generalPasteboard)

/** 상태 기반 입력칸은 붙여넣기 가능 여부를 hasStrings로만 확인하고 붙여넣을 때 getClipEntry를 호출 */
internal class DiaryIosClipboard(
    private val editor: EditorClipboard,
    private val platform: Clipboard,
    private val pasteboard: UIPasteboard
) : Clipboard by platform {
    override suspend fun getClipEntry(): ClipEntry? {
        val entry = platform.getClipEntry()
        editor.preparePaste(if (entry == null) null else readHtml())
        return entry
    }

    @OptIn(BetaInteropApi::class)
    private fun readHtml(): ClipboardText? {
        val data = pasteboard.dataForPasteboardType(HTML_TYPE) ?: return null
        val html = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
        val text = pasteboard.string
        return if (html != null && text != null) ClipboardText(text, html) else null
    }

    @OptIn(BetaInteropApi::class, ExperimentalComposeUiApi::class)
    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val content = editor.copy(clipEntry?.getPlainText())
        if (clipEntry == null || content == null) return platform.setClipEntry(clipEntry)
        val html = NSString.create(string = content.html).dataUsingEncoding(NSUTF8StringEncoding)
        val plain = NSString.create(string = content.plain).dataUsingEncoding(NSUTF8StringEncoding)
        if (html == null || plain == null) return platform.setClipEntry(clipEntry)
        pasteboard.items = listOf(mapOf(HTML_TYPE to html, PLAIN_TYPE to plain))
    }

    private companion object {
        const val HTML_TYPE = "public.html"
        const val PLAIN_TYPE = "public.utf8-plain-text"
    }
}
