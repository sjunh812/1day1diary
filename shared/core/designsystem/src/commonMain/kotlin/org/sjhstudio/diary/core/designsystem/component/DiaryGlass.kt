package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.sjhstudio.diary.core.designsystem.theme.DarkModalTint
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LightSheetTint

/** 단색 바탕은 화면을 복사해 흐리지 않고 같은 색을 바로 합성한다. */
sealed interface GlassBackdrop {
    data class Content(val state: HazeState) : GlassBackdrop
    data object Canvas : GlassBackdrop
}

/** 상단 바와 하단 탭이 함께 읽는 배경. 없으면 유리를 불투명하게 그린다. */
val LocalGlassSource = staticCompositionLocalOf<GlassBackdrop?> { null }

private val GlassBackdrop?.haze: HazeState? get() = (this as? GlassBackdrop.Content)?.state

/** 화면 위에 떠 있는 하단 탭이 가리는 높이. 스크롤 내용은 맨 아래에 이만큼 비움 */
val LocalTabBarSpace = staticCompositionLocalOf { Dp.Hairline }

/** 떠 있는 상단 바가 가리는 높이. 유리에 비치지 않는 iOS 뷰(광고)가 이 밑을 그림으로 바꿔 그림 */
val LocalTopBarSpace = staticCompositionLocalOf { Dp.Hairline }

/** 배경 흐림을 지원하지 않거나 투명 효과를 끈 경우 true. 비치면 뒤 글자가 겹쳐 읽혀 꽉 찬 면으로 그림 */
@Composable
fun rememberOpaqueGlass(): Boolean = LocalWindowGlass.current?.opaque ?: observeOpaqueGlass()

@Composable
internal expect fun observeOpaqueGlass(): Boolean

/** 바 맨 위의 흐림. 아래 끝으로 갈수록 0 */
private val BarBlur = 6.dp

/**
 * 흐림이 위에서 아래로 줄어드는 곡선. 제목 줄 세기 0.53(직선 0.26)
 * 직선은 제목 뒤 글이 읽혀 어지러웠고, 더 세게 두면 바가 단색 띠처럼 무거웠음
 */
private val BarFade = CubicBezierEasing(0.52f, 0.17f, 0.75f, 0.33f)

/**
 * 내용이 상단 바 밑으로 지나가는 탭 화면 틀
 * [header]는 접히는 큰 제목([DiaryCollapsingHeader]). 바 밑으로 밀려 들어감
 * [content]는 화면 맨 위부터 깔고, 받은 높이만큼 스크롤 안에서 위를 비움
 */
@Composable
fun DiaryTopBarScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentMaxWidth: Dp = Dp.Unspecified,
    header: @Composable () -> Unit = {},
    content: @Composable (top: Dp) -> Unit
) {
    val own = rememberHazeState()
    val source = LocalGlassSource.current.haze ?: own
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + DiarySpacing.tabTitleTop
    CompositionLocalProvider(LocalGlassSource provides GlassBackdrop.Content(source), LocalTopBarSpace provides top) {
        Box(modifier.fillMaxSize().background(DiaryTheme.colors.canvas)) {
            Layout(
                content = {
                    Box(Modifier.widthIn(max = contentMaxWidth)) { content(top) }
                    Box(Modifier.widthIn(max = contentMaxWidth)) { header() }
                },
                modifier = Modifier.fillMaxSize().hazeSource(source)
            ) { (body, head), constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val title = head.measure(loose)
                val list = body.measure(loose.copy(maxHeight = (constraints.maxHeight - title.height).coerceAtLeast(0)))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    list.placeRelative((constraints.maxWidth - list.width) / 2, title.height)
                    title.placeRelative((constraints.maxWidth - title.width) / 2, top.roundToPx())
                }
            }
            topBar()
        }
    }
}

/** 바 밑으로 지나가는 스크롤을 모아 바의 면을 켤지 정함. 한 화면에 여럿이면(태블릿 옆 칸) 하나라도 올라가면 켬 */
@Stable
internal class PageEdge {
    private val scrolls = mutableStateListOf<ScrollableState>()
    val covered by derivedStateOf { scrolls.any { it.canScrollBackward } }

