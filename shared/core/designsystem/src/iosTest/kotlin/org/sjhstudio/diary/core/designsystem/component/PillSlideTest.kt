package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 기간 탭과 하단 탭이 함께 쓰는 고른 칸 표시: 누르기, 밀기, 취소 */
@OptIn(ExperimentalTestApi::class)
class PillSlideTest {
    @Test
    fun selected_step_stays_filled_as_the_handle_settles_from_either_side() {
        for (rtl in listOf(false, true)) {
            for (offset in listOf(-1f, 0f, 1f)) {
                assertTrue(stepFilled(100f, 100f + offset, 4f, rtl))
            }
            assertEquals(rtl, stepFilled(120f, 100f, 4f, rtl))
            assertEquals(!rtl, stepFilled(80f, 100f, 4f, rtl))
        }
    }

    private var selected by mutableIntStateOf(0)

    @Test
    fun size_slider_previews_while_dragging_and_saves_only_on_release() = runComposeUiTest {
        val saved = mutableListOf<Int>()
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryStepSlider(
                    labels = listOf("작게", "보통", "크게", "더 크게", "가장 크게"),
                    selected = selected,
                    onSelect = {
                        selected = it
                        saved.add(it)
                    },
                    preview = { BasicText("견본 $it") },
                    modifier = Modifier.width(320.dp).testTag(TABS)
                ) { _, _ -> }
            }
        }
        touch {
            down(centerLeft)
            moveTo(center)
            moveTo(centerRight)
        }
        onNodeWithText("견본 4").assertExists()
        assertTrue(saved.isEmpty())
        touch { up() }
        assertEquals(listOf(4), saved)
        touch { click(center) }
        assertEquals(listOf(4, 2), saved)
        touch { click(center) }
        assertEquals(listOf(4, 2), saved)
    }

    @Test
    fun segmented_tab_is_picked_by_tap() = runComposeUiTest {
        showSegments()
        for (cell in listOf(2, 3, 1, 0)) {
            touch { click(at(cell)) }
            assertEquals(cell, selected)
        }
    }

    @Test
    fun segmented_tab_is_picked_where_the_finger_leaves() = runComposeUiTest {
        showSegments()
        touch { drag(0, 3) }
        assertEquals(3, selected)
        touch { drag(3, 2) }
        assertEquals(2, selected)
    }

    @Test
    fun segmented_tab_follows_the_finger_right_to_left() = runComposeUiTest {
        showSegments(LayoutDirection.Rtl)
        touch { drag(3, 1) }
        assertEquals(2, selected)
    }

    /** 고른 칸을 잡고 있다가 놓으면 그대로, 잡은 채 밀면 옮겨 감 */
    @Test
    fun segmented_tab_can_be_held_before_sliding() = runComposeUiTest {
        showSegments()
        touch { longClick(at(0)) }
        assertEquals(0, selected)
        touch {
            down(at(0))
            advanceEventTime(700)
            repeat(20) { moveTo(at(0).copy(x = at(0).x + (at(2).x - at(0).x) * (it + 1) / 20), delayMillis = 16) }
            up()
        }
        assertEquals(2, selected)
    }

    /** 세로로 밀면 화면이 스크롤되고 고른 칸은 그대로 */
    @Test
    fun segmented_tab_stays_when_the_screen_scrolls() = runComposeUiTest {
        showSegments()
        touch { swipeUp(startY = centerY, endY = centerY - 300f) }
        assertEquals(0, selected)
    }

    @Test
    fun quick_tap_lights_the_pill_only_while_travelling() = runComposeUiTest {
        lateinit var slide: PillSlide
        val picks = mutableListOf<Int>()
        setContent {
            slide = rememberPillSlide(4, selected, 7.dp, { picks.add(it) }, reduceMotion = false)
            Box(Modifier.width(360.dp).height(64.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        mainClock.autoAdvance = false
        val bar = onNodeWithTag(TABS)
        val size = bar.fetchSemanticsNode().size.toSize()
        fun centerX() = slide.bounds(size, LayoutDirection.Ltr, density).center.x / size.width
        bar.performTouchInput { down(at(3)) }
        mainClock.advanceTimeBy(64)
        assertEquals(0f, slide.grow)
        assertEquals(0, selected)
        bar.performTouchInput { up() }
        // 새 탭 화면이 아직 준비되지 않은 동안에는 출발하지 않는다.
        mainClock.advanceTimeBy(160)
        assertEquals(listOf(3), picks)
        assertTrue(centerX() < 0.2f)
        assertEquals(0f, slide.glass)
        val width = slide.bounds(size, LayoutDirection.Ltr, density).width
        selected = picks.single()
        mainClock.advanceTimeBy(128)
        assertTrue(centerX() in 0.45f..0.75f)
        assertTrue(slide.glass > 0.8f)
        assertTrue(slide.bounds(size, LayoutDirection.Ltr, density).width > width)
        mainClock.advanceTimeBy(128)
        assertTrue(centerX() > 0.8f)
        assertTrue(slide.glass in 0.1f..0.95f)
        assertTrue(slide.lens < slide.glass)
        assertEquals(0f, slide.grow)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(3, selected)
        assertTrue(centerX() > 0.8f)
        assertEquals(0f, slide.glass)
        assertEquals(width, slide.bounds(size, LayoutDirection.Ltr, density).width, 0.01f)
    }

    @Test
    fun tapping_back_mid_slide_keeps_the_lens_until_the_new_tab_settles() = runComposeUiTest {
        lateinit var slide: PillSlide
        setContent {
            slide = rememberPillSlide(4, selected, 7.dp, { selected = it }, reduceMotion = false)
            Box(Modifier.width(360.dp).height(64.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        mainClock.autoAdvance = false
        val bar = onNodeWithTag(TABS)
        bar.performTouchInput { click(at(3)) }
        mainClock.advanceTimeBy(144)
        assertTrue(slide.glass > 0.8f)
        bar.performTouchInput { click(at(0)) }
        mainClock.advanceTimeBy(48)
        assertTrue(slide.glass > 0.8f)
        assertEquals(0f, slide.grow)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(0, slide.rest)
        assertEquals(0f, slide.glass)
    }

    @Test
    fun long_press_lifts_then_cancel_restores_the_previous_tab() = runComposeUiTest {
        lateinit var slide: PillSlide
        var visible by mutableStateOf(true)
        setContent {
            slide = rememberPillSlide(4, selected, 7.dp, { selected = it }, reduceMotion = false)
            if (visible) Box(Modifier.width(360.dp).height(64.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        mainClock.autoAdvance = false
        val bar = onNodeWithTag(TABS)
        bar.performTouchInput { down(at(2)) }
        mainClock.advanceTimeBy(350)
        assertTrue(slide.grow > 0.9f)
        bar.performTouchInput { moveTo(at(3)) }
        // 화면 전환으로 터치 영역이 사라지면 제스처도 함께 취소된다.
        visible = false
        mainClock.advanceTimeBy(650)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(0f, slide.grow)
        assertEquals(0, selected)
        assertEquals(0, slide.rest)
        val bounds = slide.bounds(androidx.compose.ui.geometry.Size(360f, 64f), LayoutDirection.Ltr, density)
        assertTrue(bounds.center.x < 90f)
    }

    /** 꾹 누른 채 프레임마다 움직여도 표시가 멈추지 않고 손가락을 따라옴 */
    @Test
    fun pill_keeps_up_while_the_finger_keeps_moving() = runComposeUiTest {
        lateinit var slide: PillSlide
        setContent {
            slide = rememberPillSlide(4, selected, 0.dp, { selected = it }, reduceMotion = false)
            Box(Modifier.width(360.dp).height(64.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        mainClock.autoAdvance = false
        val bar = onNodeWithTag(TABS)
        var finger = 0f
        bar.performTouchInput { down(at(0)) }
        repeat(40) {
            bar.performTouchInput {
                moveTo(at(0).copy(x = at(0).x + (at(3).x - at(0).x) * (it + 1) / 40), delayMillis = 16)
                finger = currentPosition()!!.x
            }
            mainClock.advanceTimeByFrame()
            val size = bar.fetchSemanticsNode().size.toSize()
            val behind = abs(finger - slide.bounds(size, LayoutDirection.Ltr, density).center.x) / (size.width / 4)
            assertTrue(behind < 0.4f, "${it + 1}번째 프레임에 칸의 ${behind}만큼 뒤처짐")
        }
        bar.performTouchInput { up() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(3, selected)
    }

    @Test
    fun rail_ends_follow_the_selected_tab_at_every_height() {
        val density = Density(2f)
        val gap = with(density) { 4.dp.toPx() }
        for (height in listOf(RailCell, 64.dp, 56.dp, 44.dp)) {
            val bar = with(density) { Size(72.dp.toPx(), height.toPx() * 4 + gap * 2) }
            val radius = RailCorner(4).toPx(bar, density)
            for (index in listOf(0, 3)) {
                val slide = PillSlide(4, index, 7.dp, 0.dp, vertical = true)
                val pill = slide.bounds(bar, LayoutDirection.Ltr, density)
                assertEquals(gap, pill.left)
                assertEquals(gap, bar.width - pill.right)
                assertEquals(gap, if (index == 0) pill.top else bar.height - pill.bottom)
                assertEquals(radius - gap, pill.size.minDimension / 2)
                if (height == RailCell) assertTrue(pill.height > pill.width)
            }
        }
    }

    /** 레일은 세로로 밀어 고름 */
    @Test
    fun rail_is_picked_where_the_finger_leaves() = runComposeUiTest {
        setContent {
            val slide = rememberPillSlide(4, selected, 0.dp, { selected = it }, reduceMotion = false, vertical = true)
            Box(Modifier.width(72.dp).height(264.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        fun TouchInjectionScope.row(cell: Int) = center.copy(y = height * (cell + 0.5f) / 4)
        touch { click(row(2)) }
        assertEquals(2, selected)
        touch { swipe(row(2), row(0), durationMillis = 400) }
        assertEquals(0, selected)
    }

    /** 칸 경계 가까이를 누르고 손가락이 조금 움직여도 처음 누른 칸을 고름 */
    @Test
    fun tap_near_the_edge_picks_the_cell_first_touched() {
        for (vertical in listOf(false, true)) {
            runComposeUiTest {
                setContent {
                    val slide = rememberPillSlide(4, selected, 0.dp, { selected = it }, reduceMotion = false, vertical = vertical)
                    Box(Modifier.width(264.dp).height(264.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
                }
                // 두 번째와 세 번째 칸의 경계는 한가운데
                fun TouchInjectionScope.off(px: Float) = if (vertical) center.copy(y = centerY + px) else center.copy(x = centerX + px)
                for ((from, cell) in listOf(-2f to 1, 2f to 2)) {
                    touch {
                        down(off(from))
                        moveTo(off(-from))
                        up()
                    }
                    assertEquals(cell, selected, "세로 $vertical")
                }
            }
        }
    }

    /** 동작 줄이기에서는 눌러도 떠오르지 않고 칸만 바뀜 */
    @Test
    fun pill_does_not_rise_with_reduced_motion() = runComposeUiTest {
        lateinit var slide: PillSlide
        setContent {
            slide = rememberPillSlide(4, selected, 7.dp, { selected = it }, reduceMotion = true)
            Box(Modifier.width(360.dp).height(64.dp).testTag(TABS).pressAndSlide(slide, rtl = false))
        }
        mainClock.autoAdvance = false
        onNodeWithTag(TABS).performTouchInput { click(at(1)) }
        mainClock.advanceTimeBy(128)
        assertEquals(1, slide.rest)
        assertEquals(0f, slide.glass)
        mainClock.autoAdvance = true
        touch { down(at(2)) }
        assertEquals(0f, slide.grow)
        touch { up() }
        assertEquals(2, selected)
    }

    /** 폴더블을 접는 순간처럼 바가 잠깐 0으로 재져도 꺼지지 않음 */
    @Test
    fun pill_survives_a_bar_squeezed_to_nothing() = runComposeUiTest {
        var width by mutableStateOf(360.dp)
        setContent {
            val slide = rememberPillSlide(4, 1, 0.dp, {}, reduceMotion = true, overhang = 6.dp)
            Box(Modifier.width(width).height(if (width > 0.dp) 64.dp else 0.dp)) { Box(Modifier.placeOnPill(slide).testTag(PILL)) }
        }
        for (next in listOf(0.dp, 10.dp, 360.dp)) {
            width = next
            waitForIdle()
        }
        onNodeWithTag(PILL).assertHeightIsEqualTo(56.dp)
    }

    private fun ComposeUiTest.showSegments(direction: LayoutDirection = LayoutDirection.Ltr) = setContent {
        DiaryTheme(darkTheme = false) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DiarySegmentedTabs(listOf("주", "월", "년", "전체"), selected, { selected = it }, Modifier.width(360.dp).testTag(TABS))
                    Box(Modifier.height(3000.dp))
                }
            }
        }
    }

    private fun ComposeUiTest.touch(block: TouchInjectionScope.() -> Unit) {
        onNodeWithTag(TABS).performTouchInput(block)
        waitForIdle()
    }

    private fun TouchInjectionScope.at(cell: Int) = center.copy(x = width * (cell + 0.5f) / 4)

    private fun TouchInjectionScope.drag(from: Int, to: Int) = swipe(at(from), at(to), durationMillis = 400)
}

private const val TABS = "tabs"
private const val PILL = "pill"
