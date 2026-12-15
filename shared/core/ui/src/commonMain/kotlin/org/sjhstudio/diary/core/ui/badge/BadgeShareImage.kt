package org.sjhstudio.diary.core.ui.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiaryShareBackground
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.share_app_icon
import org.sjhstudio.diary.core.ui.resources.share_app_name
import org.sjhstudio.diary.core.ui.resources.share_badge_title
import org.sjhstudio.diary.core.ui.share.ShareCanvas

/**
 * 배지 공유 이미지(`docs/design.md` 배지 공유 화면)
 * 배지 그림, 이름, 받는 조건 한 줄, 받은 날, 앱 표시만. 일기 내용·사진·장소는 넣지 않음(헌법 II)
 * [DiaryBadgeSize.shareFrame] 폭 기준으로 배치
 */
@Composable
fun BadgeShareImage(art: Painter, name: String, condition: String, received: String, tint: BadgeTint, style: BadgeShareStyle) {
    when (style) {
        BadgeShareStyle.Card -> ShareCard(art, name, condition, received, tint.share)
        BadgeShareStyle.Sticker -> ShareSticker(art, name, received)
    }
}

/** 미리보기와 보낼 그림을 함께 그림([ShareCanvas]) */
@Composable
fun BadgeShareCanvas(
    art: Painter,
    name: String,
    condition: String,
    received: String,
    tint: BadgeTint,
    style: BadgeShareStyle,
    layer: GraphicsLayer,
    modifier: Modifier = Modifier
) {
    // 스티커는 투명이라 미리보기 모서리를 깎지 않음
    val shape = if (style == BadgeShareStyle.Card) DiaryShapes.r20 else RectangleShape
    ShareCanvas(DiaryBadgeSize.shareFrame, style.heightPerWidth, layer, "$name $received", modifier, shape) {
        BadgeShareImage(art, name, condition, received, tint, style)
    }
}

@Composable
private fun ShareCard(art: Painter, name: String, condition: String, received: String, background: DiaryShareBackground) {
    val type = DiaryTheme.typography
    val frame = DiaryBadgeSize.shareFrame
    Column(
        Modifier
            .size(frame, frame * BadgeShareStyle.Card.heightPerWidth)
            .background(background.background)
            .padding(horizontal = DiarySpacing.x6),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 묶음은 위와 앱 표시 사이 가운데
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(stringResource(Res.string.share_badge_title), style = type.captionStrong.copy(color = background.textSecondary))
                Spacer(Modifier.height(DiarySpacing.x3))
                Box(Modifier.size(DiaryBadgeSize.share), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredSize(DiaryBadgeSize.shareGlow).background(Brush.radialGradient(listOf(GLOW, Color.Transparent))))
                    Image(art, contentDescription = null, modifier = Modifier.size(DiaryBadgeSize.share))
                }
                Spacer(Modifier.height(DiarySpacing.x4))
                CenteredText(name, type.headline.copy(color = background.text))
                Spacer(Modifier.height(DiarySpacing.x1))
                CenteredText(condition, type.caption.copy(color = background.textSecondary))
                Spacer(Modifier.height(DiarySpacing.x1_5))
                CenteredText(received, type.shareDate.copy(color = background.textTertiary))
            }
        }
        AppMark(background.textSecondary)
        Spacer(Modifier.height(DiarySpacing.x10))
    }
}

@Composable
private fun ShareSticker(art: Painter, name: String, received: String) {
    val type = DiaryTheme.typography
    val paper = DiaryShareBackground.Lavender
    val frame = DiaryBadgeSize.shareFrame
    Column(
        Modifier.size(frame),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            art,
            contentDescription = null,
            modifier = Modifier.size(DiaryBadgeSize.share).stickerCut(art, DiaryBadgeSize.stickerOutline)
        )
        Spacer(Modifier.height(DiarySpacing.x3))
        // 긴 언어에서 이름과 날짜가 한 줄에 다 안 들어가면 날짜를 아랫줄로
        FlowRow(
            Modifier.background(STICKER_PAPER, DiaryShapes.r16).padding(horizontal = DiarySpacing.x3, vertical = DiarySpacing.x1_5),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(name, style = type.captionStrong.copy(color = paper.text), maxLines = 1)
            BasicText(received, style = type.caption.copy(color = paper.textSecondary), maxLines = 1)
        }
        Spacer(Modifier.height(DiarySpacing.x1_5))
        Box(Modifier.background(STICKER_PAPER, DiaryShapes.full).padding(horizontal = DiarySpacing.x2_5, vertical = DiarySpacing.x1)) {
            AppMark(paper.textSecondary)
        }
    }
}

@Composable
private fun CenteredText(text: String, style: TextStyle) {
    BasicText(text, style = style.copy(textAlign = TextAlign.Center))
}

@Composable
private fun AppMark(color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DiaryBadgeSize.shareMarkGap)) {
        Image(
            painterResource(Res.drawable.share_app_icon),
            contentDescription = null,
            modifier = Modifier.size(DiaryBadgeSize.shareMarkIcon).clip(RoundedCornerShape(DiaryBadgeSize.shareMarkIconRadius))
        )
        BasicText(stringResource(Res.string.share_app_name), style = DiaryTheme.typography.shareMark.copy(color = color), maxLines = 1)
    }
}

/**
 * 배지 모양대로 흰 테두리를 두르고 아래로 옅은 그림자(y4·흐림 12·16%)
 * 그림을 둘레로 겹쳐 찍어 테두리와 번진 그림자를 만듦. 어느 기기에서나 같은 꼴
 */
private fun Modifier.stickerCut(art: Painter, outline: Dp): Modifier = graphicsLayer().drawBehind {
    val ring = outline.toPx()
    val white = ColorFilter.tint(Color.White)
    // 그림자: 흐림 반경 안에 겹쳐 찍어 가장자리를 부드럽게
    val blur = DiarySpacing.x3.toPx()
    val drop = DiarySpacing.x1.toPx()
    val black = ColorFilter.tint(Color.Black)
    // 넓을수록 옅은 층을 겹침. 층 안의 겹침은 한 장으로 합쳐 진해지지 않음
    val layer = Paint().apply { alpha = SHADOW_ALPHA / SHADOW_STEPS }
    val bounds = Rect(-blur, -blur, size.width + blur, size.height + blur + drop)
    repeat(SHADOW_STEPS) { step ->
        val radius = blur * (step + 1) / SHADOW_STEPS / 2
        drawIntoCanvas { canvas ->
            canvas.saveLayer(bounds, layer)
            around(radius) { offset ->
                translate(offset.x, offset.y + drop) { with(art) { draw(size, colorFilter = black) } }
            }
            canvas.restore()
        }
    }
    around(ring) { offset -> translate(offset.x, offset.y) { with(art) { draw(size, colorFilter = white) } } }
}

private inline fun around(radius: Float, draw: (Offset) -> Unit) {
    repeat(AROUND) { i ->
        val angle = 2 * PI * i / AROUND
        draw(Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat()))
    }
}

private const val AROUND = 24
private const val SHADOW_STEPS = 3
private const val SHADOW_ALPHA = 0.16f

/** 카드 배지 뒤 옅은 빛 */
private val GLOW = Color.White.copy(alpha = 0.7f)

/** 스티커 이름표·앱 표시 바탕. 사진 위라 테마와 상관없이 흰색 */
private val STICKER_PAPER = Color.White
