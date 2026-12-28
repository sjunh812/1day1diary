package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 순정 iOS 탭 바에서 잰 값. 밑의 글자가 형태만 희미하게 비침
private val TabsBlur = 5.dp
private const val TABS_TINT = 0.7f

// iOS 26 탭 바에서 잰 값. 누르는 동안 알약이 바보다 커짐
private val PillOutset = 8.dp

// 쉬는 알약은 칸보다 넓음(iOS 알약은 칸의 1.17배). 세로는 칸 높이 그대로
private val PillOverhang = 6.dp
private val PillShadow = 12.dp
private const val HELD_BAR_SCALE = 0.043f
private const val HELD_ICON_SCALE = 0.16f
private const val PILL_ALPHA = 0.08f

// iOS 26 탭 바에서 잰 값. 떠오르면 라이트는 옅어지고 다크는 쉴 때 밝기 그대로
private const val LIFTED_PILL_ALPHA = 0.035f

// 낮은 화면에서 칸이 납작해져도 양 끝의 유리와 선택 표시가 같은 중심을 쓰게 함
internal data class RailCorner(val count: Int) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float = with(density) {
        val edge = DiarySpacing.x1.toPx()
        val cell = (shapeSize.height - edge * 2) / count
        minOf(shapeSize.width / 2, cell / 2 + edge)
    }
}

/**
 * 떠 있는 유리 탭. Android 하단 탭과 두 플랫폼의 레일([vertical])이 함께 씀
 * 누르면 알약이 유리로 떠서 그 칸으로 가고, 누른 채 밀면 손가락을 따라감
 */
@Composable
internal fun DiaryGlassTabs(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val slide =
        rememberPillSlide(
            items.size,
            selected,
            PillOutset,
            onSelect,
            reduceMotion,
            overhang = if (vertical) Dp.Hairline else PillOverhang,
            vertical = vertical,
            motion = PillMotion.TabBar
        )
    val shape = if (vertical) remember(items.size) { RoundedCornerShape(RailCorner(items.size)) } else CircleShape
    val colors = DiaryTheme.colors
    val liftedAlpha = if (LocalWindowGlass.current?.dark == true) PILL_ALPHA else LIFTED_PILL_ALPHA
    val lifted = colors.textPrimary.copy(alpha = liftedAlpha).compositeOver(colors.surface)
    val cells = rememberHazeState()
    val interactions = remember(items.size) { List(items.size) { MutableInteractionSource() } }
    Box(
        modifier
            .graphicsLayer {
                scaleX = 1f + HELD_BAR_SCALE * slide.grow
                scaleY = scaleX
            }
            .pressAndSlide(slide, LocalLayoutDirection.current == LayoutDirection.Rtl)
    ) {
        // 유리는 모양대로 잘려 알약과 겹쳐 둠
        Box(Modifier.matchParentSize().diaryGlass(shape, colors.surface, TABS_TINT, TabsBlur))
        Pill(slide, lifted)
        // 하단 탭의 글자와 아이콘은 목록을 넘겨도 그대로. 렌즈가 커질 때는 가장자리가 잘리지 않게 따로 그림
        Box(Modifier.matchParentSize().glassContentLayer { !vertical && slide.grow <= 0f }.hazeSource(cells)) {
            TabCells(slide, Modifier.clipToPill(slide, ClipOp.Difference).selectableGroup()) {
                items.forEachIndexed { index, item ->
                    NavCellContent(
                        item,
                        filled = false,
                        colors.textPrimary,
                        Modifier
                            .diaryPress(interactions[index], colors.textPrimary, DiaryShapes.full)
                            .selectable(index == selected, interactions[index], indication = null, role = Role.Tab) { onSelect(index) }
                    )
                }
            }
            // 알약이 지나는 자리만 고른 색으로 보임
            TabCells(slide, Modifier.clipToPill(slide, ClipOp.Intersect).clearAndSetSemantics {}) {
                items.forEach { item ->
                    NavCellContent(
                        item,
                        filled = true,
                        colors.accentOnGlass,
                        Modifier.graphicsLayer {
                            scaleX = 1f + HELD_ICON_SCALE * slide.grow
                            scaleY = scaleX
                        }
                    )
                }
            }
        }
        PillLens(
            slide,
            cells,
            color = lifted,
            rest = colors.textPrimary.copy(alpha = PILL_ALPHA).compositeOver(colors.surface),
            rim = true
        )
        // 포커스 테두리가 알약 모양에 잘리지 않게 맨 위에 그림
        TabCells(slide) { interactions.forEach { Box(Modifier.diaryGlassPartFocus(it, Color.Transparent, DiaryShapes.full)) } }
    }
}

/** 폭(가로)이나 높이(세로)를 고르게 나눈 칸. [cell]은 탭마다 하나씩 그림 */
@Composable
private fun TabCells(slide: PillSlide, modifier: Modifier = Modifier, cell: @Composable () -> Unit) {
    val vertical = slide.vertical
    val inner =
        if (vertical) {
            Modifier.padding(horizontal = DiarySpacing.x1, vertical = slide.inset)
        } else {
            Modifier.padding(horizontal = slide.inset, vertical = DiarySpacing.x1)
        }
    Layout(cell, modifier.fillMaxSize().then(inner)) { cells, constraints ->
        val width = if (vertical) constraints.maxWidth else constraints.maxWidth / cells.size
        val height = if (vertical) constraints.maxHeight / cells.size else constraints.maxHeight
        val placed = cells.map { it.measure(Constraints.fixed(width, height)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.forEachIndexed { index, tab -> if (vertical) tab.place(0, height * index) else tab.placeRelative(width * index, 0) }
        }
    }
}

/** 고른 칸 표시. 쉴 때는 옅은 회색, 이동하거나 누르는 동안은 떠오른 유리([lifted]). 그 위에 [PillLens]가 얹힘 */
@Composable
private fun BoxScope.Pill(slide: PillSlide, lifted: Color) {
    val colors = DiaryTheme.colors
    Box(
        Modifier
            .matchParentSize()
            // 그림자는 비치는 알약 안쪽에 남지 않게 바깥에만
            .clipToPill(slide, ClipOp.Difference)
            .placeOnPill(slide)
            // 그림자는 그대로 두고 층의 투명도만 바꿈. 층 밖으로 번지는 그림자가 잘리지 않게 그림마다 곱함
            .graphicsLayer {
                alpha = slide.grow
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .dropShadow(CircleShape, Shadow(PillShadow, colors.shadow))
    )
    Box(
        Modifier
            .matchParentSize()
            .placeOnPill(slide)
            .drawBehind {
                val radius = CornerRadius(size.minDimension / 2)
                drawRoundRect(lifted, cornerRadius = radius, alpha = slide.grow)
                drawRoundRect(colors.textPrimary, cornerRadius = radius, alpha = PILL_ALPHA * (1f - slide.grow))
            }
    )
}
