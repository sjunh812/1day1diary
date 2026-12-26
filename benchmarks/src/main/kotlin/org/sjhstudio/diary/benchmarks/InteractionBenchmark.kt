package org.sjhstudio.diary.benchmarks

import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 탭 옮기기, 달 넘기기, 일기 열고 닫기, 글자 치기의 프레임 시간 측정
 * 일기가 쌓인 기기에서 돎. 쓰던 글은 그대로 두고 새 글에서만 침
 * Android 14 이상에서 돎. 그 아래는 컴파일 초기화가 앱을 다시 깔아 일기가 지워짐
 */
@RunWith(AndroidJUnit4::class)
class InteractionBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun tabs() = measure {
        for (tab in listOf(CALENDAR, INSIGHT, SETTINGS, HOME)) {
            OurApp.press(tab)
            device.waitForIdle()
        }
    }

    /** 옆 달로 네 번 넘겼다가 돌아옴 */
    @Test
    fun months() = measure(setup = {
        OurApp.press(CALENDAR)
        // 첫 화면 다음 프레임에 양옆 달이 붙음
        device.waitForIdle()
    }) {
        val y = device.displayHeight * 2 / 5
        val left = device.displayWidth / EDGE_DIVISOR
        val right = device.displayWidth - left
        for ((from, to) in listOf(left to right, right to left)) {
            repeat(MONTHS) {
                OurApp.checkInFront()
                check(device.swipe(from, y, to, y, MONTH_SWIPE_STEPS))
                device.waitForIdle()
            }
        }
    }

    @Test
    fun openEntry() = measure {
        // 줄의 글은 읽지 않고 화면 가운데 줄의 자리만 누름
        OurApp.checkInFront()
        device.click(device.displayWidth / 2, device.displayHeight / 2)
        check(device.wait(Until.hasObject(By.desc(DETAIL_EDIT)), TIMEOUT)) { "상세가 열리지 않았다" }
        device.waitForIdle()
        device.pressBack()
        check(device.wait(Until.hasObject(By.text(CALENDAR)), TIMEOUT)) { "홈으로 돌아오지 않았다" }
        device.waitForIdle()
    }

    @Test
    fun typeShort() = editing("a", KeyEvent.KEYCODE_B)

    @Test
    fun typeLongText() = editing(List(LONG_LINES) { "a long plain line number $it for typing" }.joinToString("\n"), KeyEvent.KEYCODE_B)

    @Test
    fun typeLongChecklist() = editing(List(LONG_LINES) { "☐ item number $it" }.joinToString("\n"), KeyEvent.KEYCODE_B)

    /** 글 끝에서 시작해 한 줄씩 위로 넓혀 고름 */
    @Test
    fun selectLongChecklist() = editing(
        List(LONG_LINES) {
            "☐ item number $it"
        }.plus("☐ ${TestDraft.MARK}").joinToString("\n"),
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.META_SHIFT_ON
    )

    /** 중단된 시험이 남긴 글만 비움 */
    @Test
    fun removeLeftTestDraft() = TestDraft.remove()

    private fun editing(body: String, key: Int, meta: Int = 0) {
        try {
            measure(setup = { TestDraft.open().text = body }) {
                OurApp.watch()
                // 친 글자가 시험 글 표시가 됨
                repeat(TestDraft.MARK.length) {
                    OurApp.key(key, meta)
                    SystemClock.sleep(KEY_GAP)
                }
                device.waitForIdle()
            }
        } finally {
            TestDraft.close()
        }
    }

    private fun measure(setup: MacrobenchmarkScope.() -> Unit = {}, block: MacrobenchmarkScope.() -> Unit) = rule.measureRepeated(
        packageName = OurApp.PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = ITERATIONS,
        setupBlock = {
            TestDraft.close()
            pressHome()
            startActivityAndWait()
            check(device.wait(Until.hasObject(By.text(CALENDAR)), TIMEOUT)) { "탭이 뜨지 않았다" }
            OurApp.press(HOME)
            device.waitForIdle()
            setup()
            device.waitForIdle()
        },
        measureBlock = block
    )

    private companion object {
        const val TIMEOUT = 10_000L
        const val ITERATIONS = 5
        const val LONG_LINES = 60
        const val KEY_GAP = 80L
        const val EDGE_DIVISOR = 6
        const val MONTHS = 4
        const val MONTH_SWIPE_STEPS = 10

        val HOME: Pattern = Pattern.compile("홈|Home|ホーム")
        val CALENDAR: Pattern = Pattern.compile("달력|Calendar|カレンダー")
        val INSIGHT: Pattern = Pattern.compile("돌아보기|Insights|ふりかえり")
        val SETTINGS: Pattern = Pattern.compile("설정|Settings|設定")
        val DETAIL_EDIT: Pattern = Pattern.compile("수정하기|Edit|編集")
    }
}
