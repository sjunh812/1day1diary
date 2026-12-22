package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/**
 * 유리 칩 오른쪽 위의 새 소식 점(`docs/design.md` 상태 칩). 지름 8
 * 둥근 모서리의 45° 지점에 가운데를 둠. iOS 26 유리 버튼의 배지와 같은 자리
 */
internal fun DrawScope.drawNewDot(color: Color) {
    val inset = size.height / 2 * (1 - 1 / sqrt(2f))
    drawCircle(color, NewDotSize.toPx() / 2, Offset(size.width - inset, inset))
}

// 탭 점 6은 칩 테두리에 묻혀 한 단계 큼
private val NewDotSize = 8.dp