    fun add(scroll: ScrollableState) = scrolls.add(scroll)

    fun remove(scroll: ScrollableState) = scrolls.remove(scroll)
}

private val LocalPageEdge = staticCompositionLocalOf<PageEdge?> { null }

/** [DiaryPageScaffold] 안의 스크롤을 바에 알림. [scroll]을 올리면 바에 면과 경계가 나타남 */
@Composable
fun DiaryPageEdge(scroll: ScrollableState) {
    val edge = LocalPageEdge.current ?: return
    DisposableEffect(edge, scroll) {
        edge.add(scroll)
        onDispose { edge.remove(scroll) }
    }
}

/**
 * 뒤로 단추가 있는 화면 틀. 내용이 [bar] 밑으로 지나가며 흐리게 비침
 * 바의 면은 내용이 밑으로 들어갈 때만 나타남. 스크롤은 [diaryPageScroll]이나 [DiaryPageEdge]로 알림
 * 바 높이는 글자 크기에 따라 달라져 먼저 재고, [content]는 그만큼 스크롤 안에서 위를 비움
 * [floating]은 내용 위에 떠 있는 아래쪽 부품. 바와 함께 내용을 유리로 읽음
 * [contentBehindBar]는 내용이 바 뒤로 지나갈 수 있는 화면에서만 켬
 * [barShown]은 바를 편 정도. 0이면 상태 표시줄 자리만 남음. [content]가 받는 높이는 늘 다 폈을 때의 높이
 */
@Composable
fun DiaryPageScaffold(
    bar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    floating: @Composable BoxScope.() -> Unit = {},
    contentBehindBar: Boolean = true,
    barShown: () -> Float = { 1f },
    content: @Composable BoxScope.(top: Dp) -> Unit
) {
    val haze = rememberHazeState()
    val source = if (contentBehindBar) GlassBackdrop.Content(haze) else GlassBackdrop.Canvas
    val edge = remember { PageEdge() }
    val surface = animateFloatAsState(if (edge.covered) 1f else 0f, tween(DiaryMotion.QUICK_MILLIS), label = "page edge")
    SubcomposeLayout(modifier.fillMaxSize().background(DiaryTheme.colors.canvas)) { constraints ->
        val over =
            subcompose(PageSlot.Bar) {
                CompositionLocalProvider(LocalGlassSource provides source) {
                    FoldingBar(
                        barShown,
                        surface = { if (contentBehindBar) DiaryTopSurface({ surface.value }, Modifier.fillMaxSize()) },
                        bar = bar
                    )
                    Box(Modifier.fillMaxSize(), content = floating)
                }
            }.map { it.measure(constraints.copy(minHeight = 0)) }
        val top = over.first().height.toDp()
        val body =
            subcompose(PageSlot.Content) {
                CompositionLocalProvider(LocalPageEdge provides edge) {
                    val backdrop = if (source is GlassBackdrop.Content) Modifier.hazeSource(source.state) else Modifier
                    Box(Modifier.fillMaxSize().then(backdrop), contentAlignment = Alignment.TopCenter) { content(top) }
                }
            }.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            body.forEach { it.place(0, 0) }
            over.forEach { it.place(0, 0) }
        }
    }
}

private enum class PageSlot { Bar, Content }

/**
 * 상태 표시줄 밑으로 접히는 바. [shown]은 배치 단계에서만 읽음
 * 크기는 늘 다 폈을 때로 알려, 접히는 동안 화면을 다시 구성하지 않음
 */
