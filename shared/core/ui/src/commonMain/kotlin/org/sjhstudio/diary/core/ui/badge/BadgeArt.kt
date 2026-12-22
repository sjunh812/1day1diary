package org.sjhstudio.diary.core.ui.badge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.Image as CoilImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.resources.Res

/**
 * 배지 그림 이름. [tier]는 받은 단계(못 받았으면 0)
 * [number]는 함께한 해의 햇수, 같은 숫자의 달. 30년이 넘으면 숫자 없는 그림
 */
internal fun artName(badge: Badge, tier: Int, face: BadgeFace, number: Int): String {
    val side = face.suffix
    val front = face != BadgeFace.BACK
    val step = tier.coerceIn(1, badge.tiers.size)
    return when {
        badge.hidden && tier == 0 -> "badge_unknown$side"

        badge.tiered -> "badge_${badge.id}_$step$side"

        badge == Badge.YEARS_TOGETHER && front && number > 0 -> "badge_${badge.id}_${number.coerceAtMost(YEAR_PLAIN)}$side"

        badge == Badge.YEARS_TOGETHER -> YEAR_RIMS.lastOrNull { number >= it }?.let { "badge_${badge.id}_$it$side" }
            ?: "badge_${badge.id}$side"

        badge == Badge.SAME_NUMBER && front && number > 0 -> "badge_${badge.id}_$number$side"

        else -> "badge_${badge.id}$side"
    }
}

/** 작은 그림이 칸 가운데에서 오른쪽 위로 닿는 끝(칸 폭 대비). 새 배지 점 자리에 씀 */
fun badgeArtReach(badge: Badge, tier: Int, number: Int = 0): Float = artReach.getValue(artName(badge, tier, BadgeFace.SMALL, number))

/** 작은 그림 칸 안의 투명한 옆 여백(칸 폭 대비). 그림은 좌우 대칭. 칩에서 보이는 간격을 맞출 때 씀 */
fun badgeArtMargin(badge: Badge, tier: Int, number: Int = 0): Float = artMargin.getValue(artName(badge, tier, BadgeFace.SMALL, number))

/**
 * 배지 그림 붓. Coil이 화면 스레드 밖에서 풀고, 크기 한도가 있는 캐시에 둠
 * [size]를 주면 그 크기로 줄여 풀어 작게 그려도 테가 자글거리지 않음. 없으면 원본(공유 이미지)
 * 캐시에 있으면 첫 장면부터 그림
 */
@Composable
fun rememberBadgePainter(badge: Badge, tier: Int, face: BadgeFace = BadgeFace.SMALL, number: Int = 0, size: Dp? = null): Painter =
    rememberBadgeAsyncPainter(badge, tier, face, number, size)

/** 배지 그림과 다 풀렸는지. 공유처럼 그림이 뜬 뒤에만 할 일에 씀. 격자처럼 많이 그리는 곳은 위 붓만 */
@Composable
fun rememberBadgeArt(badge: Badge, tier: Int, face: BadgeFace = BadgeFace.SMALL, number: Int = 0, size: Dp? = null): BadgeArtState {
    val painter = rememberBadgeAsyncPainter(badge, tier, face, number, size)
    val state by painter.state.collectAsState()
    return BadgeArtState(painter, ready = state is AsyncImagePainter.State.Success)
}

@Composable
private fun rememberBadgeAsyncPainter(badge: Badge, tier: Int, face: BadgeFace, number: Int, size: Dp?): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val px = size?.let { with(LocalDensity.current) { it.roundToPx() } }
    val uri = badgeUri(badge, tier, face, number)
    val request =
        remember(uri, px) {
            ImageRequest.Builder(context)
                .data(uri)
                .apply { if (px != null) decodeAt(px) }
                .build()
        }
    return rememberAsyncImagePainter(request, filterQuality = FilterQuality.Medium)
}

/** [painter]가 그리는 배지 그림. [ready]면 다 풀림 */
@Immutable
class BadgeArtState(val painter: Painter, val ready: Boolean)

/**
 * 돌리는 배지처럼 화소를 읽거나 층에 담을 비트맵. 풀기 전에는 null
 * 화소를 읽어야 해 하드웨어 비트맵을 쓰지 않음
 */
@Composable
fun rememberBadgeBitmap(badge: Badge, tier: Int, face: BadgeFace, number: Int = 0): ImageBitmap? {
    val context = LocalPlatformContext.current
    val uri = badgeUri(badge, tier, face, number)
    val bitmap by produceState<ImageBitmap?>(null, uri) {
        val request = ImageRequest.Builder(context).data(uri).readablePixels().build()
        value = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBadgeBitmap()
    }
    return bitmap
}

private fun badgeUri(badge: Badge, tier: Int, face: BadgeFace, number: Int) =
    Res.getUri("drawable/${artName(badge, tier, face, number)}.webp")

/** 그릴 크기([px])로 줄여 풂. 줄이는 방식이 거칠면 원본으로 두고 그릴 때 줄임 */
internal expect fun ImageRequest.Builder.decodeAt(px: Int): ImageRequest.Builder

/** 화소를 읽을 수 있는 비트맵으로 풂. Android 하드웨어 비트맵은 읽지 못함 */
internal expect fun ImageRequest.Builder.readablePixels(): ImageRequest.Builder

/** Coil 그림을 Compose 비트맵으로. 줄여 그릴 때 밉맵을 씀 */
internal expect fun CoilImage.toBadgeBitmap(): ImageBitmap

/** 못 받은 배지: 채도 0. 불투명 40%는 그리는 곳에서. iOS 필터는 Compose 화면이 열린 뒤에만 만들 수 있어 처음 그릴 때 만듦 */
val LockedBadgeFilter: ColorFilter by lazy { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

const val LOCKED_BADGE_ALPHA = 0.4f

/** 함께한 해 숫자 그림은 30년까지. 그다음은 숫자 없는 그림 하나 */
private const val YEAR_PLAIN = 31

/** 함께한 해 테가 바뀌는 해. 5년 백금, 10년 무지개. 뒷면도 앞면 테를 따름 */
private val YEAR_RIMS = listOf(5, 10)
