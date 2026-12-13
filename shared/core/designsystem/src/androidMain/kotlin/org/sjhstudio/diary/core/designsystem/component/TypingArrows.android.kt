package org.sjhstudio.diary.core.designsystem.component

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent

private val ARROWS = setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT
)

/**
 * 방향키가 있는 키보드는 방향 패드로도 잡혀, Compose 입력칸이 커서 대신 초점을 옮김
 * 입력칸이 보기 전에 글자 키보드의 방향키를 키보드 입력으로만 표시
 * 안드로이드 입력칸(TextView)과 같은 기준
 */
actual fun Modifier.typingArrows(): Modifier = onPreviewKeyEvent { event ->
    val key = event.nativeKeyEvent
    key.source = typingArrowSource(key.keyCode, key.source, key.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC)
    false
}

/** 글자 키보드에서 온 방향키면 키보드 출처만 남김. 리모컨·게임패드는 그대로 */
internal fun typingArrowSource(keyCode: Int, source: Int, alphabetic: Boolean): Int {
    val fromKeyboard = source and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD
    return if (alphabetic && fromKeyboard && keyCode in ARROWS) InputDevice.SOURCE_KEYBOARD else source
}
