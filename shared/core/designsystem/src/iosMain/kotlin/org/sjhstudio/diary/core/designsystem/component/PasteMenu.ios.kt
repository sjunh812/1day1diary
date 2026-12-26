package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/** 항목을 고르면 iOS가 메뉴를 먼저 닫아 입력칸이 정리를 건너뛰고, 글이 바뀔 때 메뉴가 다시 열림(CMP-10896) */
@Composable
actual fun PasteMenu(field: @Composable (Modifier) -> Unit) {
    val platform = LocalTextToolbar.current
    val menu = remember(platform) { FieldMenu(platform) }
    CompositionLocalProvider(LocalTextToolbar provides menu) { field(Modifier) }
}

/** iOS 메뉴는 닫힐 때 자리를 옮기지 않음 */
@Composable
actual fun SteadyMenu(field: @Composable () -> Unit) = field()

private class FieldMenu(private val platform: TextToolbar) : TextToolbar {
    /** 화면에 보이는지와 상관없이 입력칸이 연 메뉴를 정리할 때까지 Shown */
    override var status = TextToolbarStatus.Hidden
        private set

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        status = TextToolbarStatus.Shown
        platform.showMenu(rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested)
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        platform.hide()
    }
}
