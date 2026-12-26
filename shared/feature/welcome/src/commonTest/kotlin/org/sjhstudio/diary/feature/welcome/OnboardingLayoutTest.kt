package org.sjhstudio.diary.feature.welcome

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingLayoutTest {
    @Test
    fun phone_and_wide_layouts_match_the_design() {
        // 건너뛰기 줄과 페이지 점 사이에서 위아래 여백을 뺀 높이
        val phone = onboardingLayout(592.dp, 30.dp, 22.dp)
        val wide = onboardingLayout(468.dp, 30.dp, 22.dp)
        assertEquals(OnboardingLayout(127.dp, 208.dp, 24.dp), phone)
        assertEquals(OnboardingLayout(65.dp, 208.dp, 24.dp), wide)
    }

    @Test
    fun shorter_windows_close_the_gap_before_shrinking_the_art() {
        assertEquals(OnboardingLayout(4.dp, 208.dp, 20.dp), onboardingLayout(364.dp, 30.dp, 22.dp))
        assertEquals(OnboardingLayout(4.dp, 168.dp, 16.dp), onboardingLayout(320.dp, 30.dp, 22.dp))
    }

    @Test
    fun large_text_keeps_the_top_visible_and_leaves_overflow_to_scrolling() {
        val compact = onboardingLayout(240.dp, 60.dp, 44.dp)
        assertEquals(OnboardingLayout(4.dp, 104.dp, 16.dp), compact)
        for (height in 240..960) {
            val layout = onboardingLayout(height.dp, 60.dp, 44.dp)
            assertTrue(layout.top >= 4.dp)
            assertTrue(layout.gap in 16.dp..24.dp)
            assertTrue(layout.artHeight in 104.dp..208.dp)
        }
    }
}
