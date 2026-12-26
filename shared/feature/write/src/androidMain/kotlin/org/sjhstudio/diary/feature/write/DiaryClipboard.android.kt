package org.sjhstudio.diary.feature.write

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.AndroidClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.nativeClipboardManager

internal actual val iosInput = false

internal actual fun diaryClipboard(editor: EditorClipboard, platform: Clipboard): Clipboard = DiaryAndroidClipboard(editor, platform)

/** Compose는 AndroidClipboard에서 시스템 클립보드를 찾음 */
@SuppressLint("VisibleForTests")
private class DiaryAndroidClipboard(private val editor: EditorClipboard, private val platform: Clipboard) : AndroidClipboard {
    override val clipboardManager: ClipboardManager
        get() = platform.nativeClipboardManager

    override suspend fun getClipEntry(): ClipEntry? {
        val entry = platform.getClipEntry()
        val item = entry?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        editor.preparePaste(item?.htmlText?.let { html -> item.text?.let { ClipboardText(it.toString(), html) } })
        return entry
    }

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val item = clipEntry?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        val content = editor.copy(item?.text?.toString())
        if (clipEntry == null || content == null) return platform.setClipEntry(clipEntry)
        platform.setClipEntry(ClipEntry(ClipData.newHtmlText("rich text", content.plain, content.html)))
    }
}
