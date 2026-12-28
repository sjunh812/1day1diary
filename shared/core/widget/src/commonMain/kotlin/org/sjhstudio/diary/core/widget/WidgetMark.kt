package org.sjhstudio.diary.core.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.ui.isDark

/** 연필, 자물쇠, 체크를 담는 옅은 강조 동그라미. 아이폰은 `Look.swift`의 `Mark` */
object WidgetMark {
    /** 동그라미에서 그림이 차지하는 몫 */
    const val ICON = 0.5f

    /** 체크 선. 작아져도 묻히지 않게 동그라미보다 천천히 줄임 */
    fun checkLine(circle: Dp): Dp = 0.8.dp + circle * CHECK_GROWTH

    /** 다크의 `selected`는 카드보다 어두워 가라앉음 */
    fun circle(colors: DiaryColors): Color =
        if (isDark(colors.canvas)) colors.accentText.copy(alpha = DARK_ALPHA).compositeOver(colors.surface) else colors.selected
}

/** 동그라미 48에서 앱의 고름 체크와 같은 2.25 */
private const val CHECK_GROWTH = 0.03f
private const val DARK_ALPHA = 0.24f
