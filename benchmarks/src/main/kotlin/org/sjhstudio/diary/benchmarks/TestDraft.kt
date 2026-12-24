package org.sjhstudio.diary.benchmarks

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** 쓰던 글은 그대로 두고 새 글에만 치는 시험 글. [MARK]가 든 글만 비움 */
internal object TestDraft {
    /** 시험 글임을 알리는 글자 */
    val MARK = "b".repeat(40)

    private const val TIMEOUT = 10_000L
    private const val SHEET_TIMEOUT = 2_000L
    private val WRITE: Pattern = Pattern.compile("일기 쓰기|New entry|日記を書く")
    private val RESUME: Pattern = Pattern.compile("이어 쓰기|Keep writing|続きを書く")
    private val NEW_ENTRY: Pattern = Pattern.compile("새로 쓰기|New entry|新しく書く")
    private val CLOSE: Pattern = Pattern.compile("닫기|Close|閉じる")
    private val CALENDAR: Pattern = Pattern.compile("달력|Calendar|カレンダー")
    private val MARKED: Pattern = Pattern.compile(".*$MARK.*", Pattern.DOTALL)
    private val editor = By.pkg(OurApp.PACKAGE_NAME).clazz("android.widget.EditText")
    private val device get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var open = false

    fun open(): UiObject2 {
        OurApp.press(WRITE)
        // 새로 쓰기는 저장 자리를 따로 만들어 쓰던 글이 그대로 남음
        if (device.wait(Until.hasObject(By.text(NEW_ENTRY)), SHEET_TIMEOUT)) OurApp.press(NEW_ENTRY)
        check(device.wait(Until.gone(By.text(RESUME)), TIMEOUT)) { "이어쓰기 시트가 닫히지 않았다" }
        val field = checkNotNull(device.wait(Until.findObject(editor), TIMEOUT)) { "편집기를 찾지 못했다" }
        check(field.text.isNullOrEmpty()) { "빈 본문이 아니라 멈춘다" }
        open = true
        return field
    }

    /** 연 시험 글을 비우고 닫아 임시 저장본을 남기지 않음 */
    fun close() {
        if (open) remove()
    }

    fun remove() {
        val field = device.wait(Until.findObject(editor), SHEET_TIMEOUT) ?: reopen()
        check(MARK in field.text.orEmpty()) { "시험 글이 아니라 비우지 않는다" }
        field.text = ""
        device.waitForIdle()
        OurApp.press(CLOSE)
        check(device.wait(Until.hasObject(By.text(CALENDAR)), TIMEOUT)) { "쓰기 화면이 닫히지 않았다" }
        open = false
    }

    /** 측정이 끝나면 앱이 꺼져 있어 이어 쓰기로 다시 들어감. 시험 글이 아니면 손대지 않음 */
    private fun reopen(): UiObject2 {
        device.executeShellCommand("am start -W ${OurApp.PACKAGE_NAME}/.SplashActivity")
        OurApp.press(WRITE)
        checkNotNull(device.wait(Until.findObject(By.text(RESUME)), TIMEOUT)) { "이어 쓸 글이 없다" }
        check(device.hasObject(By.text(MARKED))) { "가장 최근 글이 시험 글이 아니라 멈춘다" }
        OurApp.press(RESUME)
        return checkNotNull(device.wait(Until.findObject(editor), TIMEOUT)) { "비울 편집기를 찾지 못했다" }
    }
}
