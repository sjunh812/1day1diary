package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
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
