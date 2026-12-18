package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextMotion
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
data class DiaryNavItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val dot: String? = null)

/** 이 폭부터 하단 탭 대신 레일(`docs/design.md` 넓은 화면, M3 medium 600dp) */
val DiaryRailMinWidth: Dp = 600.dp

private val NavDot = 6.dp

// 칸 모서리에 두면 아이콘 그림에 붙어 보여 밖으로 조금
private val NavDotOffset = DiarySpacing.x0_5
private val RailEdge = DiarySpacing.x3
private val RailBarWidth = 72.dp
internal val RailCell = 72.dp

// 긴 이름이 칸 끝에 붙지 않게
private val LabelInset = 2.dp
private const val LABEL_MIN_SCALE = 0.6f

/** 레일이 차지하는 폭. 알약 양옆을 같게 비워 그림자와 누를 때 커진 알약이 잘리지 않음 */
val DiaryRailWidth: Dp = RailBarWidth + RailEdge * 2

/**
 * 하단 탭이 차지하는 높이. 시스템 내비게이션까지
 * 재지 않고 바로 셈. 재면 다시 그린 첫 장면에 0이라 화면이 튐
 */
@Composable
expect fun diaryNavigationBarHeight(): Dp

/** 하단 탭이 화면 그림 위의 별도 층이면 true. 새 화면이 덮지 못해 전환 때 가려진 만큼 잘라 냄 */
expect val DiaryNavigationBarFloatsAbove: Boolean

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
 * 하단 탭(`docs/design.md` 하단 탭). 내용 위에 떠 있고 뒤가 비침
 * iOS는 시스템 탭 바(iOS 26부터 리퀴드 글래스), Android는 같은 꼴로 그린 유리 알약
 * 고른 탭은 채운 아이콘과 이름에 테마 색(`accentOnGlass`), 뒤에 회색 알약. 나머지는 `textPrimary`
 */
@Composable
expect fun DiaryNavigationBar(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false
)

/**
 * 레일(600dp 이상, `docs/design.md` 레일). 하단 탭을 세로로 세운 유리 알약이 화면 왼쪽에 떠 있음
 * 알약 폭 72, 칸 높이 72. 맨 위 쓰기 버튼 자리는 [header]로 채움
 * 낮은 가로 화면에서는 칸 높이를 줄여 네 칸을 모두 보임
 */
@Composable
fun DiaryNavigationRail(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null
) {
    // 밑으로 지나가는 내용이 없어 바탕을 비춤
    DiaryStillPage(modifier.width(DiaryRailWidth)) {
        Column(
            Modifier
                .padding(start = RailEdge)
                .width(RailBarWidth)
                .fillMaxHeight()
                .systemBarsPadding()
                .padding(top = DiarySpacing.x5, bottom = DiarySpacing.x3),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
        ) {
            header?.invoke()
            DiaryGlassTabs(
                items,
                selected,
                onSelect,
                Modifier.weight(1f, fill = false).heightIn(max = RailCell * items.size + DiarySpacing.x1 * 2).fillMaxSize(),
                vertical = true
            )
        }
    }
}

/** 칸 안의 아이콘과 이름. [filled]면 채운 아이콘 */
@Composable
internal fun NavCellContent(item: DiaryNavItem, filled: Boolean, tint: Color, modifier: Modifier) {
    val colors = DiaryTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            DiaryIcon(if (filled) item.selectedIcon else item.icon, contentDescription = null, tint = tint)
            if (item.dot != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = NavDotOffset, y = -NavDotOffset)
                        .size(NavDot)
                        .background(colors.accentOnGlass, DiaryShapes.full)
                )
            }
        }
        Spacer(Modifier.height(DiarySpacing.x0_5))
        // 이름은 기기 글자 크기를 1.3배까지만 따르고, 그래도 칸을 넘는 긴 언어는 글자를 줄임
        // 화면 읽기는 이름 다음에 점 뜻
        // 누르는 동안 커지는 글자라 배율이 바뀌어도 픽셀에 맞춰 튀지 않게 그림
        val style = DiaryTheme.typography.tabLabel.limitFontScale().copy(color = tint, textMotion = TextMotion.Animated)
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