@Composable
private fun FoldingBar(shown: () -> Float, surface: @Composable () -> Unit, bar: @Composable () -> Unit) = Layout(
    content = {
        Box { surface() }
        Box(Modifier.statusBarsPadding())
        // 바의 빈 곳을 눌러 밑의 내용이 눌리지 않게
        Box(Modifier.fillMaxWidth().pointerInput(Unit) {}.statusBarsPadding(), contentAlignment = Alignment.TopCenter) { bar() }
    }
) { (back, status, front), constraints ->
    val full = front.measure(constraints)
    val folded = status.measure(constraints.copy(minWidth = 0)).height
    val fraction = shown()
    val height = lerp(folded, full.height, fraction)
    val face = back.measure(Constraints.fixed(full.width, height))
    layout(full.width, full.height) {
        face.place(0, 0)
        when {
            fraction == 1f -> full.place(0, 0)

            // 놓지 않으면 눌리지도 읽히지도 않음
            fraction > 0f -> full.placeWithLayer(0, height - full.height) { alpha = fraction }
        }
    }
}

/** 화면 맨 아래 Android 3버튼 자리에서 내용을 옅게 가림. 제스처 막대와 iOS는 누르는 자리가 없어 높이가 0 */
@Composable
fun DiarySystemButtonsVeil(modifier: Modifier = Modifier) = Spacer(
    modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.tappableElement).background(
        DiaryTheme.colors.canvas.copy(alpha = BUTTONS_VEIL)
    )
)

/** [DiaryPageScaffold] 안 지연 목록의 여백. 바 아래에서 시작하고 마지막 줄이 시스템 바에 가리지 않음 */
@Composable
fun diaryPageContentPadding(top: Dp, horizontal: Dp = 0.dp, bottom: Dp = 0.dp): PaddingValues = WindowInsets.systemBars
    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    .add(WindowInsets(left = horizontal, top = top, right = horizontal, bottom = bottom))
    .asPaddingValues()

/** [DiaryPageScaffold] 안의 스크롤. 처음에는 바 아래에서 시작하고, 올리면 바 밑까지 지나감 */
@Composable
fun Modifier.diaryPageScroll(top: Dp, state: ScrollState = rememberScrollState()): Modifier {
    DiaryPageEdge(state)
    return verticalScroll(state)
        .padding(top = top)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
}

/** 화면을 꽉 채운 내용(사진 크게 보기) 위에 [over]의 유리 부품을 띄우는 틀 */
@Composable
fun DiaryGlassStage(over: @Composable BoxScope.() -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val source = rememberHazeState()
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(source), content = content)
        CompositionLocalProvider(LocalGlassSource provides GlassBackdrop.Content(source)) { Box(Modifier.fillMaxSize(), content = over) }
    }
}

/** 바 밑으로 지나가는 내용이 없는 화면(공유, 비밀번호). 단색 바탕이라 화면을 읽지 않고 같은 색을 합성 */
@Composable
fun DiaryStillPage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    CompositionLocalProvider(LocalGlassSource provides GlassBackdrop.Canvas) {
        Box(modifier.fillMaxSize().background(DiaryTheme.colors.canvas), content = content)
    }
}

/** 여러 부품을 담는 알약 유리(서식 도구 줄, 사진 순서). 높이와 폭은 [modifier]로 정함 */
@Composable
fun DiaryGlassBar(
    modifier: Modifier = Modifier,
    padding: Dp = DiarySpacing.x1,
    spacing: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier.diaryGlass(CircleShape, DiaryTheme.colors.surfaceCard).pointerInput(Unit) {}.padding(horizontal = padding),
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * 탭 바, 상단 버튼, 칩에 쓰는 유리
 * 가장자리의 빛과 짧은 그림자로 바탕과 구분. 유리 위에 유리를 겹치지 않음
 * 배경을 읽을 수 없으면 단색 위에 반사만 남김. 투명 효과를 끄면 반사도 뺌
 */
@Composable
internal fun Modifier.diaryGlass(
    shape: RoundedCornerShape,
    color: Color,
    opacity: Float = GLASS_TINT,
    blur: Dp = GlassBlur,
    source: GlassBackdrop? = LocalGlassSource.current
): Modifier {
    val colors = DiaryTheme.colors
    // 키보드와 함께 움직여도 바탕이 같으면 반사와 그림자를 다시 그리지 않음
    val layer = if (source == GlassBackdrop.Canvas) {
        graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            outsets = LayerOutsets(8.dp)
        }
    } else {
        this
    }
    val dark = LocalWindowGlass.current?.dark == true
    val shadow = Shadow(
        radius = if (dark) 5.dp else 6.dp,
        color = colors.shadow,
        offset = DpOffset(0.dp, 1.dp),
        alpha = if (dark) 0.34f else 0.40f
    )
    val surface = layer.dropShadow(shape, shadow).controlEdge(shape, dark).clip(shape)
    val face = if (dark) color else Color.Black.copy(alpha = 0.022f).compositeOver(color)
    // 흐림이 없어도 옆선과 면 톤을 남겨 같은 색 바탕에서 부품 모양 유지
    if (rememberOpaqueGlass()) return surface.background(face)
    val backdrop = if (dark) ControlGlassTone.Dark else ControlGlassTone.Light
    val base = when (source) {
        is GlassBackdrop.Content -> surface.controlBackdrop(shape, face, opacity, blur, source.state, backdrop)
        GlassBackdrop.Canvas -> surface.background(backdrop.fill(colors.canvas, face, opacity))
        null -> surface.background(face)
    }
    return base.controlReflection(shape, dark)
}

