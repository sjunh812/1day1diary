package org.sjhstudio.diary.core.ui.badge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge

/**
 * 배지 뒷면에 새긴 이름과 받은 날(`docs/design.md` 배지 상세)
 * 그림의 일부라 글자 크기는 배지 크기를 따르고 기기 글자 크기와 상관없음
 * 뒷면 금속 색을 짙게 누른 글에 아래 밝은 1px을 둬 파인 것처럼 보임. 테마와 상관없이 금속 위라 같은 값
 */
@Composable
fun BoxScope.BadgeEngraving(badge: Badge, back: ImageBitmap, name: String, date: String, modifier: Modifier = Modifier) {
    // 뒷면이 보이기 전에 다 읽음. 그전엔 글을 그리지 않음
    val ink by produceState<Color?>(null, back) { value = withContext(Dispatchers.Default) { back.engravingInk() } }
    val engraved = ink ?: return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val outline = BadgeOutline.of(badge)
        val density = LocalDensity.current
        val base = DiaryTheme.typography.micro
        fun style(ratio: Float, weight: FontWeight) = with(density) {
            base.copy(
                fontSize = (maxWidth * ratio).toSp(),
                lineHeight = (maxWidth * ratio * LINE).toSp(),
                fontWeight = weight,
                color = engraved,
                textAlign = TextAlign.Center,
                shadow = Shadow(color = ENGRAVED_LIGHT, offset = Offset(0f, 1f), blurRadius = 0f)
            )
        }
        Column(
            Modifier
                .fillMaxWidth(outline.width)
                .align(BiasAlignment(0f, outline.bias)),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Line(name, style(NAME_RATIO, FontWeight.SemiBold))
            Line(date, style(DATE_RATIO, FontWeight.Normal))
        }
    }
}

/**
 * 글이 앉는 가운데 금속의 평균 색을 짙게 누름
 * 중간 밝기인 동색에서도 4.5:1 넘게 읽힘. 같은 회색을 덮으면 동색에서 2:1이었다
 */
private fun ImageBitmap.engravingInk(): Color {
    val left = width / 4
    val top = height * 2 / 5
    val w = width / 2
    val h = height / 5
    val pixels = IntArray(w * h)
    readPixels(pixels, left, top, w, h)
    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    for (p in pixels) {
        if (p ushr ALPHA_SHIFT < OPAQUE_ENOUGH) continue
        red += p shr RED_SHIFT and CHANNEL
        green += p shr GREEN_SHIFT and CHANNEL
        blue += p and CHANNEL
        count++
    }
    if (count == 0) return FALLBACK_INK
    fun pressed(sum: Long) = (sum / count * INK_DEPTH / CHANNEL)
    return Color(pressed(red), pressed(green), pressed(blue))
}

/** 그림의 일부라 한 줄. 긴 언어 이름·날짜는 잘리지 않게 글자를 줄여 맞춤 */
@Composable
private fun Line(text: String, style: TextStyle) {
    BasicText(
        text,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = shrinkToFit(style)
    )
}

/**
 * 뒷면 글이 앉을 자리. 그림 칸 너비에 대한 비율
 * 방패는 아래가 뾰족해 면의 무게중심이 칸 가운데보다 3% 위(뒷면 그림을 재서 정함)
 */
private enum class BadgeOutline(val width: Float, val bias: Float) {
    ROUND(width = 0.56f, bias = 0f),
    SHIELD(width = 0.5f, bias = -0.07f);

    companion object {
        // scripts/badge/list.txt에서 shape=shield
        private val shields =
            setOf(
                Badge.RAINY,
                Badge.PLACES,
                Badge.BEST_AGAIN,
                Badge.REGULAR_PLACE,
                Badge.LEGACY,
                Badge.SAME_PLACE_YEAR,
                Badge.DETECTIVE,
                Badge.FIRST_BACKUP
            )

        fun of(badge: Badge) = if (badge in shields) SHIELD else ROUND
    }
}
private const val NAME_RATIO = 0.058f
private const val DATE_RATIO = 0.05f
private const val LINE = 1.35f
private val ENGRAVED_LIGHT = Color(0x80FFFFFF)

/** 금속 색에 곱함. 가장 어두운 동색 뒷면에서 4.58:1 */
private const val INK_DEPTH = 0.18f
private val FALLBACK_INK = Color(0xFF2B2A30)
private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val CHANNEL = 0xFF
private const val OPAQUE_ENOUGH = 0x80
