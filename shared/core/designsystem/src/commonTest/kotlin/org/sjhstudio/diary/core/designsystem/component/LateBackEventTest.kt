package org.sjhstudio.diary.core.designsystem.component

import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import kotlin.test.Test

/** 팝업 메뉴가 닫힌 직후 도착한 뒤로 가기 신호에 앱이 종료되지 않아야 함 */
class LateBackEventTest {
    private val dispatcher = NavigationEventDispatcher()
    private val back = DirectNavigationEventInput()

    @Test
    fun a_back_gesture_after_the_input_is_removed_is_ignored() {
        dispatcher.addInput(back)
        dispatcher.removeInput(back)

        sendBack()
    }

    @Test
    fun a_back_gesture_after_the_menu_is_disposed_is_ignored() {
        dispatcher.addInput(back)
        dispatcher.dispose()

        sendBack()
    }

    private fun sendBack() {
        back.backStarted(NavigationEvent())
        back.backProgressed(NavigationEvent())
        back.backCancelled()
        back.backCompleted()
    }
}
