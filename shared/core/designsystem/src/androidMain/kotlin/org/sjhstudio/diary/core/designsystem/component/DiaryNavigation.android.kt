package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter

private val BarHeight = 64.dp
private val BarMaxWidth = 480.dp

@Composable
private fun barBottom(): Dp = maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), DiarySpacing.x4)

@Composable
actual fun diaryNavigationBarHeight(): Dp = BarHeight + barBottom()

actual val DiaryNavigationBarFloatsAbove: Boolean = false

@Composable
actual fun DiaryNavigationBar(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    reduceMotion: Boolean
) {
    DiaryGlassTabs(
        items,
        selected,
        onSelect,
        modifier
            .padding(horizontal = LocalScreenGutter.current)
            .padding(bottom = barBottom())
            .widthIn(max = BarMaxWidth)
            .fillMaxWidth()
            .height(BarHeight),
        reduceMotion = reduceMotion
    )
}
