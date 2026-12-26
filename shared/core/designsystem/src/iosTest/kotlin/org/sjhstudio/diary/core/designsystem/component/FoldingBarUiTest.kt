package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 낮은 화면에서 접는 상단 바. 접힌 동안에는 그 자리를 본문이 씀 */
@OptIn(ExperimentalTestApi::class)
class FoldingBarUiTest {
    private var shown by mutableFloatStateOf(1f)
    private var barClicks = 0
    private var bodyClicks = 0
    private val tops = mutableListOf<Dp>()

    @Test
    fun an_open_bar_takes_the_touch() = page {
        onNodeWithTag(BAR).assertIsDisplayed()
        tapTop()
        assertEquals(1 to 0, barClicks to bodyClicks)
    }

    @Test
    fun a_folded_bar_gives_its_place_to_the_body() = page {
        shown = 0f
        waitForIdle()
        onNodeWithTag(BAR).assertIsNotDisplayed()
        tapTop()
        assertEquals(0 to 1, barClicks to bodyClicks)
    }

    @Test
    fun an_unfolded_bar_comes_back() = page {
        shown = 0f
        waitForIdle()
        shown = 1f
        waitForIdle()
        assertEquals(0.dp, onNodeWithTag(BAR).getUnclippedBoundsInRoot().top)
        tapTop()
        assertEquals(1 to 0, barClicks to bodyClicks)
    }

    // 접히는 프레임마다 화면을 다시 구성하면 끊김
    @Test
    fun folding_does_not_recompose_the_body() = page {
        val before = tops.toList()
        for (step in 9 downTo 0) {
            shown = step / 10f
            waitForIdle()
        }
        assertEquals(before, tops)
        assertTrue(before.all { it == HEIGHT })
    }

    // 높이 48보다 작은 버튼은 보이는 자리 밖까지 눌림. 바의 빈 곳이 그 누름을 가로채면 안 됨
    @Test
    fun a_small_button_takes_touches_just_outside() = page(barHeight = SMALL) {
        onRoot().performTouchInput { click(Offset(centerX, (SMALL + 1.dp).toPx())) }
        assertEquals(1 to 0, barClicks to bodyClicks)
    }

    private fun ComposeUiTest.tapTop() = onRoot().performTouchInput { click(Offset(centerX, HEIGHT.toPx() / 2)) }

    private fun page(barHeight: Dp = HEIGHT, block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryPageScaffold(
                    bar = {
                        Box(Modifier.height(HEIGHT)) {
                            Box(Modifier.fillMaxWidth().height(barHeight).testTag(BAR).clickable { barClicks++ })
                        }
                    },
                    barShown = { shown }
                ) { top ->
                    SideEffect { tops += top }
                    Box(Modifier.fillMaxSize().clickable { bodyClicks++ })
                }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val BAR = "bar"
        val HEIGHT = 56.dp
        val SMALL = 44.dp
    }
}
