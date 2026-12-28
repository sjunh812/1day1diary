package org.sjhstudio.diary.core.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.sjhstudio.diary.core.designsystem.icon.drawMoodFace
import org.sjhstudio.diary.core.designsystem.theme.DiaryMoodColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme

/**
 * 화면 없이 기분 얼굴을 그림으로 만듦. 홈 화면 위젯은 Compose로 그릴 수 없음
 * [FramedMoodFace]와 같은 얼굴. 그림을 읽으므로 화면 스레드 밖에서 씀
 */
class MoodFaceBitmaps(
    private val look: ShownMoodLook,
    private val colors: DiaryMoodColors,
    private val dark: Boolean,
    private val density: Density
) {
    /** 칸을 채운 얼굴. 테마 그림의 장식까지 칸 안에 담음([fitMoodArt]) */
    suspend fun face(mood: Mood, size: Dp): ImageBitmap {
        val layers = layers(mood, size * FRAMED_ART_SCALE, dark)
        val fit = fitMoodArt(layers.map { it.image })
        return bitmap(size) {
            if (layers.isEmpty()) {
                drawCircle(colors.of(mood))
                drawMoodFace(mood.face(), mood.faceLine)
            }
            layers.forEach { drawLayer(it, fit) }
        }
    }

    /**
     * 기분 색 바탕 위의 큰 표정. 기본 얼굴은 바탕 원 없이 선만, 테마 그림은 통째로
     * 눈과 입은 원의 가운데에 있지 않아 둘레의 빈 곳을 잘라냄. [size]는 원까지 있을 때의 크기
     */
    suspend fun portrait(mood: Mood, size: Dp): ImageBitmap {
        val layers = layers(mood, size * PORTRAIT_ART, dark)
        val fit = MoodArtFit(PORTRAIT_ART, 0f, 0f)
        return bitmap(size) {
            if (layers.isEmpty()) drawMoodFace(mood.face(), mood.faceLine)
            layers.forEach { drawLayer(it, fit) }
        }.trimmed()
    }

    /** [portrait]의 선 그림 */
    fun portraitLine(mood: Mood, size: Dp): ImageBitmap = line(mood, size).trimmed()

    /** 바탕 없이 [color] 선만. 아이폰의 색조·투명 모드는 색을 빼므로 테마와 관계없이 기본 표정으로 */
    fun line(mood: Mood, size: Dp, color: Color = Color.White): ImageBitmap = bitmap(size) { drawMoodFace(mood.face(), color) }

    private suspend fun layers(mood: Mood, size: Dp, dark: Boolean): List<Layer> {
        val small = with(density) { size.toPx() } <= SMALL_ART_PX
        if (look.theme != MoodTheme.CLAY) return listOfNotNull(look.art(mood, dark, small)?.let { Layer(it.read(), null) })
        return look.clayLayers(mood, small).map { layer ->
            Layer(layer.art.read(), layer.tint?.color(colors.of(mood), look.skin.tone)?.let { ColorFilter.tint(it, BlendMode.Modulate) })
        }
    }

    private fun DrawScope.drawLayer(layer: Layer, fit: MoodArtFit) {
        val side = (size.width * fit.scale).roundToInt()
        // 앱 화면처럼 따로 반올림해야 1픽셀도 어긋나지 않음
        val start = (size.width.roundToInt() - side) / 2
        fun at(shift: Float) = start + (size.width * shift).roundToInt()
        drawImage(
            image = layer.image,
            dstOffset = IntOffset(at(fit.x), at(fit.y)),
            dstSize = IntSize(side, side),
            colorFilter = layer.filter
        )
    }

    private fun bitmap(size: Dp, draw: DrawScope.() -> Unit): ImageBitmap {
        val side = with(density) { size.roundToPx() }
        val image = ImageBitmap(side, side)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(side.toFloat(), side.toFloat()), draw)
        return image
    }

    private class Layer(val image: ImageBitmap, val filter: ColorFilter?)
}

@OptIn(ExperimentalResourceApi::class)
private suspend fun DrawableResource.read(): ImageBitmap =
    getDrawableResourceBytes(getSystemResourceEnvironment(), this).decodeToImageBitmap()

/** 둘레의 빈 곳을 잘라냄. 좌우는 똑같이 잘라 눈물이나 zZ가 있어도 얼굴이 가운데에 옴 */
private fun ImageBitmap.trimmed(): ImageBitmap {
    val bounds = paintedBounds() ?: return this
    val side = minOf(bounds.left, width - bounds.right)
    val size = IntSize(width - side * 2, bounds.height)
    val image = ImageBitmap(size.width, size.height)
    Canvas(image).drawImageRect(this, IntOffset(side, bounds.top), size, IntOffset.Zero, size, Paint())
    return image
}

/** 바탕이 어두우면 다크 그림([MoodFace]와 같은 기준) */
fun isDark(canvas: Color): Boolean = canvas.luminance() < DARK_LUMINANCE

/** 큰 표정 칸에서 테마 그림이 차지하는 비율. 소 90, 중 117 */
private const val PORTRAIT_ART = 0.75f
