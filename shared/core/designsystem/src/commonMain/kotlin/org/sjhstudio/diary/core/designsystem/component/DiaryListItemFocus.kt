package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.Dp

/** 상단 바나 하단 시스템 영역에 완전히 가려진 목록 항목은 화면 읽기와 키보드 초점에서 뺀다. */
@Composable
fun Modifier.diaryListItemFocus(): Modifier {
    val top = LocalTopBarSpace.current
    if (top <= Dp.Hairline) return this
    val density = LocalDensity.current
    val bottom = LocalWindowInfo.current.containerSize.height - WindowInsets.navigationBars.getBottom(density)
    return listItemFocusBetween(with(density) { top.roundToPx() }, bottom)
}

@Composable
internal fun Modifier.listItemFocusBetween(top: Int, bottom: Int): Modifier {
    var covered by remember(top, bottom) { mutableStateOf(false) }
    val tracked =
        onGloballyPositioned {
            val y = it.positionInRoot().y
            covered = y + it.size.height <= top || (bottom > top && y >= bottom)
        }
    return if (covered) {
        tracked
            .clearAndSetSemantics { hideFromAccessibility() }
            .focusProperties { onEnter = { cancelFocusChange() } }
    } else {
        tracked
    }
}
