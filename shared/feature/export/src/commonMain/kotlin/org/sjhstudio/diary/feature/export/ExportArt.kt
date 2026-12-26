package org.sjhstudio.diary.feature.export

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryExportSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryPaperColors
import org.sjhstudio.diary.core.export.ExportImage
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.FramedMoodFace

/** 꾸민 PDF에 넣을 그림. 화면이 그려 둔 것을 누를 때 한 번 찍음 */
class ExportLook(val dateColor: Long, val cover: ExportImage, val faces: Map<Mood, ExportImage>)

/** 표지와 기분 얼굴을 그려 둘 판 */
@Stable
internal class ExportArtLayers(val cover: GraphicsLayer, val faces: Map<Mood, GraphicsLayer>) {
    /** 그려 둔 판을 그림으로. 화면 스레드에서 부름 */
    suspend fun capture(dateColor: Long): ExportLook = ExportLook(
        dateColor = dateColor,
        cover = cover.snapshot().asExportImage(),
        faces = faces.mapValues { (_, layer) -> layer.snapshot().asExportImage() }
    )
}

@Composable
internal fun rememberExportArtLayers(): ExportArtLayers {
    val cover = rememberGraphicsLayer()
    val faces = Mood.entries.associateWith { rememberGraphicsLayer() }
    return remember(cover) { ExportArtLayers(cover, faces) }
}

/**
 * 표지는 쪽 크기 그대로(pt = dp), 기분 얼굴은 날짜 옆 크기의 몇 배를 각각 고정 밀도로 판에 기록만 함
 * 화면에 그리지 않고 자리도 차지하지 않음. 글자 크기 설정과 다크 모드에 상관없이 같은 그림
 */
@Composable
internal fun ExportArtRecorder(layers: ExportArtLayers, page: PageSize, cover: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(DiaryExportSize.PDF_COVER_DENSITY, fontScale = 1f)) {
        DiaryPaperColors {
            ArtBoard(layers, page, cover)
        }
    }
}

@Composable
private fun ArtBoard(layers: ExportArtLayers, page: PageSize, cover: @Composable () -> Unit) {
    Box(Modifier.layout { measurable, constraints -> measurable.measure(constraints).let { layout(0, 0) { it.place(0, 0) } } }) {
        Box(Modifier.requiredSize(page.width.dp, page.height.dp).recordInto(layers.cover)) { cover() }
        // 큰 그림 테마도 고해상도 그림을 고름
        CompositionLocalProvider(LocalDensity provides Density(DiaryExportSize.PDF_FACE_DENSITY)) {
            layers.faces.forEach { (mood, layer) ->
                Box(Modifier.requiredSize(DiaryExportSize.pdfFace).recordInto(layer)) { FramedMoodFace(mood, DiaryExportSize.pdfFace) }
            }
        }
    }
}

private fun Modifier.recordInto(layer: GraphicsLayer) = drawWithContent { layer.record { this@drawWithContent.drawContent() } }

private fun ImageBitmap.asExportImage(): ExportImage = OnceImage(this)

/** 파일로 한 번 바꾼 뒤 그림을 놓음. 표지는 수십 MB라 만드는 내내 쥐지 않게 */
private class OnceImage(private var bitmap: ImageBitmap?) : ExportImage {
    override fun png(): ByteArray? {
        val image = bitmap ?: return null
        bitmap = null
        return image.encodePng()
    }
}

/** 판을 그림으로. 메모리가 모자라면 IOException */
internal expect suspend fun GraphicsLayer.snapshot(): ImageBitmap

/** PNG로. 바꾸지 못하면 null */
internal expect fun ImageBitmap.encodePng(): ByteArray?
