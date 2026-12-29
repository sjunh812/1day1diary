package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.visible
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale

/**
 * 탭 화면 맨 위 줄(`docs/design.md` 탭 상단 바)
 * 큰 제목이 이 줄 밑으로 들어가는 만큼 왼쪽에 작은 제목이 나타남
 * 접히면 지나가는 내용이 흐리게 비치고([DiaryTopSurface]), 맨 위에서는 화면 바탕색. 상태 표시줄 자리까지 덮음
 * Apple HIG(큰 제목은 스크롤하면 보통 제목으로)와 Material 3(큰 바는 작은 바로 접히고 스크롤하면 바탕과 구분)를 따름
 *
 * [collapsed]는 0(큰 제목이 다 보임)에서 1(바 밑으로 다 들어감)까지
 * 시간이 아니라 스크롤한 만큼 바뀌어 어중간하게 움직이지 않음
 * 스크롤마다 바뀌는 값이라 그리기 단계에서만 읽고, 반을 넘었는지가 바뀔 때만 다시 구성
 * [onTitleClick]이 있으면 작은 제목도 큰 제목처럼 눌러 고를 수 있음(홈의 달 고르기)
 * [accessory]는 접혔을 때만 작은 제목 옆에 붙음(홈의 백업 경고)
 * [leading]은 큰 제목이 보일 때 왼쪽 자리에 두고, 반쯤 접힐 때까지 흐려져 사라짐(홈의 연속 기록 칩). 사라져도 구성에는 남아, 움직임은 shown일 때만 시작함
 * [contentMaxWidth]는 넓은 화면에서 글과 단추를 아래 내용 칸에 맞추는 폭
 */
@Composable
fun DiaryTabTopBar(
    title: String,
    collapsed: () -> Float,
    modifier: Modifier = Modifier,
    contentMaxWidth: Dp = Dp.Unspecified,
    onTitleClick: (() -> Unit)? = null,
    accessory: @Composable () -> Unit = {},
    leading: (@Composable (shown: Boolean) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = DiaryTheme.colors
    val progress by rememberUpdatedState(collapsed)
    val half by remember { derivedStateOf { progress() >= HALF } }
    // 바탕은 창 너비 끝까지, 글과 단추는 아래 내용 칸 너비에 맞춤
    Box(
        modifier
            .fillMaxWidth()
            // 빈 곳을 눌러도 밑을 지나는 일기와 광고에 닿지 않음
            .pointerInput(Unit) {},
        contentAlignment = Alignment.BottomCenter
    ) {
        DiaryTopSurface({ progress().coerceIn(0f, 1f) }, Modifier.matchParentSize())
        // 큰 제목의 색이 쉬고 있는 바에 번지지 않게 접힌 만큼만 비침
        Box(Modifier.matchParentSize().drawBehind { drawRect(colors.canvas, alpha = 1f - progress().coerceIn(0f, 1f)) })
        TopBarRow(
            modifier = Modifier
                .statusBarsPadding()
                .widthIn(max = contentMaxWidth)
                .fillMaxWidth()
                .height(DiarySpacing.tabTitleTop)
                .padding(start = LocalScreenGutter.current, end = LocalScreenGutter.current),
            start = {
                SmallTitleRow(title, onTitleClick, half, progress, accessory)
                if (leading != null) {
                    // 작은 제목과 반대로 반까지 흐려지고, 반을 넘으면 놓지 않아 화면 읽기와 누르기에서도 사라짐
                    // 폭은 그대로 남겨, 칩이 사라질 때 오른쪽 단추 폭이 바뀌지 않음
                    Box(
                        // 반투명은 이 크기의 판에 그려 합쳐서, 칩 그림자까지 담기게 판을 넓힘
                        Modifier
                            .visible(!half)
                            .diaryTouchOutset(horizontal = LeadingShadow, vertical = LeadingShadow)
                            .graphicsLayer { alpha = (1f - progress() / HALF).coerceIn(0f, 1f) }
                            .fillMaxHeight()
                            .padding(LeadingShadow),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        leading(!half)
                    }
                }
            },
            actions = actions
        )
    }
}

/** 왼쪽 칸과 오른쪽 단추 줄. 왼쪽 칸의 가장 좁은 폭(칩 전체, 줄인 제목)을 남기고 단추를 먼저 잼 */
@Composable
private fun TopBarRow(start: @Composable BoxScope.() -> Unit, actions: @Composable RowScope.() -> Unit, modifier: Modifier = Modifier) {
    Layout(
        content = {
            Box(contentAlignment = Alignment.CenterStart, content = start)
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        },
        modifier = modifier
    ) { (left, right), constraints ->
        val gap = DiarySpacing.x2.roundToPx()
        val reserved = left.minIntrinsicWidth(constraints.maxHeight) + gap
        val actionsRow = right.measure(constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - reserved).coerceAtLeast(0)))
        val startBox = left.measure(
            constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - actionsRow.width - gap).coerceAtLeast(0))
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            startBox.placeRelative(0, (constraints.maxHeight - startBox.height) / 2)
            actionsRow.placeRelative(constraints.maxWidth - actionsRow.width, (constraints.maxHeight - actionsRow.height) / 2)
        }
    }
}

