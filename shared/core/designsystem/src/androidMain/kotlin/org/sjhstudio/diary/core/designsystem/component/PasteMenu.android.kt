package org.sjhstudio.diary.core.designsystem.component

import android.annotation.SuppressLint
import android.content.ClipboardManager
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AndroidClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.nativeClipboardManager

/** Compose가 클립보드를 상태로 보지 않아, 글과 커서가 그대로면 이전 메뉴를 다시 보임 */
@Composable
actual fun PasteMenu(field: @Composable (Modifier) -> Unit) {
    val platform = LocalClipboard.current
    val clipboard = remember(platform) { MenuClipboard(platform) }
    CompositionLocalProvider(LocalClipboard provides clipboard) { field(clipboard.menu) }
}

@SuppressLint("VisibleForTests")
private class MenuClipboard(private val platform: Clipboard) : AndroidClipboard {
    private var looks by mutableIntStateOf(0)

    /** 더하는 항목 없이 [looks]만 읽어, 클립보드를 다시 보면 메뉴도 새로 만듦 */
    val menu = Modifier.appendTextContextMenuComponents { looks }

    /** 입력칸은 메뉴를 열기 직전에 클립보드를 봄 */
    override val clipboardManager: ClipboardManager
        get() = platform.nativeClipboardManager.also { looks++ }

    override suspend fun getClipEntry(): ClipEntry? = platform.getClipEntry()

    override suspend fun setClipEntry(clipEntry: ClipEntry?) = platform.setClipEntry(clipEntry)
}
