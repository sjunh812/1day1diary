package org.sjhstudio.diary.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.layout.height
import androidx.glance.layout.width
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/** `docs/design.md` "홈 화면 위젯"의 안드로이드 값 */
internal object WidgetMetrics {
    val Padding = 18.dp
    val PickFace = 44.dp
    val WeekFace = 38.dp
    val RecentFace = 22.dp
    val LineFace = 24.dp
    val Mark = 56.dp
    val BodyLine = 22.dp
}

/** 카드 위아래 여백. 한 줄짜리 낮은 칸은 제목과 날짜가 들어가게 줄임 */
internal fun verticalPadding(height: Dp): Dp = ((height - LOW_CONTENT) / 2).coerceIn(4.dp, WidgetMetrics.Padding)

private val LOW_CONTENT = 42.dp

/** 제목과 내용 사이. 낮은 칸 10부터 24까지 */
internal fun headGap(height: Dp): Dp = (10.dp + (height - 160.dp) * HEAD_GAP_GROWTH).coerceIn(10.dp, 24.dp)

/** 제목과 내용의 높이 합이 [content]일 때의 사이. 다 들어가지 않으면 null */
internal fun headGap(height: Dp, content: Dp): Dp? =
    minOf(headGap(height), height - WidgetMetrics.Padding * 2 - content).takeIf { it >= LEAST_HEAD_GAP }

private val LEAST_HEAD_GAP = 6.dp

/** 동그라미 그림과 그 아래 글의 사이. 낮은 칸에서는 10까지 좁히고, 그래도 다 들어가지 않으면 null */
internal fun markGap(gap: Dp, height: Dp, text: Dp): Dp? = minOf(gap, height - text - WidgetMetrics.Mark).takeIf { it >= LEAST_MARK_GAP }

private val LEAST_MARK_GAP = 10.dp

private const val HEAD_GAP_GROWTH = 0.35f

/** 놓인 칸의 크기 이름. 통계와 배치에 함께 씀 */
internal fun DpSize.widgetSize(kind: WidgetKind): WidgetSize = when {
    width < 240.dp -> WidgetSize.SMALL
    kind == WidgetKind.TODAY && height < 120.dp -> WidgetSize.ROW
    kind == WidgetKind.MONTH && height >= 280.dp -> WidgetSize.LARGE
    else -> WidgetSize.MEDIUM
}