@Composable
private fun SmallTitleRow(
    title: String,
    onTitleClick: (() -> Unit)?,
    half: Boolean,
    progress: () -> Float,
    accessory: @Composable () -> Unit
) {
    Row(
        // 반투명은 이 칸 크기의 판에 그려 합침
        // 칸을 바 높이 전체로 둬, 넓힌 누르는 곳까지 판 안에 들어가 천천히 스크롤해도 위아래가 잘리지 않음
        // 색마다 투명도를 곱하는 방식은 iOS에서 먹지 않아 맨 위에서도 작은 제목이 보였음
        Modifier.fillMaxWidth().fillMaxHeight().graphicsLayer {
            // 큰 제목이 반 넘게 가려진 뒤부터 나타나 두 제목이 겹쳐 보이지 않음(iOS 큰 제목과 같음)
            // 처음부터 따라 나타나면 너무 빨리 생기는 느낌
            alpha = ((progress() - HALF) / HALF).coerceIn(0f, 1f)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        // 반쯤 들어가기 전에는 큰 제목이 읽히고 있어 화면 읽기와 누르기에서 뺌
        // 옆의 단추를 먼저 재고 제목이 남는 폭에 맞춰 줄어듦
        val room = Modifier.weight(1f, fill = false)
        SmallTitle(title, onTitleClick, active = half, room.then(if (half) Modifier else Modifier.clearAndSetSemantics {}))
        if (half) accessory()
    }
}

/**
 * 줄어드는 글자의 가장 좁은 폭을 다 줄인 크기로 알림
 * 날짜 제목은 줄이 바뀌지 않아 그대로 두면 글 전체 폭을 차지하고, 오른쪽 화살표가 찌그러짐
 */
private data class ShrunkMinWidth(private val full: TextUnit) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        // Android는 큰 글자를 비선형으로 키워 sp 비율과 px 비율이 다름
        ceil(measurable.minIntrinsicWidth(height) * (full * TITLE_MIN_SCALE).toPx() / full.toPx()).toInt()
}

@Composable
private fun SmallTitle(title: String, onClick: (() -> Unit)?, active: Boolean, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .then(
                if (onClick == null || !active) {
                    Modifier
                } else {
                    // 누르는 면만 글자 양옆 8까지 넓히고 글자는 큰 제목과 같은 왼쪽 선에 둠
                    // 넓힌 만큼 안쪽을 다시 채우지 않으면 접히는 순간 글자가 왼쪽으로 밀려 보임
                    Modifier
                        .diaryTouchOutset(horizontal = DiarySpacing.x2, vertical = DiarySpacing.x2)
                        .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                        .padding(horizontal = DiarySpacing.x2)
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
    ) {
        val style = DiaryTheme.typography.headline.copy(color = colors.textPrimary).limitFontScale()
        BasicText(
            title,
            modifier = Modifier.weight(1f, fill = false).then(ShrunkMinWidth(style.fontSize)),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(style, TITLE_MIN_SCALE)
        )
        // 누를 수 없는 동안에도 자리를 남겨, 접히는 순간 오른쪽 단추 폭이 바뀌지 않음
        if (onClick != null) {
            DiaryIcon(DiaryIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary, size = DiaryIconSize.i16)
        }
    }
}

/**
 * 목록 위 머리(큰 제목과 그 아래 줄)를 스크롤한 만큼 접는 상태
 * 위로 올리면 머리부터 접히고, 목록이 맨 위에 닿은 뒤 더 내려야 다시 펼쳐짐(Material 3 큰 바와 같음)
 * 손을 떼면 반 넘게 접힌 쪽으로 붙음
 * 플랫폼 코드 없이 Compose 중첩 스크롤만 써 Android와 iOS에서 같게 움직임
 */
@Stable
class DiaryCollapsingHeaderState(initialFraction: Float = 0f) {
    /** 머리 전체 높이(px). 그려질 때 정해짐 */
    var height by mutableFloatStateOf(0f)
        internal set

    private var pendingFraction = initialFraction

    /** 0(다 펼침)에서 -[height](다 접힘)까지 */
    var offset by mutableFloatStateOf(0f)
        private set

    val fraction: Float get() = if (height <= 0f) pendingFraction else (-offset / height).coerceIn(0f, 1f)

    internal fun measured(full: Float) {
        if (full == height) return
        val keep = fraction
        height = full
        offset = -keep * full
    }

    fun snapToCollapsed() {
        pendingFraction = 1f
        offset = -height
    }

    fun snapToExpanded() {
        pendingFraction = 0f
        offset = 0f
    }

    /** 탭을 다시 눌러 맨 위로 갈 때처럼 스크롤 없이 목록을 올릴 때 머리도 펼침 */
    suspend fun expand() {
        animate(offset, 0f) { value, _ -> offset = value }
    }

    val connection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || height <= 0f) return Offset.Zero
                val next = (offset + available.y).coerceAtLeast(-height)
                val used = next - offset
                offset = next
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || height <= 0f) return Offset.Zero
                val next = (offset + available.y).coerceAtMost(0f)
                val used = next - offset
                offset = next
                return Offset(0f, used)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // 반쯤 걸쳐 멈추지 않게 가까운 쪽으로 붙임
                // 반쯤 접힌 채라면 목록은 맨 위라 펼쳐도 내용이 튀지 않음
                val now = fraction
                if (height > 0f && now > 0f && now < 1f) {
                    val target = if (now < HALF) 0f else -height
                    animate(offset, target) { value, _ -> offset = value }
                }
                return Velocity.Zero
            }
        }

    companion object {
        val Saver: Saver<DiaryCollapsingHeaderState, Float> = Saver(save = { it.fraction }, restore = { DiaryCollapsingHeaderState(it) })
    }
}

