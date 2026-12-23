package org.sjhstudio.diary.app.gate

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import org.sjhstudio.diary.core.designsystem.component.DiaryRailMinWidth
import org.sjhstudio.diary.core.designsystem.component.diaryNavigationBarHeight

/** 관문을 지난 뒤 앱 틀 아래에 놓인 탭 바 높이. 레일을 쓰는 넓은 화면은 없음 */
@Composable
internal fun tabBarOverApp(): Dp {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return if (width < DiaryRailMinWidth) diaryNavigationBarHeight() else Dp.Hairline
}