// 배경을 직접 합성할 때도 Haze와 같은 순서로 흰점과 대비를 조절한 뒤 유리 색을 얹음
internal enum class ControlGlassTone(val whitePoint: Float, val contrast: Float) {
    Light(0.55f, 0f),
    Dark(-0.23f, -0.10f);

    fun fill(canvas: Color, face: Color, opacity: Float = GLASS_TINT): Color {
        fun channel(value: Float): Float {
            val adjusted = value * (1f - kotlin.math.abs(whitePoint)) + whitePoint.coerceAtLeast(0f)
            return (adjusted - CONTRAST_MIDPOINT) * (1f + contrast) + CONTRAST_MIDPOINT
        }
        val background = Color(channel(canvas.red), channel(canvas.green), channel(canvas.blue))
        return face.copy(alpha = opacity).compositeOver(background)
    }
}

@Composable
private fun Modifier.controlBackdrop(
    shape: RoundedCornerShape,
    color: Color,
    opacity: Float,
    blur: Dp,
    source: HazeState,
    tone: ControlGlassTone
): Modifier {
    val colors = DiaryTheme.colors
    val style =
        remember(shape, color, opacity, blur, colors, tone) {
            GlassStyle.regular.then {
                shape(shape)
                backgroundColor(colors.canvas)
                whitePoint(tone.whitePoint)
                contrast(tone.contrast)
                chromaMultiplier(1f)
                // 기본값은 작은 유리에 또렷한 원본을 섞어 뒤 글자가 읽힘
                optics(
                    GlassOptics.regular.copy(depth = OpticalSizeValue.Fixed(1f), blurRadius = OpticalSizeValue.Fixed(blur))
                )
                edgeShadow(Color.Transparent)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0f, 0.dp, 0f)
                // 두 반사가 겹치면 곡선에 흰 점이 생겨 반사는 아래에서 한 번만 그림
                specularIntensity(0f)
                tint(color.copy(alpha = opacity))
            }
        }
    // 광고처럼 Haze가 읽지 못하는 뷰 위에서는 유리가 비어 같은 색을 밑에 깖
    val base = tone.fill(colors.canvas, color, opacity)
    // 밑면이 유리의 밝은 가장자리 밖으로 새면 둘레가 점선처럼 보여 안쪽으로 들임
    return this
        .drawWithCache {
            val margin = GlassBaseInset.toPx()
            val inner = Size(size.width - margin * 2, size.height - margin * 2)
            val outline = shape.createOutline(inner, layoutDirection, this)
            onDrawBehind { inset(margin) { drawOutline(outline, base) } }
        }
        .hazeGlass(HazeInput.Sources(source), style)
}

// 양옆은 옅은 음영으로 구분하고 빛이 맺히는 위아래에서는 음영을 줄임
private fun Modifier.controlEdge(shape: RoundedCornerShape, dark: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val cap = Color.Black.copy(alpha = if (dark) 0.025f else 0.015f)
    val edge = Color.Black.copy(alpha = if (dark) 0.32f else 0.095f)
    val shade = Brush.verticalGradient(listOf(cap, edge, cap))
    val rim = Stroke(0.5.dp.toPx())
    onDrawWithContent {
        drawContent()
        drawOutline(outline, shade, style = rim)
    }
}

