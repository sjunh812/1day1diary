package org.sjhstudio.diary.benchmarks

import android.os.Build
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMacrobenchmarkApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 홈 목록을 빠르게 넘기며 프레임 시간 측정
 * 일기가 쌓인 기기에서 돎. 1.7.4에 견본을 넣고 이전한 뒤 이 빌드를 덮어 설치(test-report "스크롤 성능")
 * Android 14부터는 컴파일을 지우고 Baseline Profile만 쓴 상태로 잼(새로 깐 사용자와 같음)
 * Android 13 이하는 컴파일 초기화가 앱을 지우고 다시 깔아 일기가 사라짐.
 * 그래서 컴파일은 그대로 두고 재기 전에 `cmd package compile -f -m speed-profile`로 맞춤
 */
@OptIn(ExperimentalMacrobenchmarkApi::class)
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun homeList() = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation(),
        iterations = ITERATIONS,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            check(device.wait(Until.hasObject(By.text(CALENDAR_TAB)), TIMEOUT)) { "탭이 뜨지 않았다" }
        }
    ) {
        device.scrollHomeList(FLINGS, TIMEOUT)
    }

    private fun compilation(): CompilationMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        CompilationMode.Partial(BaselineProfileMode.Require)
    } else {
        CompilationMode.Ignore()
    }

    private companion object {
        const val PACKAGE_NAME = "org.sjhstudio.diary"
        const val TIMEOUT = 10_000L
        const val ITERATIONS = 5
        const val FLINGS = 8

        val CALENDAR_TAB: Pattern = Pattern.compile("달력|Calendar|カレンダー")
    }
}

private const val MARGIN_DIVISOR = 5
private const val SWIPE_STEPS = 20

internal fun UiDevice.scrollHomeList(flings: Int, timeout: Long) {
    // 태블릿은 오른쪽 상세 칸도 스크롤되어 가장 긴 칸을 목록으로 봄
    val bounds = checkNotNull(wait(Until.findObjects(By.scrollable(true)), timeout)?.maxByOrNull { it.visibleBounds.height() }) {
        "목록을 찾지 못했다"
    }.visibleBounds
    // 아래 탭을 피하고, Compose에서 오지 않는 스크롤 이벤트를 매번 기다리지 않도록 좌표로 넘김
    val margin = bounds.height() / MARGIN_DIVISOR
    val x = bounds.centerX()
    val top = bounds.top + margin
    val bottom = bounds.bottom - margin
    repeat(flings) { check(swipe(x, bottom, x, top, SWIPE_STEPS)) }
    repeat(flings) { check(swipe(x, top, x, bottom, SWIPE_STEPS)) }
    waitForIdle()
}
