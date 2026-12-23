package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 보이는 칩만큼 자리를 차지하는 칩: 이름과의 간격은 규격대로, 누르는 곳은 48 그대로(docs/design.md 칩)
@OptIn(ExperimentalTestApi::class)
class DiaryChipTest {
    @Test
    fun chip_takes_only_its_visible_height() = runComposeUiTest {
        show(fontScale = 1f)

        assertDp(32.dp, height(SLOT), "자리")
        assertDp(48.dp, height(FIRST), "누르는 곳")
    }

    /** 글자가 커지면 칩이 커진 만큼 자리도 커져 이름에 붙지 않음 */
    @Test
    fun the_slot_grows_with_the_chip_at_large_text() {
        for ((scale, visible) in listOf(2f to 40.dp, 3f to 60.dp)) {
            runComposeUiTest {
                show(scale)

                assertDp(visible, height(SLOT), "글자 $scale 자리")
                assertDp(maxOf(visible, DiarySpacing.minTouchTarget), height(FIRST), "글자 $scale 누르는 곳")
            }
        }
    }

    /** 두 줄로 놓아도 누르는 곳이 겹치지 않고, 보이는 칩 바깥 8도 눌림 */
    @Test
    fun rows_do_not_share_touch_areas() = runComposeUiTest {
        val pressed = mutableListOf<String>()
        show(fontScale = 1f) { pressed += it }

        val first = onNodeWithTag(FIRST).getUnclippedBoundsInRoot()
        val second = onNodeWithTag(SECOND).getUnclippedBoundsInRoot()
        assertTrue(first.bottom <= second.top, "첫 줄 끝 ${first.bottom}, 둘째 줄 처음 ${second.top}")

        onNodeWithTag(FIRST).performTouchInput { click(topCenter.copy(y = 1f)) }
        onNodeWithTag(FIRST).performTouchInput { click(bottomCenter.copy(y = bottom - 1f)) }
        onNodeWithTag(SECOND).performTouchInput { click(topCenter.copy(y = 1f)) }
        assertEquals(listOf(FIRST, FIRST, SECOND), pressed)
    }

    private fun ComposeUiTest.show(fontScale: Float, onPress: (String) -> Unit = {}) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DiaryTheme(darkTheme = false) {
                    Column(
                        Modifier.width(300.dp).height(400.dp).padding(top = DiarySpacing.x6),
                        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
                    ) {
                        Box(Modifier.testTag(SLOT)) {
                            DiaryChip("망원동", false, { onPress(FIRST) }, Modifier.testTag(FIRST), fitVisible = true)
                        }
                        DiaryChip("연남동", false, { onPress(SECOND) }, Modifier.testTag(SECOND), fitVisible = true)
                    }
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.height(tag: String): Dp = onNodeWithTag(tag).getUnclippedBoundsInRoot().let { it.bottom - it.top }

    private fun assertDp(expected: Dp, actual: Dp, what: String) =
        assertTrue(abs((expected - actual).value) < 1f, "$what: $expected 이어야 하는데 $actual")
}

private const val SLOT = "slot"
private const val FIRST = "first"
private const val SECOND = "second"