// 빛이 왼쪽 위와 오른쪽 아래에 맺힘. 긴 검색창과 세로 레일도 같은 비율로 비춤
private fun Modifier.controlReflection(shape: RoundedCornerShape, dark: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    // 가로로 길어져도 옆면에는 빛의 가운데 구간만 닿게 좌표를 정규화
    val slope = Offset(0.15f / size.width, 0.85f / size.height)
    val halfSpan = slope * (0.5f / slope.getDistanceSquared())
    val reflection = Brush.linearGradient(
        colors = if (dark) DarkReflection else LightReflection,
        start = size.center - halfSpan,
        end = size.center + halfSpan
    )
    val glow = Stroke(4.dp.toPx())
    val line = Stroke(1.6.dp.toPx())
    onDrawBehind {
        drawOutline(outline, reflection, alpha = 0.14f, style = glow)
        drawOutline(outline, reflection, alpha = 0.86f, style = line)
    }
}

private val DarkReflection = listOf(0.165f, 0.08f, 0.028f, 0.01f, 0.045f, 0.135f).map { Color.White.copy(alpha = it) }
private val LightReflection = listOf(0.95f, 0.68f, 0.22f, 0.08f, 0.25f, 0.53f).map { Color.White.copy(alpha = it) }

// 빛이 모서리를 따라 옅어지게 면을 채우지 않고 유리 안쪽 윤곽에만 그림
private fun Modifier.glassReflection(shape: RoundedCornerShape, light: Color, topOnly: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val radius = shape.topStart.toPx(size, this).coerceAtMost(size.minDimension / 2)
    val reach = radius * 0.55f
    val dim = light.copy(alpha = light.alpha * 0.22f)
    val clear = light.copy(alpha = 0f)
    val reflection = if (topOnly) {
        Brush.verticalGradient(listOf(light, dim, clear), endY = reach)
    } else {
        val fade = reach / size.height
        Brush.verticalGradient(
            0f to light,
            fade / 2 to dim,
            fade to clear,
            1f - fade to clear,
            1f - fade / 2 to dim,
            1f to light
        )
    }
    // 모서리에 가느다란 빛이 맺히고 안쪽으로 옅게 번짐. 블러 없이 같은 윤곽을 씀
    val glow = Stroke(6.dp.toPx())
    val line = Stroke(1.6.dp.toPx())
    onDrawBehind {
        drawOutline(outline, reflection, alpha = 0.18f, style = glow)
        drawOutline(outline, reflection, alpha = 0.82f, style = line)
    }
}

// 테마 색이 진한 쓰기 버튼은 유리와 밑면의 경계가 겹치지 않게 한 번만 자름
@Composable
internal fun Modifier.writeGlass(): Modifier {
    val colors = DiaryTheme.colors
    val backdrop = if (rememberOpaqueGlass()) null else LocalGlassSource.current
    val lifted = glassShadow(CircleShape, colors.shadow).clip(CircleShape)
    val style = remember(colors.canvas) {
        HazeBlurStyle {
            blurRadius(DiarySpacing.x2)
            noiseFactor(0f)
            backgroundColor(colors.canvas)
        }
    }
    return when (backdrop) {
        null -> lifted.background(colors.accent)

        // 단색 위 흐림은 같은 색이라 화면을 읽지 않고 합성
        GlassBackdrop.Canvas ->
            lifted
                .background(colors.accent.copy(alpha = WRITE_TINT).compositeOver(colors.canvas))
                .writeHighlight()

        is GlassBackdrop.Content ->
            lifted
                .hazeBlur(HazeInput.Sources(backdrop.state), style, HazePerformanceMode.Performance)
                .background(colors.accent.copy(alpha = WRITE_TINT))
                .writeHighlight()
    }
}

