package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryTimeWheelTest {
    /** 휠이 도는 중에 [완료]를 눌러도 가운데 보이는 값이 저장되게, 손을 떼기 전에도 값을 알림 */
    @Test
    fun the_value_follows_the_wheel_before_it_stops() = runComposeUiTest {
        var minute = -1
        setContent {
            DiaryTheme(darkTheme = false) { DiaryTimeWheel(minuteOfDay = 10 * 60, onChange = { minute = it }, is24Hour = true) }
        }
        waitForIdle()
        assertEquals(10 * 60, minute)

        // 첫 열이 시. 끌기로 인정되는 거리를 더해 두 칸 위로
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))[0].performTouchInput {
            down(center)
            moveBy(Offset(0f, -viewConfiguration.touchSlop))
            moveBy(Offset(0f, -80.dp.toPx()))
        }
        waitForIdle()

        assertEquals(12 * 60, minute)
    }
}
