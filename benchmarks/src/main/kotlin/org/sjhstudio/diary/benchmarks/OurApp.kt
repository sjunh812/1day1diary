package org.sjhstudio.diary.benchmarks

import android.app.UiAutomation
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.TimeoutException
import java.util.regex.Pattern

/** 실기기에서 우리 앱만 누르고 치는 도우미. 다른 앱이 앞에 뜨면 멈춤 */
internal object OurApp {
    const val PACKAGE_NAME = "org.sjhstudio.diary"
    private const val TIMEOUT = 10_000L
    private const val POLL = 100L
    private const val EVENT_TIMEOUT = 1_000L

    @Volatile
    private var interrupted = false

    val automation: UiAutomation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    private val root: AccessibilityNodeInfo? get() = automation.rootInActiveWindow?.takeIf { it.packageName == PACKAGE_NAME }

    fun checkInFront() = check(root != null) { "다른 앱이 앞에 떠 멈춘다" }

    /** 치는 동안 다른 앱의 화면이 뜨면 다음 키부터 보내지 않음 */
    fun watch() {
        checkInFront()
        interrupted = false
        automation.setOnAccessibilityEventListener { event ->
            val opened = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            // 자판도 다른 앱의 창이라 앞에 있는 창까지 봄
            if (opened && event.packageName != PACKAGE_NAME && root == null) interrupted = true
        }
    }

    /**
     * 화면을 누르지 않고 단추에 직접 전달함
     * 좌표를 누르면 그 위에 뜬 다른 앱의 알림이 대신 눌림
     */
    fun press(label: Pattern) {
        val until = SystemClock.uptimeMillis() + TIMEOUT
        while (SystemClock.uptimeMillis() < until) {
            val button = root?.find { label.matches(it.text) || label.matches(it.contentDescription) }?.button()
            // 이미 고른 탭은 누를 수 없다고 나옴
            if (button != null && (button.isSelected || button.click())) return
            SystemClock.sleep(POLL)
        }
        error("$label 단추를 누르지 못했다")
    }

    fun key(code: Int, meta: Int = 0) {
        check(!interrupted) { "다른 앱이 앞에 떠 멈춘다" }
        val down = SystemClock.uptimeMillis()
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            val source = InputDevice.SOURCE_KEYBOARD
            automation.injectInputEvent(KeyEvent(down, now, action, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, source), true)
        }
    }

    fun editor(): AccessibilityNodeInfo = checkNotNull(root?.find { it.isEditable }) { "편집기를 찾지 못했다" }

    fun AccessibilityNodeInfo.bounds() = Rect().also(::getBoundsInScreen)

    /** 화면이 바뀌었다는 알림까지 기다림. 그 전에는 waitForIdle이 바로 끝남 */
    private fun AccessibilityNodeInfo.click(): Boolean {
        var clicked = false
        try {
            automation.executeAndWaitForEvent(
                { clicked = performAction(AccessibilityNodeInfo.ACTION_CLICK) },
                { it.packageName == PACKAGE_NAME },
                EVENT_TIMEOUT
            )
        } catch (_: TimeoutException) {
            // 눌러도 바뀌는 것이 없는 화면
        }
        return clicked
    }

    private fun AccessibilityNodeInfo.button() = generateSequence(this) { it.parent }.firstOrNull { it.isClickable || it.isSelected }

    private fun AccessibilityNodeInfo.find(wanted: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? =
        if (wanted(this)) this else (0 until childCount).firstNotNullOfOrNull { getChild(it)?.find(wanted) }

    private fun Pattern.matches(text: CharSequence?) = text != null && matcher(text).matches()
}