@Composable
fun rememberDiaryCollapsingHeaderState(): DiaryCollapsingHeaderState =
    rememberSaveable(saver = DiaryCollapsingHeaderState.Saver) { DiaryCollapsingHeaderState() }

/**
 * [state]만큼 위로 밀려 접히는 머리
 * 머리 높이가 줄어드는 만큼 아래 목록이 따라 올라옴
 * 내용은 위로 밀리며 바 밑으로 사라짐(큰 제목이 바 밑으로 들어가는 모습)
 * 접힐수록 옅어져, 다 접히면 바 밑에 얼룩으로 남지 않음
 */
@Composable
fun DiaryCollapsingHeader(state: DiaryCollapsingHeaderState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(
        content = content,
        modifier = modifier.fillMaxWidth().graphicsLayer {
            alpha = 1f - state.fraction
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val full = placeables.sumOf { it.height }
        state.measured(full.toFloat())
        val shown = (full + state.offset).roundToInt().coerceIn(0, full)
        layout(constraints.maxWidth, shown) {
            var y = shown - full
            for (p in placeables) {
                p.placeRelative(0, y)
                y += p.height
            }
        }
    }
}

/**
 * 스크롤 안에 큰 제목이 있는 화면(돌아보기, 설정)에서 접힌 정도 측정
 * 제목이 스크롤 내용 맨 위에 있다고 보고, 스크롤한 거리를 제목 높이로 나눔
 */
fun titleCollapse(scrolled: Int, titleHeight: Int): Float =
    if (titleHeight <= 0) 0f else (scrolled.toFloat() / titleHeight).coerceIn(0f, 1f)

/**
 * 탭 화면 큰 제목의 자리. 바와 사이를 띄우고, 띄운 만큼까지 더한 높이를 [onHeight]로 알림
 * 다 접혔을 때가 제목이 바 밑으로 다 들어간 때와 맞음
 */
fun Modifier.diaryTabTitle(onHeight: (Int) -> Unit): Modifier =
    onSizeChanged { onHeight(it.height) }.padding(top = DiarySpacing.tabTitleGap)

/** 스크롤 안의 큰 제목을 접힌 만큼 옅게. 다 접히면 작은 제목 뒤에 얼룩으로 남지 않음([DiaryCollapsingHeader]와 같음) */
fun Modifier.diaryLargeTitle(collapsed: () -> Float): Modifier = graphicsLayer { alpha = 1f - collapsed() }

/**
 * 스크롤이 멈췄을 때 큰 제목이 반쯤 걸쳐 있으면 가까운 쪽으로 붙임
 * 홈의 접히는 머리와 같은 규칙이라 탭마다 손맛이 같음
 */
@Composable
fun SnapTitleOnRest(scroll: ScrollState, titleHeight: Int) {
    LaunchedEffect(scroll, titleHeight) {
        snapshotFlow { scroll.isScrollInProgress }.collect { moving ->
            val now = scroll.value
            if (!moving && titleHeight > 0 && now in 1 until titleHeight) {
                scroll.animateScrollTo(if (now < titleHeight / 2) 0 else titleHeight)
            }
        }
    }
}

private const val HALF = 0.5f

// 유리 그림자가 잘리지 않는 폭
private val LeadingShadow = DiarySpacing.x4

/** 작은 제목(17sp, 큰 글자에서 22sp)을 줄이는 끝 */
private const val TITLE_MIN_SCALE = 0.6f
