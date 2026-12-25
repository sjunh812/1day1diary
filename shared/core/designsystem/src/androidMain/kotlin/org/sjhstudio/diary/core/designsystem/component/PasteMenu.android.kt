package org.sjhstudio.diary.core.designsystem.component

import android.annotation.SuppressLint
import android.content.ClipboardManager
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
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

/** 입력칸은 메뉴를 닫을 때 자리를 (0, 0)으로 알림. 메뉴가 서서히 사라지는 삼성 휴대폰에서는 화면 맨 위에 하나 더 보임 */
@Composable
actual fun SteadyMenu(field: @Composable () -> Unit) {
    val platform = LocalTextContextMenuToolbarProvider.current
    val menu = remember(platform) { platform?.let(::PlacedMenuProvider) }
    CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides menu, content = field)
}

private class PlacedMenuProvider(private val platform: TextContextMenuProvider) : TextContextMenuProvider {
    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) =
        platform.showTextContextMenu(PlacedMenu(dataProvider))
}

private class PlacedMenu(private val menu: TextContextMenuDataProvider) : TextContextMenuDataProvider by menu {
    private var place = Rect.Zero

    override fun contentBounds(destinationCoordinates: LayoutCoordinates): Rect {
        val bounds = menu.contentBounds(destinationCoordinates)
        if (bounds.size != Size.Zero) place = bounds
        return place
    }
}
