package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 접힌 모서리 문서 그림(Figma "새 기능 안내 내보내기", Apple HIG 문서 아이콘)
 * [photo]면 사진과 글 두 줄, 아니면 글 다섯 줄. 아래 가운데에 [label]
 * 꾸밈 그림이라 읽어 주지 않고, 글자 크기를 키워도 그대로
 */
@Composable
fun DiaryFileArt(label: String, photo: Boolean, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val density = LocalDensity.current
    val labelStyle =
        remember(density, colors, photo) {
            with(density) {
                TextStyle(
                    color = if (photo) colors.accentText else colors.textTertiary,
                    fontSize = LABEL_SIZE.toSp(),
                    lineHeight = LABEL_LINE.toSp(),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = LABEL_TRACKING.em,
                    textAlign = TextAlign.Center
                )
            }
        }
    Box(
        modifier
            .size(WIDTH, WIDTH * HEIGHT_UNITS / UNITS)
            .clearAndSetSemantics {}
            .dropShadow(
                PaperShape,
                Shadow(
                    radius = SHADOW_BLUR,
                    color = colors.shadow.copy(alpha = colors.shadow.alpha * SHADOW_SHARE),
                    offset = DpOffset(Dp.Hairline, SHADOW_Y)
                )
            )
            .drawWithCache {
                val u = size.width / UNITS
                val paper = paperPath(size)
                val fold = foldPath(u)
                val border = Stroke(BORDER.toPx())
                val bar = colors.textTertiary.copy(alpha = BAR_ALPHA)
                onDrawBehind {
                    drawPath(paper, colors.raised)
                    drawPath(paper, colors.lineStrong, style = border)
                    drawPath(fold, colors.lineStrong)
                    if (photo) {
                        drawPhoto(u, colors.lilac, colors.accent.copy(alpha = MOUNTAIN_ALPHA), colors.onAccent)
                        drawBar(u, PHOTO_TOP + PHOTO_HEIGHT + PHOTO_GAP, INNER, bar)
                        drawBar(u, PHOTO_TOP + PHOTO_HEIGHT + PHOTO_GAP + BAR_STEP, SHORT, bar)
                    } else {
                        repeat(TEXT_BARS) { drawBar(u, PHOTO_TOP + it * BAR_STEP, if (it == TEXT_BARS - 1) SHORT else INNER, bar) }
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        BasicText(label, Modifier.padding(bottom = WIDTH * PAD / UNITS), style = labelStyle, maxLines = 1)
    }
}

private fun DrawScope.drawBar(u: Float, top: Float, width: Float, color: Color) =
    drawRoundRect(color, Offset(PAD * u, top * u), Size(width * u, BAR_HEIGHT * u), CornerRadius(BAR_HEIGHT / 2 * u))

private fun DrawScope.drawPhoto(u: Float, fill: Color, mountain: Color, sun: Color) {
    val left = PAD * u
    val top = PHOTO_TOP * u
    val frame = Path().apply {
        addRoundRect(RoundRect(left, top, left + INNER * u, top + PHOTO_HEIGHT * u, CornerRadius(PHOTO_RADIUS * u)))
    }
    clipPath(frame) {
        drawPath(frame, fill)
        val ridge = Path().apply {
            moveTo(left, top + PHOTO_HEIGHT * u)
            MOUNTAIN.forEach { (x, y) -> lineTo(left + x * u, top + y * u) }
            close()
        }
        drawPath(ridge, mountain)
        drawCircle(sun, SUN_RADIUS * u, Offset(left + SUN_X * u, top + SUN_Y * u))
    }
}

/** 오른쪽 위가 접힌 종이 */
private fun paperPath(size: Size): Path {
    val u = size.width / UNITS
    val w = size.width
    val h = size.height
    val r = CORNER * u
    val k = FOLD * u
    return Path().apply {
        moveTo(r, 0f)
        lineTo(w - k, 0f)
        lineTo(w, k)
        lineTo(w, h - r)
        quadraticTo(w, h, w - r, h)
        lineTo(r, h)
        quadraticTo(0f, h, 0f, h - r)
        lineTo(0f, r)
        quadraticTo(0f, 0f, r, 0f)
        close()
    }
}

private fun foldPath(u: Float): Path {
    val k = FOLD * u
    val x = (UNITS - FOLD) * u
    val r = FOLD_CORNER * u
    return Path().apply {
        moveTo(x, 0f)
        lineTo(x, k - r)
        quadraticTo(x, k, x + r, k)
        lineTo(x + k, k)
        close()
    }
}

private object PaperShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(paperPath(size))
}

// Figma 그림의 64×88 격자 단위
private const val UNITS = 64f
private const val HEIGHT_UNITS = 88f
private const val CORNER = 8f
private const val FOLD = 16f
private const val FOLD_CORNER = 4f
private const val PAD = 10f
private const val INNER = UNITS - PAD * 2
private const val SHORT = 28f
private const val PHOTO_TOP = 20f
private const val PHOTO_HEIGHT = 20f
private const val PHOTO_GAP = 6f
private const val PHOTO_RADIUS = 4f
private const val BAR_HEIGHT = 4f
private const val BAR_STEP = 8f
private const val TEXT_BARS = 5
private const val SUN_RADIUS = 3f
private const val SUN_X = 35f
private const val SUN_Y = 7f
private val MOUNTAIN = listOf(15f to 9f, 26f to 17f, 32f to 12f, INNER to PHOTO_HEIGHT)

private const val BAR_ALPHA = 0.3f
private const val MOUNTAIN_ALPHA = 0.5f

// 앱 그림자보다 옅게. 종이가 바탕에서 살짝 뜨는 정도
private const val SHADOW_SHARE = 0.4f
private val SHADOW_Y = 2.dp
private val SHADOW_BLUR = 8.dp
private val BORDER = 1.dp

private val WIDTH = 64.dp
private val LABEL_SIZE = 12.dp
private val LABEL_LINE = 16.dp
private const val LABEL_TRACKING = 0.06f