/** 떠오른 알약의 면. 다크에서도 바와 구분되게 [color]를 조금 밝힘 */
internal fun liftedPill(color: Color): Color = Color.White.copy(alpha = PILL_LIFT).compositeOver(color)

/**
 * 떠오른 알약의 투명한 유리. [cells]를 비추며 가장자리에서 휘고 빛이 옅게 갈라짐(iOS 탭 바와 같음)
 * 가운데는 비워 밑의 아이콘과 글자가 바로 보임. 렌즈는 그림으로 떠서 그려 글자까지 덮으면 번짐
 * 가라앉는 동안 가운데와 색이 갈리지 않게 쉴 때 색([rest])을 섞음
 * [rim]은 둘레에 맺히는 빛. 면 색이 바와 비슷한 하단 탭에서 알약을 구분
 * 떠 있을 때만 그림. 유리를 못 그리는 기기는 밑의 알약이 그대로 보임
 */
@Composable
internal fun BoxScope.PillLens(slide: PillSlide, cells: HazeState, color: Color, rest: Color, rim: Boolean = false) {
    val lifted by remember(slide) { derivedStateOf { slide.grow > 0f } }
    if (!lifted || rememberOpaqueGlass()) return
    val style =
        remember(color) {
            GlassStyle.regular.then {
                shape(CircleShape)
                backgroundColor(color)
                tint(Color.Transparent)
                optics {
                    copy(
                        refractionDisplacement = LensBend,
                        refractionProfile = RefractionProfile.Edge(LensEdge),
                        depth = OpticalSizeValue.Fixed(0f),
                        blurRadius = OpticalSizeValue.Fixed(0.dp)
                    )
                }
                specularIntensity(GLASS_GLOSS)
                // 비친 색이 밑의 알약과 같게 색 보정을 모두 끔. 남으면 둘레만 밝은 고리로 보임
                contrast(0f)
                ambientResponse(0f)
                whitePoint(0f)
                chromaMultiplier(1f)
                edgeShadow(Color.Transparent)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0f, 0.dp, 0f)
                chromaticAberrationStrength(LENS_PRISM)
            }
        }
    Box(
        Modifier
            .matchParentSize()
            .placeOnPill(slide)
            .graphicsLayer { alpha = slide.grow }
            .clip(CircleShape)
            .clipOutCenter(LensEdge)
            .drawWithContent {
                drawContent()
                drawRect(rest, alpha = 1f - slide.grow)
            }
            .hazeGlass(HazeInput.Sources(cells), style)
            .then(if (rim) Modifier.controlReflection(CircleShape, LocalWindowGlass.current?.dark == true) else Modifier)
    )
}

/** 알약 둘레를 [edge]만큼만 남기고 안쪽을 비움 */
private fun Modifier.clipOutCenter(edge: Dp): Modifier = drawWithCache {
    val inner = size.toRect().deflate(edge.toPx())
    val path = Path().apply { addRoundRect(RoundRect(inner, CornerRadius(inner.minDimension / 2))) }
    onDrawWithContent { clipPath(path, ClipOp.Difference) { this@onDrawWithContent.drawContent() } }
}

/**
 * 내용이 밑으로 지나갈 때 상단 바에 깔리는 면. 아래 끝은 또렷하고 위로 갈수록 흐려짐
 * 면은 바 아래 끝에서 선 없이 딱 끝남(iOS 27과 같은 꼴)
 * 바와 같은 `Box`에 먼저 두고 `matchParentSize()`를 줌. [strength]는 그리기 단계에서만 읽는 세기
 */
@Composable
internal fun DiaryTopSurface(strength: () -> Float, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val source = LocalGlassSource.current.haze
    val opaque = source == null || rememberOpaqueGlass()
    val tint = remember(colors) { lerp(colors.canvas, colors.selected, BAR_TINT) }
    val style =
        remember(colors) {
            HazeBlurStyle {
                blurRadius(BarBlur)
                progressive(HazeProgressive.verticalGradient(BarFade, startIntensity = 1f, endIntensity = 0f))
                noiseFactor(0f)
                backgroundColor(colors.canvas)
            }
        }
    // 원본 해상도로 흐리면 스크롤이 느려짐. 흐린 면이라 낮춰도 모양은 같음
    val blurred = if (opaque) Modifier else Modifier.hazeBlur(HazeInput.Sources(source), style, HazePerformanceMode.Performance)
    Box(
        modifier
            .graphicsLayer { alpha = strength() }
            .then(blurred)
            .background(if (opaque) tint else tint.copy(alpha = BAR_VEIL))
    )
}

