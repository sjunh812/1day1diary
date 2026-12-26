package org.sjhstudio.diary.feature.write

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 높이는 폭 320인 휴대폰, 갤럭시 S25, 픽셀을 가로로 들었을 때 */
class FoldsBarTest {
    @Test
    fun a_full_keyboard_on_a_low_screen_folds_the_bar() {
        assertTrue(foldsBar(height = 360.dp, top = 24.dp, keyboard = 200.dp))
        assertTrue(foldsBar(height = 387.dp, top = 24.dp, keyboard = 210.dp))
    }

    // 외장 키보드를 쓰면 화면에는 얇은 도구 막대만 남음
    @Test
    fun a_thin_bar_for_a_hardware_keyboard_keeps_the_bar() {
        assertFalse(foldsBar(height = 296.dp, top = 24.dp, keyboard = 64.dp))
        assertFalse(foldsBar(height = 360.dp, top = 24.dp, keyboard = 64.dp))
        assertFalse(foldsBar(height = 387.dp, top = 24.dp, keyboard = 64.dp))
    }

    @Test
    fun without_a_keyboard_the_bar_stays_however_low_the_screen_is() {
        assertFalse(foldsBar(height = 200.dp, top = 24.dp, keyboard = 0.dp))
    }

    @Test
    fun a_tall_screen_keeps_the_bar() {
        assertFalse(foldsBar(height = 780.dp, top = 24.dp, keyboard = 300.dp))
    }
}
