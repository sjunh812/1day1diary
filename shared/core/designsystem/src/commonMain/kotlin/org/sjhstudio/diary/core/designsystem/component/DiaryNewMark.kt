package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/**
 * 유리 칩 오른쪽 위의 새 소식 표시(`docs/design.md` 상태 칩). 지름 16 원에 N
 * 둥근 모서리의 45° 지점에 가운데를 둠. iOS 26 유리 버튼의 배지와 같은 자리
 * N은 글자가 아닌 그림이라 고른 글꼴·글자 크기와 상관없이 같음(탭 배지와 같음)
 * [glyph]는 그릴 때마다 다시 채우는 빈 경로
 */
internal fun DrawScope.drawNewMark(glyph: Path, color: Color, onColor: Color) {
    val inset = size.height / 2 * (1 - 1 / sqrt(2f))
    val center = Offset(size.width - inset, inset)
    drawCircle(color, NewMarkSize.toPx() / 2, center)

    val width = GlyphWidth.toPx()
    val height = GlyphHeight.toPx()
    val stem = GlyphStem.toPx()
    glyph.rewind()
    glyph.moveTo(stem / 2, height)
    glyph.lineTo(stem / 2, 0f)
    glyph.lineTo(width - stem / 2, height)
    glyph.lineTo(width - stem / 2, 0f)
    // 뾰족한 이음매를 위아래 선에서 잘라 N의 끝을 평평하게
    translate(center.x - width / 2, center.y - height / 2) {
        clipRect(0f, 0f, width, height) {
            drawPath(glyph, onColor, style = Stroke(stem, miter = GLYPH_MITER, join = StrokeJoin.Miter))
        }
    }
}

private val NewMarkSize = 16.dp
private val GlyphWidth = 6.5.dp
private val GlyphHeight = 7.dp
private val GlyphStem = 1.6.dp
private const val GLYPH_MITER = 8f
