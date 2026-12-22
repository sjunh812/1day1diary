package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.designsystem.illustration.drawCoverScene
import org.sjhstudio.diary.core.designsystem.illustration.drawCoverSpine
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.coverPalette

/**
 * 꾸민 PDF 표지(Figma "표지 견본")
 * 모든 값을 폭에 비례해 그려 작은 견본과 PDF 한 쪽이 같은 그림. 글자 크기 설정을 따라가지 않음
 * [photo]가 있으면 그림 대신 아래쪽에 사진. [spine]은 책등 음영이고 화면 견본에만 씀(인쇄하면 줄로 찍힘)
 * 제목은 낱말 단위로 줄을 바꿈. 글자는 [family](고른 글꼴)
 */
@Composable
fun DiaryCover(
    title: String,
    period: String?,
    scene: DiaryCoverScene,
    accent: Color,
    family: FontFamily,
    footer: String,
    icon: Painter?,
    modifier: Modifier = Modifier,
    photo: ImageBitmap? = null,
    spine: Boolean = true
) {
    val palette = remember(accent) { coverPalette(accent) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clearAndSetSemantics {}) {
        val w = maxWidth
        val ink = if (photo == null && scene == DiaryCoverScene.NIGHT) Color.White else palette[DARKEST]
        val footerInk = if (photo == null && scene == DiaryCoverScene.SNOW) palette[FOOTER_ON_SNOW] else Color.White
        Canvas(Modifier.fillMaxSize()) {
            if (photo == null) drawCoverScene(scene, palette) else drawRect(palette[0])
            if (spine) drawCoverSpine()
        }
        photo?.let {
            Image(
                it,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(maxHeight * (1 - PHOTO_TOP)).align(Alignment.BottomCenter),
                contentScale = ContentScale.Crop
            )
        }
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
            Heading(title, period, family, ink, w)
            Footer(footer, icon, family, footerInk, w, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Heading(title: String, period: String?, family: FontFamily, ink: Color, w: Dp) {
    val size = with(LocalDensity.current) { (w * TITLE_SIZE).toSp() }
    val small = with(LocalDensity.current) { (w * PERIOD_SIZE).toSp() }
    Column(
        Modifier.fillMaxWidth().padding(top = w * TITLE_TOP, start = w * SIDE, end = w * SIDE),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BasicText(
            breakAtSpaces(title),
            style = TextStyle(
                fontFamily = family,
                fontSize = size,
                lineHeight = size * TITLE_LINE,
                fontWeight = FontWeight.Bold,
                color = ink,
                textAlign = TextAlign.Center
            ),
            maxLines = TITLE_LINES
        )
        if (period != null) {
            Spacer(Modifier.height(w * RULE_GAP))
            Box(Modifier.width(w * RULE_WIDTH).height(w * RULE_HEIGHT).background(ink.copy(alpha = RULE_ALPHA), RoundedCornerShape(w)))
            Spacer(Modifier.height(w * RULE_GAP))
            BasicText(
                period,
                style = TextStyle(
                    fontFamily = family,
                    fontSize = small,
                    color = ink.copy(alpha = PERIOD_ALPHA),
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Footer(text: String, icon: Painter?, family: FontFamily, ink: Color, w: Dp, modifier: Modifier = Modifier) {
    val size = with(LocalDensity.current) { (w * FOOTER_SIZE).toSp() }
    Row(modifier.padding(bottom = w * FOOTER_BOTTOM), verticalAlignment = Alignment.CenterVertically) {
        icon?.let {
            Image(it, contentDescription = null, Modifier.size(w * FOOTER_ICON).clip(RoundedCornerShape(w * FOOTER_ICON_RADIUS)))
            Spacer(Modifier.width(w * FOOTER_ICON_GAP))
        }
        BasicText(text, style = TextStyle(fontFamily = family, fontSize = size, fontWeight = FontWeight.SemiBold, color = ink))
    }
}

/** 낱말 안에서는 줄을 바꾸지 않게 글자 사이를 붙임. 한글은 글자마다 줄이 바뀔 수 있어서 */
private fun breakAtSpaces(text: String): String = text.split(' ').joinToString(" ") { word -> word.toList().joinToString(WORD_JOINER) }

private const val WORD_JOINER = "⁠"
private const val DARKEST = 6
private const val FOOTER_ON_SNOW = 4

// Figma "표지 견본"(120×170)을 폭에 대한 비율로
private const val TITLE_TOP = 0.2f
private const val SIDE = 0.12f
private const val TITLE_SIZE = 0.088f
private const val TITLE_LINE = 1.3f
private const val TITLE_LINES = 3
private const val RULE_GAP = 0.035f
private const val RULE_WIDTH = 0.083f
private const val RULE_HEIGHT = 0.006f
private const val RULE_ALPHA = 0.5f
private const val PERIOD_SIZE = 0.036f
private const val PERIOD_ALPHA = 0.7f
private const val FOOTER_SIZE = 0.03f
private const val FOOTER_BOTTOM = 0.07f
private const val FOOTER_ICON = 0.032f
private const val FOOTER_ICON_RADIUS = 0.008f
private const val FOOTER_ICON_GAP = 0.012f
private const val PHOTO_TOP = 0.46f

// 테마 색과 상관없는 고정색
private val SUN = Color(0xFFFCE7B0)
private val FLOWER_CENTER = Color(0xFFF7D774)
private val PETALS = listOf(Color.White, Color(0xFFF4B6C8), Color(0xFFF7D774))
private val SNOW_GROUND = Color(0xFFF9F9FD)
private val SPINE_SHADE = Color(0x1F1A1A26)
private val SPINE_LIGHT = Color(0x80FFFFFF)

private val STARS =
    listOf(
        Offset(0.2f, 0.47f),
        Offset(0.3f, 0.55f),
        Offset(0.45f, 0.5f),
        Offset(0.58f, 0.57f),
        Offset(0.86f, 0.46f),
        Offset(0.12f, 0.59f),
        Offset(0.9f, 0.6f),
        Offset(0.38f, 0.62f)
    )
private val FLOWERS =
    listOf(
        Offset(0.13f, 0.79f),
        Offset(0.25f, 0.81f),
        Offset(0.38f, 0.785f),
        Offset(0.52f, 0.805f),
        Offset(0.66f, 0.79f),
        Offset(0.79f, 0.81f),
        Offset(0.91f, 0.785f),
        Offset(0.19f, 0.925f),
        Offset(0.72f, 0.935f)
    )
private val SNOWFLAKES =
    listOf(
        Offset(0.12f, 0.47f),
        Offset(0.22f, 0.44f),
        Offset(0.45f, 0.46f),
        Offset(0.6f, 0.5f),
        Offset(0.86f, 0.45f),
        Offset(0.9f, 0.58f),
        Offset(0.08f, 0.6f),
        Offset(0.55f, 0.62f)
    )

/** 표지 시트 위 견본. 그림자 진 종이 한 장 */
@Composable
fun DiaryCoverFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .size(COVER_FRAME_WIDTH, COVER_FRAME_HEIGHT)
            .shadow(COVER_FRAME_SHADOW, COVER_FRAME_SHAPE, ambientColor = COVER_SHADOW_COLOR, spotColor = COVER_SHADOW_COLOR)
            .clip(COVER_FRAME_SHAPE)
    ) { content() }
}

/** 그림 칸에 넣을 표지 그림의 아래쪽(해·물결이 보이는 자리) */
@Composable
fun DiaryCoverSceneThumb(scene: DiaryCoverScene, accent: Color, modifier: Modifier = Modifier) {
    val palette = remember(accent) { coverPalette(accent) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .requiredSize(maxWidth * THUMB_SCALE, maxWidth * THUMB_SCALE * COVER_RATIO)
                .align(Alignment.BottomCenter)
        ) { drawCoverScene(scene, palette) }
    }
}

/**
 * 시트 안의 표지 그림 줄(Figma "표지 시트" 그림 줄)
 * 시트 끝까지 밀려 다음 그림이 이어져 보이고, 첫 그림은 위 제목 글자와 왼쪽 선이 맞음
 */
@Composable
fun DiaryCoverOptions(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .diaryTouchOutset(horizontal = DiarySpacing.x6)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            // 고름 고리 자리만큼 빼야 그림 끝이 시트 안쪽 선에 섬
            .padding(horizontal = DiarySpacing.x6 - (OPTION_RING - OPTION_TILE) / 2),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5),
        content = content
    )
}

/**
 * 표지 그림 고르기 칸(Figma "표지 시트" 그림 줄)
 * 칸 64·모서리 14, 고르면 74·모서리 17 고리(`accent` 2). 아래 이름은 고르면 굵게
 */
@Composable
fun DiaryCoverOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5)
    ) {
        Box(
            Modifier
                .size(OPTION_RING)
                .then(if (selected) Modifier.border(OPTION_STROKE, colors.accent, OPTION_RING_SHAPE) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(OPTION_TILE).clip(DiaryShapes.r14).background(colors.sunken), contentAlignment = Alignment.Center) {
                content()
            }
        }
        BasicText(
            label,
            style = (if (selected) DiaryTheme.typography.captionStrong else DiaryTheme.typography.caption).copy(
                color = if (selected) colors.textPrimary else colors.textSecondary
            ),
            maxLines = 1
        )
    }
}

/** 사진 고르기 칸 안의 + */
@Composable
fun DiaryCoverPickMark(description: String?) {
    DiaryIcon(DiaryIcons.Plus, description, DiaryTheme.colors.textSecondary)
}

private const val COVER_RATIO = 1.414f
private const val THUMB_SCALE = 1.4f
private val COVER_FRAME_WIDTH = 108.dp
private val COVER_FRAME_HEIGHT = 153.dp
private val COVER_FRAME_SHADOW = 6.dp
private val COVER_FRAME_SHAPE = RoundedCornerShape(2.dp)
private val COVER_SHADOW_COLOR = Color(0x1F1A1A26)
private val OPTION_RING = 74.dp
private val OPTION_TILE = 64.dp
private val OPTION_STROKE = 2.dp
private val OPTION_RING_SHAPE = RoundedCornerShape(17.dp)
