package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 폭 360, 글자 200%에서 작은 제목과 옆의 단추가 자리를 나누는 것 */
@OptIn(ExperimentalTestApi::class)
class DiaryTabTopBarTest {
    private fun ComposeUiTest.setBar(accessory: Boolean, actions: () -> Int) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) {
                    DiaryTabTopBar(
                        title = LONG_MONTH,
                        collapsed = { 1f },
                        onTitleClick = {},
                        accessory = {
                            if (accessory) Box(Modifier.size(48.dp).semantics { contentDescription = "warning" })
                        }
                    ) {
                        DiaryGlassActions { repeat(actions()) { Action(DiaryIcons.ChevronRight, "action$it", {}) } }
                    }
                }
            }
        }
    }

    /** iOS는 말줄임된 줄도 아니라고 답해 글의 폭과 칸을 견줌 */
    private fun ComposeUiTest.titleCut(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        val measured = onNodeWithText(LONG_MONTH, useUnmergedTree = true).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        check(measured == true)
        return layouts.single().run { multiParagraph.intrinsics.maxIntrinsicWidth > size.width + 1f }
    }

    @Test
    fun the_title_shrinks_instead_of_being_cut() = runComposeUiTest {
        setBar(accessory = false, actions = { 4 })
        assertEquals(false, titleCut())
    }

    /** 다 줄어든 제목이 [오늘]이 사라졌다 다시 나오면 줄인 크기에서 또 줄여 잡혀 잘리던 것 */
    @Test
    fun the_title_is_whole_after_a_button_comes_back() = runComposeUiTest {
        var actions by mutableIntStateOf(4)
        setBar(accessory = false, actions = { actions })
        for (count in listOf(1, 4)) {
            actions = count
            waitForIdle()
        }
        assertEquals(false, titleCut())
    }

    /** 접힌 동안 칩의 움직임이 화면 밖에서 끝나버리지 않게, 보이는지를 칩에 알림 */
    @Test
    fun the_chip_knows_whether_it_is_shown() = runComposeUiTest {
        var collapsed by mutableFloatStateOf(1f)
        var shown: Boolean? = null
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryTabTopBar(
                    title = "title",
                    collapsed = { collapsed },
                    leading = {
                        shown = it
                        DiaryStatusChip("chip", onClick = {}) { DiaryStatusChipText("36") }
                    }
                )
            }
        }
        assertEquals(false, shown)
        onNodeWithContentDescription("chip").assertIsNotDisplayed()
        collapsed = 0f
        waitForIdle()
        assertEquals(true, shown)
        onNodeWithContentDescription("chip").assertIsDisplayed()
    }

    /** 배지 칩이 사라지는 순간 오른쪽 단추 폭이 바뀌던 것 */
    @Test
    fun the_button_keeps_its_width_when_the_chip_leaves() = runComposeUiTest {
        var collapsed by mutableFloatStateOf(0f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.width(360.dp)) {
                        DiaryTabTopBar(
                            title = "Resumen",
                            collapsed = { collapsed },
                            leading = { DiaryStatusChip("chip", onClick = {}) { DiaryStatusChipText("36") } },
                            actions = { DiaryGlassTextButton(LONG_BUTTON, {}) }
                        )
                    }
                }
            }
        }
        val before = onNodeWithText(LONG_BUTTON).getUnclippedBoundsInRoot().width
        collapsed = 1f
        waitForIdle()
        assertEquals(before, onNodeWithText(LONG_BUTTON).getUnclippedBoundsInRoot().width)
        onNodeWithContentDescription("chip").assertIsNotDisplayed()
    }

    /** 홈의 백업 경고 단추가 긴 달 이름에 밀려 눌리던 것 */
    @Test
    fun the_accessory_keeps_its_width() = runComposeUiTest {
        setBar(accessory = true, actions = { 2 })
        assertEquals(48.dp, onNodeWithContentDescription("warning").getUnclippedBoundsInRoot().width)
        assertEquals(false, titleCut())
    }
}

/** 날짜 형식처럼 줄바꿈 없는 공백으로 붙은 달 */
private const val LONG_MONTH = "septiembre\u00a0de\u00a02026"
private const val LONG_BUTTON = "Estadísticas muy avanzadas"
