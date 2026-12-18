package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize

/** 아이콘 하나. 크기는 `DiaryIconSize` 네 단계만 씀 */
@Composable
fun DiaryIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = DiaryIconSize.i24
) {
    Image(
        painter = rememberDiaryIconPainter(imageVector, tint),
        contentDescription = contentDescription,
        modifier = modifier.size(size)
    )
}

@Composable
internal fun rememberDiaryIconPainter(imageVector: ImageVector, tint: Color): Painter {
    val shapes = remember(imageVector) { imageVector.root.filterIsInstance<VectorPath>().map(::IconShape) }
    return remember(shapes, tint) { IconPainter(shapes, imageVector.viewportWidth, tint) }
}

private class IconShape(source: VectorPath) {
    val path: Path = source.pathData.toPath().apply { fillType = source.pathFillType }
    val filled = source.fill != null
    val stroke =
        source.stroke?.let { Stroke(source.strokeLineWidth, source.strokeLineMiter, source.strokeLineCap, source.strokeLineJoin) }
}

/**
 * 아이콘을 선 그대로 그림
 * 기본 벡터 그리기는 처음 크기의 비트맵을 저장해 두고 늘려, 유리 버튼이 커질 때 흐려짐
 */
private class IconPainter(private val shapes: List<IconShape>, private val viewport: Float, private val tint: Color) : Painter() {
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() = scale(size.minDimension / viewport, pivot = Offset.Zero) {
        for (shape in shapes) {
            if (shape.filled) drawPath(shape.path, tint)
            shape.stroke?.let { drawPath(shape.path, tint, style = it) }
        }
    }
}
