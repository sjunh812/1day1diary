@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.AndroidClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.nativeClipboardManager
import com.mohamedrejeb.richeditor.clipboard.createRichTextClipboardManager
import com.mohamedrejeb.richeditor.model.RichTextState

internal actual fun diaryClipboard(state: RichTextState, platform: Clipboard, copied: () -> CopiedText?): Clipboard =
    DiaryAndroidClipboard(platform, createRichTextClipboardManager(richTextState = state, clipboard = platform), copied)

/** Compose가 `AndroidClipboard`로 플랫폼 클립보드를 찾아 그 꼴을 지킴(라이브러리 #744) */
@SuppressLint("VisibleForTests")
private class DiaryAndroidClipboard(private val platform: Clipboard, private val rich: Clipboard, private val copied: () -> CopiedText?) :
    AndroidClipboard,
    Clipboard by rich {
    override val clipboardManager: ClipboardManager
        get() = platform.nativeClipboardManager

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val text = copied()
        if (clipEntry == null || text == null) return rich.setClipEntry(clipEntry)
        platform.setClipEntry(ClipEntry(ClipData.newHtmlText("rich text", text.plain, text.html)))
    }
}