// 가장자리만 휨. 더 넓히면 가운데 멈춘 아이콘과 이름이 위아래로 겹쳐 비침
private val LensEdge = 12.dp
private val LensBend = 20.dp
private const val LENS_PRISM = 0.4f
private const val BAR_VEIL = 0.5f

/** 글자는 안 읽히고 이어지는 느낌만 남는 정도. Android 시스템 막과 같은 값 */
private const val BUTTONS_VEIL = 0.9f

// 고른 테마 색이 은은하게 보일 만큼만 섞음
private const val BAR_TINT = 0.25f

private val GlassBlur = 20.dp
private val GlassBaseInset = 1.dp
private val GlassShadowBlur = 12.dp
private val GlassShadowDrop = 2.dp
internal val GlassShadowSpace = GlassShadowBlur + GlassShadowDrop
private const val GLASS_SHADOW = 0.5f
private const val GLASS_GLOSS = 0.15f
private const val PILL_LIFT = 0.15f
private const val GLASS_TINT = 0.6f
private const val CONTRAST_MIDPOINT = 0.5f

// 별도 창에 뜨는 시트와 대화상자는 지금 화면 전체를 비춤. 창이 없으면 Haze가 화면을 기록하지 않음
internal class WindowGlass(val source: HazeState, val dark: Boolean, val opaque: Boolean)

internal val LocalWindowGlass = staticCompositionLocalOf<WindowGlass?> { null }

expect fun Modifier.glassContentLayer(enabled: () -> Boolean): Modifier

@Composable
fun DiaryPresentationHost(darkTheme: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val source = rememberHazeState()
    // 투명도 설정은 유리 버튼마다 구독하지 않고 창에서 한 번만 관찰
    val opaque = observeOpaqueGlass()
    val glass = remember(source, darkTheme, opaque) { WindowGlass(source, darkTheme, opaque) }
    CompositionLocalProvider(LocalWindowGlass provides glass) {
        Box(modifier.fillMaxSize().hazeSource(source)) { content() }
    }
}

/** 시트는 위쪽에만, 확인창과 메뉴는 위아래에 반사광을 더한다. */
@Composable
internal fun Modifier.modalGlass(glass: WindowGlass?, radius: Dp, tint: Color, topOnly: Boolean = false): Modifier {
    val colors = DiaryTheme.colors
    val shape = RoundedCornerShape(radius)
    val lifted = glassShadow(shape, colors.shadow).clip(shape)
    if (glass == null) return lifted.background(colors.surface)

    // 시트가 올라오는 동안 매 프레임 뒤 화면을 읽음. 글자와 그림은 원래 해상도로 그림
    val style = remember(colors.canvas) {
        HazeBlurStyle {
            blurRadius(GlassBlur)
            noiseFactor(0f)
            backgroundColor(colors.canvas)
        }
    }
    val highlight = Color.White.copy(alpha = if (glass.dark) 0.10f else 0.45f)
    val surface = lifted
        .hazeBlur(HazeInput.Sources(glass.source), style, HazePerformanceMode.Performance)
        .background(tint)
    return surface.glassReflection(shape, highlight, topOnly = topOnly)
}

private fun Modifier.glassShadow(shape: RoundedCornerShape, color: Color): Modifier =
    dropShadow(shape, Shadow(GlassShadowBlur, color, offset = DpOffset(0.dp, GlassShadowDrop), alpha = GLASS_SHADOW))

// 흰 종이 위에서도 시트와 배경이 구분되게 살짝 어두운 색을 섞음
internal fun DiaryColors.sheetTint(dark: Boolean): Color = if (dark) DarkModalTint else LightSheetTint
