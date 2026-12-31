package org.sjhstudio.diary.core.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntRect

/** 테마 그림을 칸에 놓는 배율과, 가운데에서 옮기는 거리. 칸 한 변이 1 */
internal data class MoodArtFit(val scale: Float, val x: Float, val y: Float)

/**
 * 그림 둘레의 투명한 여백만큼 키우되 기본 얼굴보다 살짝 작게([FRAMED_ART_SCALE])
 * zZ나 잎처럼 튀어나온 장식이 칸에 잘리면 덜 키우고 안쪽으로 옮김
 */
internal fun fitMoodArt(layers: List<ImageBitmap>): MoodArtFit {
    val painted = layers.mapNotNull { layer -> layer.paintedBounds()?.let { layer to it } }
    if (painted.isEmpty()) return MoodArtFit(FRAMED_ART_SCALE, 0f, 0f)
    val left = painted.minOf { (layer, bounds) -> bounds.left.toFloat() / layer.width }
    val top = painted.minOf { (layer, bounds) -> bounds.top.toFloat() / layer.height }
    val right = painted.maxOf { (layer, bounds) -> bounds.right.toFloat() / layer.width }
    val bottom = painted.maxOf { (layer, bounds) -> bounds.bottom.toFloat() / layer.height }
    val scale = minOf(FRAMED_ART_SCALE, 1f / maxOf(right - left, bottom - top))
    return MoodArtFit(scale, shiftInside(left, right, scale), shiftInside(top, bottom, scale))
}

/** 칸 밖으로 나간 만큼만 안쪽으로 */
private fun shiftInside(start: Float, end: Float, scale: Float): Float {
    val before = -(CENTER + (start - CENTER) * scale)
    val after = CENTER + (end - CENTER) * scale - 1f
    return maxOf(before, 0f) - maxOf(after, 0f)
}

/** 조금이라도 칠한 곳을 모두 담는 네모. 빈 그림이면 null */
internal fun ImageBitmap.paintedBounds(): IntRect? {
    val pixels = toPixelMap()
    fun columnPainted(x: Int) = (0 until height).any { y -> pixels[x, y].alpha > 0f }
    fun rowPainted(y: Int) = (0 until width).any { x -> pixels[x, y].alpha > 0f }
    // 가장자리에서 안쪽으로 찾아 칠한 곳을 만나면 멈춤. 화면을 짜며 부름
    val left = (0 until width).firstOrNull(::columnPainted) ?: return null
    return IntRect(
        left = left,
        top = (0 until height).first(::rowPainted),
        right = (width - 1 downTo left).first(::columnPainted) + 1,
        bottom = (height - 1 downTo 0).first(::rowPainted) + 1
    )
}

private const val CENTER = 0.5f

/** 그림 칸 배율의 96%. 기본 얼굴보다 커 보이는 그림이 없음 */
internal const val FRAMED_ART_SCALE = MOOD_ART_SCALE * 0.96f
