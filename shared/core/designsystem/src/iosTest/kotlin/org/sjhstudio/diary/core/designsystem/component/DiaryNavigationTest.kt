package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryFontMetrics
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily

// 하단 탭·레일 이름이 기기 글자 크기 200%에서도 칸 안에서 잘리지 않음(docs/design.md 하단 탭)
// 이름과 글꼴을 직접 넣어 시뮬레이터 언어와 상관없이 봄
@OptIn(ExperimentalTestApi::class)
class DiaryNavigationTest {
    private val labels =
        mapOf(
            "ko" to listOf("홈", "달력", "돌아보기", "설정"),
            "en" to listOf("Home", "Calendar", "Insights", "Settings"),
            "ja" to listOf("ホーム", "カレンダー", "ふりかえり", "設定"),
            "es" to listOf("Inicio", "Calendario", "Resumen", "Ajustes"),
            "pt" to listOf("Início", "Calendário", "Insights", "Configurações"),
            "de" to listOf("Start", "Kalender", "Rückblick", "Einstellungen"),
            "fr" to listOf("Accueil", "Calendrier", "Bilan", "Paramètres")
        )

    @Test
    fun bar_labels_are_not_clipped_at_large_text() {
        for ((language, names) in labels) {
            for (width in listOf(320.dp, 360.dp)) {
                for (fontScale in listOf(1f, 1.3f, 2f)) {
                    val clipped = clippedLabels(fontScale, width) { GlassBar(items(names)) }
                    assertEquals(emptyList(), clipped, "$language $width $fontScale")
                }
            }
        }
    }

    @Test
    fun rail_labels_are_not_clipped_at_large_text() {
        for ((language, names) in labels) {
            for (fontScale in listOf(1f, 2f)) {
                val clipped = clippedLabels(fontScale) { DiaryNavigationRail(items(names), selected = 0, onSelect = {}) }
                assertEquals(emptyList(), clipped, "$language $fontScale")
            }
        }
    }

    /** 고급 통계 기간 탭. 칸을 넘으면 글자를 줄임 */
    @Test
    fun segmented_tabs_are_not_clipped_at_large_text() {
        for (names in listOf(listOf("30 Tage", "Dieses Jahr", "Alle"), listOf("30 jours", "Cette année", "Tout"))) {
            for (fontScale in listOf(1f, 1.3f)) {
                for (selected in names.indices) {
                    val clipped = clippedLabels(fontScale) { DiarySegmentedTabs(names, selected, onSelect = {}) }
                    assertEquals(emptyList(), clipped, "${names[selected]} $fontScale")
                }
            }
        }
    }

    /** 앱 틀은 레일을 재지 않고 이 값만큼 비움. 실제 크기와 어긋나면 화면이 레일에 가리거나 뜸 */
    @Test
    fun rail_takes_the_space_the_shell_leaves() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp).height(640.dp)) {
                    DiaryNavigationRail(items(labels.getValue("ko")), selected = 0, onSelect = {}, Modifier.testTag(RAIL))
                }
            }
        }

        onNodeWithTag(RAIL).assertWidthIsEqualTo(DiaryRailWidth)
    }

    /** 낮은 가로 화면에서도 쓰기 버튼을 둔 채 네 칸을 각각 눌러 고를 수 있음 */
    @Test
    fun rail_cells_are_picked_on_low_screens() {
        for (height in listOf(280.dp, 304.dp, 320.dp, 400.dp)) {
            runComposeUiTest {
                var picked by mutableIntStateOf(0)
                setContent {
                    DiaryTheme(darkTheme = false) {
                        Box(Modifier.width(800.dp).height(height)) {
                            DiaryNavigationRail(items(labels.getValue("ko")), picked, { picked = it }) { Box(Modifier.size(56.dp)) }
                        }
                    }
                }
                val tabs = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                for (cell in listOf(3, 2, 1, 0)) {
                    tabs[cell].performTouchInput { click() }
                    waitForIdle()
                    assertEquals(cell, picked, "$height")
                }
            }
        }
    }

    /** 화면 읽기는 손가락이 아니라 접근성 누르기로 탭을 고름 */
    @Test
    fun tabs_are_picked_by_screen_readers() = runComposeUiTest {
        var picked by mutableIntStateOf(0)
        setContent {
            DiaryTheme(darkTheme = false) { DiaryGlassTabs(items(labels.getValue("ko")), picked, { picked = it }) }
        }
        val tabs = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        for (cell in listOf(3, 1, 0)) {
            tabs[cell].performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            assertEquals(cell, picked)
        }
    }

    /** Android 하단 탭과 같은 크기와 자리 */
    @Composable
    private fun GlassBar(items: List<DiaryNavItem>) =
        DiaryGlassTabs(items, selected = 0, onSelect = {}, Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(64.dp))

    private fun items(names: List<String>) = names.map { DiaryNavItem(it, DiaryIcons.TabHome, DiaryIcons.TabHomeSelected) }

    /** 기본 글꼴과, 글자 폭이 더 넓은 시스템 글꼴 모두에서 봄 */
    private fun clippedLabels(fontScale: Float, width: Dp = 360.dp, content: @Composable () -> Unit): List<String> =
        clippedLabels(fontScale, width, { DiaryTypeface(pretendardFamily(), DiaryFontMetrics.Pretendard) }, content) +
            clippedLabels(fontScale, width, { DiaryTypeface(FontFamily.Default, metrics = null) }, content)

    private fun clippedLabels(
        fontScale: Float,
        width: Dp,
        typeface: @Composable () -> DiaryTypeface,
        content: @Composable () -> Unit
    ): List<String> {
        var clipped = emptyList<String>()
        runComposeUiTest {
            setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    DiaryTheme(darkTheme = false, typeface()) { Box(Modifier.width(width).height(640.dp)) { content() } }
                }
            }
            clipped = layouts().filter { it.isClipped() }.map {
                "${it.layoutInput.text.text} ${it.layoutInput.style.fontSize} ${it.multiParagraph.maxIntrinsicWidth}px / ${it.size}"
            }
        }
        return clipped
    }

    private fun ComposeUiTest.layouts(): List<TextLayoutResult> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().map { node ->
            val results = mutableListOf<TextLayoutResult>()
            check(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) == true)
            results.single()
        }

    // `hasVisualOverflow`는 쓰지 않음
    // 가운데 맞춘 한 줄 글자는 칸 폭으로 배치돼 넘치지 않아도 폭이 넘친다고 나옴
    // 그래서 글자 높이가 칸보다 큰지, 글자가 제 폭보다 좁게 보이는지로 잘림을 봄
    private fun TextLayoutResult.isClipped() = didOverflowHeight || multiParagraph.maxIntrinsicWidth > size.width + 0.5f
}

private const val RAIL = "rail"
