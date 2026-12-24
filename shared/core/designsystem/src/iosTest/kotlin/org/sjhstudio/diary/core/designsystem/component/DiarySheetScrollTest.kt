package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

private val SMALL_PHONE = Size(375f, 667f)

private val LANDSCAPE = Size(667f, 375f)

/** 긴 시트의 버튼과 스크롤 가장자리(`docs/design.md` 바텀 시트) */
@OptIn(ExperimentalTestApi::class)
class DiarySheetScrollTest {
    /** 스크롤을 시작하면 제목 아래와 버튼 위 32에서 내용이 서서히 흐려지고, 끝에서는 그대로 보임 */
    @Test
    fun content_fades_only_toward_the_hidden_side() = runSkikoComposeUiTest(SMALL_PHONE, Density(1f)) {
        setSheet()
        val top = onNodeWithTag("first").getBoundsInRoot().top.value.toInt()
        val bottom = onNodeWithText("완료").getBoundsInRoot().top.value.toInt() - 12

        // 처음: 위는 또렷하고 아래만 흐림
        assertEquals(1f, ink(top + 1), 0.02f)
        assertTrue(ink(bottom - 2) < 0.15f, "아래 끝 ${ink(bottom - 2)}")
        assertEquals(1f, ink(bottom - 34), 0.02f)

        scrollBy(200f)
        assertTrue(ink(top + 1) < 0.15f, "제목 아래 ${ink(top + 1)}")
        assertEquals(0.5f, ink(top + 16), 0.1f)
        assertEquals(1f, ink(top + 34), 0.02f)

        // 끝까지 내리면 아래 흐림이 없어짐
        scrollBy(5000f)
        assertEquals(1f, ink(bottom - 14), 0.02f)
        assertTrue(ink(top + 1) < 0.15f)
    }

    /** 내용이 다 보이면 흐림 없이 버튼까지 24 */
    @Test
    fun short_content_has_no_fade() = runSkikoComposeUiTest(SMALL_PHONE, Density(1f)) {
        setSheet(height = 100)
        val content = onNodeWithTag("first").getBoundsInRoot()
        assertEquals(24.dp, onNodeWithText("완료").getBoundsInRoot().top - content.bottom)
        assertEquals(1f, ink(content.top.value.toInt() + 1), 0.02f)
        assertEquals(1f, ink(content.bottom.value.toInt() - 1), 0.02f)
    }

    /** 가로로 든 폰은 버튼까지 함께 스크롤해 내용이 좁아지지 않음. 제목 바로 아래에서 뚝 잘리지도 않음 */
    @Test
    fun a_landscape_phone_scrolls_the_buttons_too() = runSkikoComposeUiTest(LANDSCAPE, Density(1f)) {
        setSheet()
        onNodeWithText("완료").assertIsNotDisplayed()
        val content = onNodeWithTag("first").getBoundsInRoot()
        assertTrue(content.bottom - content.top > 250.dp, "내용 자리 ${content.bottom - content.top}")
        onNode(hasScrollAction() and hasAnyChild(hasText("완료"))).performSemanticsAction(SemanticsActions.ScrollBy) {
            assertTrue(it(0f, 30f))
        }
        waitForIdle()
        val pixels = sheetPixels()
        val top = content.top.value.toInt()
        val middle = (content.top + content.bottom).value.toInt() / 2
        assertTrue(pixels[pixels.width / 2, top + 1].red > pixels[pixels.width / 2, middle].red + 0.5f)
        onNodeWithText("완료").performScrollTo().assertIsDisplayed()
    }

    /** 세로에서도 버튼이 자리를 다 차지하면 함께 스크롤해, 내용이 눌려 사라지지 않고 버튼에도 닿음 */
    @Test
    fun crowded_buttons_scroll_with_the_content() = runSkikoComposeUiTest(SMALL_PHONE, Density(1f)) {
        setSheet(extraButtons = 6)
        val content = onNodeWithTag("first").getBoundsInRoot()
        assertEquals(120.dp, content.bottom - content.top)
        onNodeWithText("완료").performScrollTo().assertIsDisplayed()
    }

    /** 키보드로 자리가 줄어도 긴 시트는 상태 표시줄 아래까지만 올라가고, 짧은 시트는 그대로 */
    @Test
    fun a_tall_sheet_stays_below_the_status_bar() = runSkikoComposeUiTest(SMALL_PHONE, Density(1f)) {
        var content by mutableStateOf(1200.dp)
        setContent {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.testTag("sheet").keepBelow(WindowInsets(top = 47.dp))) { Box(Modifier.fillMaxWidth().height(content)) }
            }
        }
        assertEquals(47.dp, onNodeWithTag("sheet").getBoundsInRoot().top)

        content = 100.dp
        waitForIdle()
        assertEquals(100.dp, onNodeWithTag("sheet").getBoundsInRoot().let { it.bottom - it.top })
    }

    private fun SkikoComposeUiTest.setSheet(height: Int = 1200, extraButtons: Int = 0) {
        val actions: @Composable DiarySheetScope.() -> Unit = {
            repeat(extraButtons) { DiarySheetButton("버튼 $it", {}) }
            DiarySheetButton("완료", {})
        }
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryBottomSheet(onDismiss = {}, title = "제목", actions = actions) {
                    Box(Modifier.fillMaxWidth().height(height.dp).background(Color.Black).testTag("first"))
                }
            }
        }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.scrollBy(pixels: Float) {
        onNode(hasScrollAction() and hasAnyChild(hasTestTag("first")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { assertTrue(it(0f, pixels)) }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.sheetPixels() = onNode(isRoot() and hasAnyDescendant(hasTestTag("first"))).captureToImage().toPixelMap()

    /** 가운데 세로줄에서 검정 내용이 보이는 정도. 1이면 그대로, 0이면 다 지워짐 */
    private fun SkikoComposeUiTest.ink(y: Int): Float {
        val pixels = sheetPixels()
        val sheet = pixels[pixels.width / 2, onNodeWithText("완료").getBoundsInRoot().bottom.value.toInt() + 8].red
        return 1f - pixels[pixels.width / 2, y].red / sheet
    }
}
