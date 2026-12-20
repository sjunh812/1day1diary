package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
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
import dev.chrisbanes.haze.rememberHazeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class PresentationTest {
    @Test
    fun dark_close_buttons_reflect_the_same_light_on_every_surface() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = true) {
                val glass = WindowGlass(rememberHazeState(), dark = true, opaque = false)
                CompositionLocalProvider(LocalWindowGlass provides glass) {
                    Row {
                        for (surface in ButtonSurface.entries) {
                            CompositionLocalProvider(LocalButtonSurface provides surface) {
                                DiaryGlassIconButton(DiaryIcons.Close, "닫기", {}, Modifier.testTag(surface.name))
                            }
                        }
                    }
                }
            }
        }
        val page = onNodeWithTag(ButtonSurface.Page.name).captureToImage().toPixelMap()
        for (surface in listOf(ButtonSurface.Sheet, ButtonSurface.Dialog)) {
            val close = onNodeWithTag(surface.name).captureToImage().toPixelMap()
            assertEquals(page.width, close.width)
            assertEquals(page.height, close.height)
            // 아이콘과 이웃 버튼의 그림자를 제외하고 위아래 반사광을 비교한다.
            for (x in page.width / 4 until page.width * 3 / 4) {
                for (y in 0 until page.height / 4) {
                    val bottom = page.height - 1 - y
                    assertEquals(page[x, y].green, close[x, y].green, 0.01f)
                    assertEquals(page[x, bottom].green, close[x, bottom].green, 0.01f)
                }
            }
        }
    }

    @Test
    fun dark_controls_reflect_light_inside_both_edges() = runComposeUiTest {
        val widths = listOf(44, 104, 300)
        setContent {
            DiaryTheme(darkTheme = true) {
                val glass = WindowGlass(rememberHazeState(), dark = true, opaque = false)
                CompositionLocalProvider(LocalWindowGlass provides glass) {
                    Column {
                        for (width in widths) {
                            Box(
                                Modifier.size(width.dp, 44.dp).testTag("control-$width")
                                    .diaryGlass(CircleShape, DiaryTheme.colors.surface, source = null)
                            )
                        }
                    }
                }
            }
        }
        for (width in widths) {
            val pixels = onNodeWithTag("control-$width").captureToImage().toPixelMap()
            val x = pixels.width / 2
            val center = pixels[x, pixels.height / 2].green
            // 왼쪽 위 원호의 45도 지점에서도 반사가 이어져야 한다.
            val corner = pixels.height * 15 / 100
            assertTrue((corner - 1..corner + 1).any { pixels[it, corner].green > center + 0.03f })
            assertTrue(pixels[x, 0].green > center)
            assertTrue(pixels[x, pixels.height - 1].green > center)
            assertTrue(pixels[0, pixels.height / 2].green <= center + 0.02f)
            assertTrue(pixels[pixels.width - 1, pixels.height / 2].green <= center + 0.02f)
        }
    }

    @Test
    fun sheet_reflection_follows_only_the_upper_corners() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = true) {
                val glass = WindowGlass(rememberHazeState(), dark = true, opaque = false)
                Box(
                    Modifier.size(160.dp, 120.dp).testTag("sheet")
                        .modalGlass(glass, 34.dp, DiaryTheme.colors.surface, topOnly = true)
                )
            }
        }
        val pixels = onNodeWithTag("sheet").captureToImage().toPixelMap()
        // 반지름 34dp인 모서리에서 윗면을 기준으로 30도와 45도의 밝기를 비교한다.
        val scale = pixels.width / 160f
        val x = (17f * scale).toInt()
        val y = (4.56f * scale).toInt()
        val corner = (10f * scale).toInt()
        val near = (y - 1..y + 1).maxOf { pixels[x, it].green }
        val far = (corner - 1..corner + 1).maxOf { pixels[it, corner].green }
        val bottom = (y - 1..y + 1).maxOf { pixels[x, pixels.height - 1 - it].green }
        assertTrue(near > bottom + 0.03f, "위쪽과 아래쪽 모서리 밝기 $near, $bottom")
        assertTrue(near > far, "30도와 45도 밝기 $near, $far")
    }

    @Test
    fun sheet_text_action_uses_the_full_content_width() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(320.dp)) { DiarySheetTextButton("광고 없애기", {}) }
            }
        }
        val action = onNodeWithText("광고 없애기").getBoundsInRoot()
        assertEquals(320.dp, action.right - action.left)
        assertTrue(action.bottom - action.top >= 48.dp)
    }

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
