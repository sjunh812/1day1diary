package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class KeyboardLiftTest {
    private val scroll = ScrollState(0)
    private var room by mutableStateOf(ROOM)

    @Test
    fun the_field_rises_with_the_keyboard() = field {
        for (step in 1..10) assertTrue(shrink(step) <= room + 1.dp, "$step")
        waitForIdle()
        assertTrue(scroll.value > 0)
    }

    @Test
    fun it_ends_where_the_scroll_alone_would() {
        var ends = listOf<Int>()
        for (lift in listOf(false, true)) {
            room = ROOM
            field(lift) {
                for (step in 1..10) shrink(step)
                mainClock.autoAdvance = true
                waitForIdle()
                ends = ends + scroll.value
                runOnIdle { scroll.dispatchRawDelta(-scroll.value.toFloat()) }
            }
        }
        assertTrue(ends.first() > 0)
        assertEquals(ends.first(), ends.last())
    }

    // 애니메이션을 끄면 스크롤 칸이 다음 프레임에 가려진 만큼 한 번에 옮김
    @Test
    fun it_moves_only_once_without_animations() {
        var ends = listOf<Int>()
        for (lift in listOf(false, true)) {
            room = ROOM
            field(lift, motion = 0f) {
                shrink(10)
                mainClock.autoAdvance = true
                waitForIdle()
                ends = ends + scroll.value
                runOnIdle { scroll.dispatchRawDelta(-scroll.value.toFloat()) }
            }
        }
        assertTrue(ends.first() > 0)
        assertEquals(ends.first(), ends.last())
    }

    @Test
    fun without_focus_it_stays() = field(focused = false) {
        for (step in 1..10) shrink(step)
        waitForIdle()
        assertEquals(0, scroll.value)
    }

    @Test
    fun a_field_in_sight_stays() = field {
        shrink(2)
        waitForIdle()
        assertEquals(0, scroll.value)
    }

    /** 키보드로 칸을 [step]만큼 줄여 한 프레임만 그린 뒤 입력칸의 아래 끝 */
    private fun ComposeUiTest.shrink(step: Int): Dp {
        mainClock.autoAdvance = false
        room = ROOM - STEP * step
        mainClock.advanceTimeByFrame()
        return onNodeWithTag(FIELD).getUnclippedBoundsInRoot().bottom
    }

    private fun field(lift: Boolean = true, focused: Boolean = true, motion: Float = 1f, block: ComposeUiTest.() -> Unit) =
        runComposeUiTest(
            effectContext = object : MotionDurationScale {
                override val scaleFactor = motion
            }
        ) {
            setContent {
                val keyboard = remember { WindowInsets(bottom = 1.dp) }
                val rise = if (lift) Modifier.liftAboveKeyboard(scroll, keyboard) else Modifier
                Column(Modifier.fillMaxWidth().height(room).then(rise).verticalScroll(scroll)) {
                    Spacer(Modifier.height(200.dp))
                    BasicTextField(rememberTextFieldState("a"), Modifier.testTag(FIELD))
                    Spacer(Modifier.height(400.dp))
                }
            }
            if (focused) onNodeWithTag(FIELD).performSemanticsAction(SemanticsActions.RequestFocus)
            waitForIdle()
            assertEquals(0, scroll.value)
            block()
        }

    private companion object {
        const val FIELD = "field"
        val ROOM = 300.dp
        val STEP = 20.dp
    }
}
