package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 긴 언어·큰 글자에서 오른쪽 단추가 칩 자리를 밀고 들어오지 않음
@OptIn(ExperimentalTestApi::class)
class DiaryStatusChipTest {
    private data class Widths(val chip: Dp, val gap: Dp)

    private fun bar(width: Dp): Widths {
        var widths = Widths(0.dp, 0.dp)
        runComposeUiTest {
            setContent {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.width(width)) {
                        DiaryTabTopBar(
                            title = "Rückblick",
                            collapsed = { 0f },
                            leading = { DiaryStatusChip("chip", onClick = {}) { DiaryStatusChipText("33개") } },
                            actions = { DiaryButton("Erweiterte Statistik", {}, size = DiaryButtonSize.Small) }
                        )
                    }
                }
            }
            val chip = onNodeWithContentDescription("chip").getUnclippedBoundsInRoot()
            val button = onNodeWithText("Erweiterte Statistik").getUnclippedBoundsInRoot()
            widths = Widths(chip.width, button.left - chip.right)
        }
        return widths
    }

    @Test
    fun a_narrow_bar_keeps_the_whole_chip() {
        val narrow = bar(200.dp)
        assertTrue(abs((narrow.chip - bar(600.dp).chip).value) < 1f, "chip ${narrow.chip}")
        assertTrue(narrow.gap >= 0.dp, "gap ${narrow.gap}")
    }

    @Test
    fun the_dot_does_not_widen_the_chip() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Column {
                    DiaryStatusChip("plain", onClick = {}) { DiaryStatusChipText("33개") }
                    DiaryStatusChip("dotted", onClick = {}, dot = true) { DiaryStatusChipText("33개") }
                }
            }
        }
        assertEquals(
            onNodeWithContentDescription("plain").getUnclippedBoundsInRoot().width,
            onNodeWithContentDescription("dotted").getUnclippedBoundsInRoot().width
        )
    }

    /** 누른 면이 점을 덮으면 칩에 걸친 쪽만 어두워져 점이 두 톤으로 갈라짐 */
    @Test
    fun the_dot_keeps_its_color_while_pressed() = runComposeUiTest {
        var accent = Color.Unspecified
        setContent {
            DiaryTheme(darkTheme = false) {
                accent = DiaryTheme.colors.accentOnGlass
                DiaryStatusChip("dotted", onClick = {}, dot = true) { DiaryStatusChipText("33개") }
            }
        }
        val chip = onNodeWithContentDescription("dotted")
        val before = chip.captureToImage().toPixelMap().count(accent)
        chip.performTouchInput { down(center) }
        mainClock.advanceTimeBy(500)
        val pressed = chip.captureToImage().toPixelMap().count(accent)

        assertTrue(before > 0, "dot not drawn")
        // 칩과 함께 6%까지 줄어 넓이는 조금 작아짐
        assertTrue(pressed > before * 0.7f, "accent pixels $before -> $pressed")
    }

    private fun PixelMap.count(color: Color): Int =
        (0 until height).sumOf { y -> (0 until width).count { x -> this[x, y].toArgb() == color.toArgb() } }
}
