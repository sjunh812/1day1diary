package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertSame
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class, ExperimentalFoundationApi::class)
class DiaryActionScrollTest {
    /** 가려진 높이는 바깥 스크롤만 뺌. 안쪽 칩 줄에도 주면 가로 스크롤이 버튼 높이만큼 어긋남 */
    @Test
    fun rows_inside_keep_the_usual_scroll_rule() = runComposeUiTest {
        lateinit var outside: BringIntoViewSpec
        lateinit var inside: BringIntoViewSpec
        setContent {
            outside = LocalBringIntoViewSpec.current
            DiaryTheme(darkTheme = false) {
                Column { DiaryActionScroll(bottom = {}) { inside = LocalBringIntoViewSpec.current } }
            }
        }
        waitForIdle()
        assertSame(outside, inside)
    }
}
