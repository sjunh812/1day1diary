package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** 안드로이드 위젯 네 가지가 함께 쓰는 내용 */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedFrameTest {
    @Test
    fun widgets_starting_together_read_once() = runTest {
        var reads = 0
        val gate = CompletableDeferred<Unit>()
        val frame = SharedFrame {
            gate.await()
            "일기 ${++reads}"
        }
        val shown = List(4) { async { frame.get { true } } }
        runCurrent()

        gate.complete(Unit)

        assertEquals(List(4) { "일기 1" }, shown.awaitAll())
    }

    /** 위젯을 모두 치운 사이 잠금을 켜고 다시 놓음 */
    @Test
    fun a_change_while_nothing_is_placed_is_read_again() = runTest {
        var diary = "가리지 않은 일기"
        val frame = SharedFrame { diary }
        frame.get { true }

        diary = "가린 내용"
        frame.forget()

        assertEquals("가린 내용", frame.get { true })
    }

    /** 앱 잠금을 켠 뒤 읽지 못해도 가리지 않은 일기가 남지 않음 */
    @Test
    fun a_failed_read_drops_what_was_shown() = runTest {
        var failing = false
        val frame = SharedFrame { if (failing) error("공간 부족") else "지난 일기" }
        frame.get { true }

        failing = true
        assertFailsWith<IllegalStateException> { frame.get { false } }
        failing = false

        assertEquals("지난 일기", frame.get { error("버린 것을 다시 봄") })
    }

    @Test
    fun a_slow_earlier_read_does_not_cover_the_newer_one() = runTest {
        val gates = List(2) { CompletableDeferred<String>() }
        var reads = 0
        val frame = SharedFrame { gates[reads++].await() }
        launch { frame.get { true } }
        launch {
            frame.forget()
            frame.get { true }
        }
        runCurrent()

        gates[1].complete("가린 내용")
        runCurrent()
        gates[0].complete("옛 내용")
        advanceUntilIdle()

        assertEquals("가린 내용", frame.get { true })
    }

    @Test
    fun a_frame_of_another_day_is_read_again() = runTest {
        var day = 1
        val frame = SharedFrame { day }
        frame.get { it == day }
        day = 2

        assertEquals(2, frame.get { it == day })
    }
}
