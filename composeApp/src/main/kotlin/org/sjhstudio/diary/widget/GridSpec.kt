package org.sjhstudio.diary.widget

import androidx.compose.ui.unit.Dp

/** 달력 칸의 자리. 칸 크기와 가로세로 간격 */
internal class GridSpec(val cell: Dp, val pitchX: Dp, val pitchY: Dp, val weeks: Int, val numbers: Boolean) {
    val width: Dp get() = pitchX * (COLUMNS - 1) + cell
    val height: Dp get() = pitchY * (weeks - 1) + cell

    companion object {
        const val COLUMNS = 7

        /** 양 끝이 [width]에 붙음. 낮은 칸은 얼굴만 줄고 가로 사이가 벌어짐 */
        fun spread(width: Dp, height: Dp, weeks: Int, gap: Dp): GridSpec {
            val square = square(width, height, weeks, want = width, gap)
            return GridSpec(square.cell, (width - square.cell) / (COLUMNS - 1), square.pitchY, weeks, numbers = false)
        }

        /** 폭과 높이 가운데 모자란 쪽에 맞춤 */
        fun square(width: Dp, height: Dp, weeks: Int, want: Dp, gap: Dp): GridSpec {
            val cell = minOf(want, (width - gap * (COLUMNS - 1)) / COLUMNS, (height - gap * (weeks - 1)) / weeks)
            return GridSpec(cell, cell + gap, cell + gap, weeks, numbers = false)
        }
    }
}
