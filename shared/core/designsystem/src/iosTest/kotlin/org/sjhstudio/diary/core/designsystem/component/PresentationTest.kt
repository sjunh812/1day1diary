package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class PresentationTest {
    @Test
    fun menu_opens_from_the_top_right_without_moving_the_anchor() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides false) {
                Box(Modifier.size(200.dp).menuEntrance().testTag("menu"))
            }
        }
        val menu = onNodeWithTag("menu")
        val start = menu.getBoundsInRoot()
        mainClock.advanceTimeBy(200)
        val end = menu.getBoundsInRoot()
        assertTrue(start.left > end.left)
        assertTrue(start.bottom < end.bottom)
        assertEquals(end.right, start.right)
        assertEquals(end.top, start.top)
    }

    @Test
    fun reduced_motion_shows_menu_at_full_size_immediately() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Box(Modifier.size(200.dp).menuEntrance().testTag("menu"))
            }
        }
        val bounds = onNodeWithTag("menu").getBoundsInRoot()
        assertEquals(200.dp, bounds.right - bounds.left)
    }

    @Test
    fun photo_grid_menu_stays_inside_the_screen_gutter() {
        val position = ActionMenuPosition(8, margin = 20)
        val anchor = IntRect(0, 100, 120, 220)
        val menu = IntSize(232, 208)
        assertEquals(20, position.calculatePosition(anchor, IntSize(360, 640), LayoutDirection.Ltr, menu).x)
        assertEquals(4, position.calculatePosition(anchor, IntSize(240, 640), LayoutDirection.Ltr, menu).x)
    }

    @Test
    fun row_menu_keeps_the_gutter_and_flips_above_the_last_entry() {
        val position = ActionMenuPosition(8, 20)
        val window = IntSize(360, 640)
        val menu = IntSize(232, 112)
        val last = IntRect(0, 540, 360, 640)
        val first = IntRect(0, 100, 360, 200)
        assertEquals(IntOffset(108, 420), position.calculatePosition(last, window, LayoutDirection.Ltr, menu))
        assertTrue(position.above)
        assertEquals(IntOffset(20, 208), position.calculatePosition(first, window, LayoutDirection.Rtl, menu))
        assertTrue(!position.above)
    }

    @Test
    fun menu_follows_the_anchor_and_stays_inside_a_short_window() {
        val position = ActionMenuPosition(8)
        val anchor = IntRect(280, 50, 332, 94)
        val menu = IntSize(232, 168)
        assertEquals(IntOffset(100, 102), position.calculatePosition(anchor, IntSize(360, 640), LayoutDirection.Ltr, menu))
        assertEquals(IntOffset(128, 72), position.calculatePosition(anchor, IntSize(360, 240), LayoutDirection.Rtl, menu))
        assertEquals(IntOffset(0, 0), position.calculatePosition(anchor, IntSize(232, 168), LayoutDirection.Ltr, menu))
    }

    @Test
    fun support_action_comes_first_even_when_both_buttons_fit() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = true) {
                Box(Modifier.width(460.dp)) {
                    DiaryButtonPair("첨부 없이 문의", {}, "첨부해서 문의", {}, stacked = true)
                }
            }
        }
        val first = onNodeWithText("첨부해서 문의").getBoundsInRoot()
        val second = onNodeWithText("첨부 없이 문의").getBoundsInRoot()
        assertTrue(first.bottom < second.top)
        assertEquals(first.right - first.left, second.right - second.left)
    }

    @Test
    fun destructive_confirmation_distinguishes_cancel_from_confirm() = runComposeUiTest {
        var result = ""
        var cancel = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalConfirmation provides { model ->
                        cancel = model.cancel
                        DiaryButtonPair(model.cancel, model.onCancel, model.confirm, model.onConfirm)
                    }
                ) {
                    DiaryDialog("버릴까요?", "버리기", { result = "버림" }, { result = "유지" }, destructive = true)
                }
            }
        }
        onNodeWithText("버리기").performClick()
        assertEquals("버림", result)
        onNodeWithText(cancel).performClick()
        assertEquals("유지", result)
    }
}
