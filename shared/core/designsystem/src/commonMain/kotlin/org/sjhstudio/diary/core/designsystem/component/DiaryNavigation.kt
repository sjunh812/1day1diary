package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale

/**
 * 하단 탭·레일 한 칸. 고른 칸은 [selectedIcon](채운 아이콘)을 씀
 * [dot]은 새 소식 점(테마 색, M3 작은 배지 6)과 화면 읽기가 읽을 뜻. null이면 점 없음
 */
class DiaryNavItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val dot: String? = null)

/** 이 폭부터 하단 탭 대신 레일(`docs/design.md` 넓은 화면, M3 medium 600dp) */
val DiaryRailMinWidth: Dp = 600.dp

private val NavEdge = 1.dp
private val NavDot = 6.dp

// 칸 모서리에 두면 아이콘 그림에 붙어 보여 밖으로 조금
private val NavDotOffset = DiarySpacing.x0_5
private val BarRowHeight = 64.dp
private val RailColumnWidth = 80.dp

// 긴 이름이 칸 끝과 경계선에 붙지 않게
private val LabelInset = 2.dp
private const val LABEL_MIN_SCALE = 0.6f

/** 레일이 차지하는 폭. 칸 80 + 오른쪽 경계선 */
val DiaryRailWidth: Dp = RailColumnWidth + NavEdge

/**
 * 하단 탭이 차지하는 높이. 위 경계선 + 64 + 시스템 내비게이션
 * 재지 않고 바로 셈. 재면 다시 그린 첫 장면에 0이라 화면이 튐
 */
@Composable
fun diaryNavigationBarHeight(): Dp = NavEdge + BarRowHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * 창 폭에 맞는 화면 좌우 여백을 안쪽 화면에 줌(`docs/design.md` 간격)
 * 레일이 나오는 폭부터 24.
 * 잠금, 기록 이전, 시작 화면은 앱 틀 바깥이라 앱 뿌리에서 감쌈
 */
@Composable
fun ProvideScreenGutter(content: @Composable () -> Unit) {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val gutter = if (width >= DiaryRailMinWidth) DiarySpacing.screenWide else DiarySpacing.screenCompact
    CompositionLocalProvider(LocalScreenGutter provides gutter, content = content)
}

/**
 * 하단 탭(`docs/design.md` 하단 탭, M3 내비 바 64, Figma "설정 (S6)" tab-bar)
 * 64 + 안전 영역 · 칸은 폭을 고르게 나누고 높이 56 · 아이콘 24 · 이름 `micro` · 위 경계선 `line`
 * 고른 탭은 보라가 아니라 `textPrimary`와 채운 아이콘, 나머지는 `textSecondary`
 */
@Composable
fun DiaryNavigationBar(items: List<DiaryNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    Column(modifier.fillMaxWidth().background(colors.canvas)) {
        Box(Modifier.fillMaxWidth().height(NavEdge).background(colors.line))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(BarRowHeight)
                .padding(start = DiarySpacing.x3, end = DiarySpacing.x3, top = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            items.forEachIndexed { index, item ->
                NavCell(item, index == selected, Modifier.weight(1f).height(56.dp)) { onSelect(index) }
            }
        }
    }
}

/**
 * 레일(600dp 이상, `docs/design.md` 레일, M3 narrow rail 80)
 * 칸 80×64, 오른쪽 경계선 `line`
 * 맨 위 쓰기 버튼 자리는 [header]로 채움
 * 버튼 아래 여백은 부르는 쪽이 정함
 * 낮은 가로 화면에서 칸이 넘치면 스크롤
 */
@Composable
fun DiaryNavigationRail(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {}
) {
    val colors = DiaryTheme.colors
    Row(modifier.fillMaxHeight().background(colors.canvas)) {
        Column(
            Modifier.width(
                RailColumnWidth
            ).fillMaxHeight().systemBarsPadding().verticalScroll(rememberScrollState()).padding(top = DiarySpacing.x5),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            header()
            // 칸 사이 12(Figma 내비게이션 레일)
            Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
                items.forEachIndexed { index, item ->
                    NavCell(item, index == selected, Modifier.width(RailColumnWidth).height(64.dp)) { onSelect(index) }
                }
            }
        }
        Box(Modifier.width(NavEdge).fillMaxHeight().background(colors.line))
    }
}

@Composable
private fun NavCell(item: DiaryNavItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val tint = if (selected) colors.textPrimary else colors.textSecondary
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16)
                .selectable(selected = selected, role = Role.Tab, interactionSource = interaction, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            DiaryIcon(if (selected) item.selectedIcon else item.icon, contentDescription = null, tint = tint)
            if (item.dot != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = NavDotOffset, y = -NavDotOffset)
                        .size(NavDot)
                        .background(colors.accent, DiaryShapes.full)
                )
            }
        }
        Spacer(Modifier.height(DiarySpacing.x1))
        // 이름은 기기 글자 크기를 1.3배까지만 따르고, 그래도 칸을 넘는 긴 언어는 글자를 줄임
        // 화면 읽기는 이름 다음에 점 뜻
        val style = DiaryTheme.typography.micro.limitFontScale().copy(color = tint)
        BasicText(
            item.label,
            Modifier.padding(horizontal = LabelInset).semantics { item.dot?.let { contentDescription = "${item.label}, $it" } },
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(style, LABEL_MIN_SCALE)
        )
    }
}
