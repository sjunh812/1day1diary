package org.sjhstudio.diary.core.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/**
 * 홈 화면에 [kind]를 놓은 모습. 남는 자리는 앱 자리
 * [size]가 있으면 그 크기 하나만, 없으면 중과 소를 함께. 바깥 여백과 사이가 모두 [GAP]이고 늘 가로세로 네 칸이라 크기를 바꿔도 높이가 같음
 */
@Composable
fun WidgetHomePicture(kind: WidgetKind, sample: WidgetSample?, modifier: Modifier = Modifier, size: WidgetSize? = null) =
    BoxWithConstraints(modifier.fillMaxWidth().clip(DiaryShapes.r20).background(DiaryTheme.colors.sunken).padding(GAP)) {
        val cell = (maxWidth - GAP * (HOME_COLUMNS - 1)) / HOME_COLUMNS
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            val first = size ?: WidgetSize.MEDIUM
            WidgetWithApps(kind, first, sample, cell)
            if (size == null) WidgetWithApps(kind, WidgetSize.SMALL, sample, cell) else Apps(HOME_COLUMNS, HOME_ROWS - first.rows, cell)
        }
    }

/** 위젯과 그 오른쪽에 남는 앱 자리 */
@Composable
private fun WidgetWithApps(kind: WidgetKind, size: WidgetSize, sample: WidgetSample?, cell: Dp) =
    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
        WidgetPicture(kind.picture(size), sample, height = span(size.rows, cell), width = span(size.columns, cell))
        Apps(HOME_COLUMNS - size.columns, size.rows, cell)
    }

private fun span(cells: Int, cell: Dp): Dp = cell * cells + GAP * (cells - 1)

/** 네 가지를 한 번에. 위 줄은 소와 중, 아래 줄은 중과 소. 바깥 여백과 위젯 사이가 모두 [GROUP_GAP] */
@Composable
fun WidgetGroupPicture(sample: WidgetSample?, background: Color, modifier: Modifier = Modifier) =
    BoxWithConstraints(modifier.fillMaxWidth().clip(DiaryShapes.r20).background(background).padding(GROUP_GAP)) {
        val smallShare = WidgetPicture.TODAY_SMALL.width / (WidgetPicture.TODAY_SMALL.width + WidgetPicture.TODAY_MEDIUM.width)
        val height = (maxWidth - GROUP_GAP) * smallShare
        Column(verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
            Row(horizontalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
                WidgetPicture(WidgetPicture.TODAY_MOOD, sample, height)
                WidgetPicture(WidgetPicture.STREAK_MEDIUM, sample, height)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
                WidgetPicture(WidgetPicture.MONTH_MEDIUM, sample, height)
                WidgetPicture(WidgetPicture.MEMORY_SMALL, sample, height)
            }
        }
    }

@Composable
private fun Apps(columns: Int, rows: Int, size: Dp) {
    if (columns == 0 || rows == 0) return
    val shape = RoundedCornerShape(size * APP_CORNER)
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                repeat(columns) { Box(Modifier.size(size).background(DiaryTheme.colors.textPrimary.copy(alpha = APP_ALPHA), shape)) }
            }
        }
    }
}

private fun WidgetKind.picture(size: WidgetSize): WidgetPicture = when (this) {
    WidgetKind.TODAY -> when (size) {
        WidgetSize.SMALL -> WidgetPicture.TODAY_SMALL
        WidgetSize.ROW -> WidgetPicture.TODAY_ROW
        else -> WidgetPicture.TODAY_MEDIUM
    }

    WidgetKind.STREAK -> if (size == WidgetSize.SMALL) WidgetPicture.STREAK_SMALL else WidgetPicture.STREAK_MEDIUM

    WidgetKind.MONTH -> when (size) {
        WidgetSize.SMALL -> WidgetPicture.MONTH_SMALL
        WidgetSize.LARGE -> WidgetPicture.MONTH_LARGE
        else -> WidgetPicture.MONTH_MEDIUM
    }

    WidgetKind.MEMORY -> if (size == WidgetSize.SMALL) WidgetPicture.MEMORY_SMALL else WidgetPicture.MEMORY_MEDIUM
}

private const val HOME_ROWS = 4
private val GAP = DiarySpacing.x6
private val GROUP_GAP = DiarySpacing.x4

/** 앱 아이콘 모서리 비율. 두 기기가 같음 */
private const val APP_CORNER = 0.24f
private const val APP_ALPHA = 0.06f
