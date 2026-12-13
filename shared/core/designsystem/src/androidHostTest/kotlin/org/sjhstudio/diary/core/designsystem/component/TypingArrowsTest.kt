package org.sjhstudio.diary.core.designsystem.component

import android.view.InputDevice
import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals

class TypingArrowsTest {
    private val keyboardWithArrows = InputDevice.SOURCE_KEYBOARD or InputDevice.SOURCE_DPAD

    @Test
    fun keyboardArrowsStayKeyboardInput() {
        for (arrow in listOf(
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN
        )) {
            assertEquals(InputDevice.SOURCE_KEYBOARD, typingArrowSource(arrow, keyboardWithArrows, alphabetic = true))
        }
    }

    /** TV 리모컨처럼 글자 키가 없는 방향 패드는 초점 옮기기 그대로 */
    @Test
    fun remoteWithoutLettersKeepsDpad() {
        assertEquals(keyboardWithArrows, typingArrowSource(KeyEvent.KEYCODE_DPAD_LEFT, keyboardWithArrows, alphabetic = false))
    }

    @Test
    fun gamepadKeepsItsSource() {
        val gamepad = InputDevice.SOURCE_DPAD or InputDevice.SOURCE_GAMEPAD
        assertEquals(gamepad, typingArrowSource(KeyEvent.KEYCODE_DPAD_LEFT, gamepad, alphabetic = true))
    }

    @Test
    fun otherKeysKeepTheirSource() {
        assertEquals(keyboardWithArrows, typingArrowSource(KeyEvent.KEYCODE_DPAD_CENTER, keyboardWithArrows, alphabetic = true))
        assertEquals(keyboardWithArrows, typingArrowSource(KeyEvent.KEYCODE_A, keyboardWithArrows, alphabetic = true))
    }
}
