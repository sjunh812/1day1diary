package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.platform.LongWork

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetUpdaterTest {
    private val setup = MutableStateFlow(setup())
    private val diary = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    private val work = LongWork()
    private var drawn = 0

    private fun TestScope.updater(draw: suspend () -> Unit = { drawn++ }) =
        WidgetUpdater(setup, diary.onStart { emit(Unit) }, FakeHost(draw = draw), work, backgroundScope).also { it.shown("ko") }

    private class FakeHost(private val samples: suspend () -> Unit = {}, private val draw: suspend () -> Unit) : WidgetHost {
        override var missed = false

        override suspend fun refresh() {
            missed = true
            draw()
            missed = false
        }

        override suspend fun refreshSamples() = samples()
    }

    @Test
    fun changes_of_one_save_draw_once() = runTest {
        updater()
        advanceTimeBy(1_000)
        assertEquals(1, drawn)
        repeat(3) {
            diary.emit(Unit)
            advanceTimeBy(100)
        }
        assertEquals(1, drawn)
        advanceTimeBy(1_000)
        assertEquals(2, drawn)
    }

    /** 견본은 열 가지를 여러 크기로 그려 오래 걸림. 그동안 켠 앱 잠금이 기다리면 지난 일기가 보임 */
    @Test
    fun hiding_does_not_wait_for_the_samples() = runTest {
        val host = FakeHost(samples = { awaitCancellation() }) { drawn++ }
        val updater = WidgetUpdater(setup, diary.onStart { emit(Unit) }, host, work, backgroundScope).also { it.shown("ko") }
        advanceTimeBy(1_000)
        assertEquals(1, drawn)

        updater.hide()

        assertEquals(2, drawn)
    }

    /** 잠그기 전에 읽은 일기를 마저 쓰더라도 가린 내용이 마지막에 남아야 함 */
    @Test
    fun hiding_comes_after_the_drawing_in_progress() = runTest {
        val reading = CompletableDeferred<Unit>()
        val shown = mutableListOf<Boolean>()
        val updater = updater {
            val locked = setup.value.locked
            if (shown.isEmpty()) reading.await()
            shown += locked
        }
        advanceTimeBy(1_000)

        setup.value = setup(locked = true)
        val hiding = launch { updater.hide() }
        runCurrent()
        assertFalse(hiding.isCompleted)

        reading.complete(Unit)
        hiding.join()
        assertEquals(listOf(false, true), shown)
        advanceTimeBy(1_000)
        assertTrue(shown.drop(1).all { it })
        assertFalse(work.running.first())
    }

    /** 옛 앱의 잠금은 이전이 끝나기 전에 이음. 여기서 그리면 이전을 기다리다 서로 멈춤 */
    @Test
    fun nothing_is_drawn_before_the_app_is_shown() = runTest {
        WidgetUpdater(setup, diary, FakeHost { drawn++ }, work, backgroundScope).hide()

        assertEquals(0, drawn)
    }

    @Test
    fun a_new_language_draws_again_and_the_same_one_does_not() = runTest {
        val updater = updater()
        advanceTimeBy(1_000)
        updater.shown("ko")
        advanceTimeBy(1_000)
        assertEquals(1, drawn)
        updater.shown("en")
        advanceTimeBy(1_000)
        assertEquals(2, drawn)
    }

    @Test
    fun a_failure_does_not_stop_the_next_change() = runTest {
        updater {
            drawn++
            error("공간 부족")
        }
        advanceTimeBy(1_000)
        diary.emit(Unit)
        advanceTimeBy(1_000)
        assertEquals(2, drawn)
    }

    /** 일기를 읽지 못한 위젯은 앱을 열어달라고 함. 앱을 다시 열면 채워져야 함 */
    @Test
    fun opening_the_app_again_draws_what_failed() = runTest {
        var broken = true
        val updater = updater {
            drawn++
            if (broken) error("일기를 읽지 못함")
        }
        updater.opened()
        advanceTimeBy(1_000)
        assertEquals(1, drawn)

        updater.opened()
        advanceTimeBy(1_000)
        assertEquals(2, drawn)

        broken = false
        updater.opened()
        advanceTimeBy(1_000)
        assertEquals(3, drawn)

        updater.opened()
        advanceTimeBy(1_000)
        assertEquals(3, drawn)
    }

    /** 저장하고 바로 홈으로 나가도 다 그릴 때까지 시간을 받아 둠 */
    @Test
    fun the_time_is_held_from_the_change_until_it_is_drawn() = runTest {
        val drawing = CompletableDeferred<Unit>()
        updater { drawing.await() }
        runCurrent()
        assertTrue(work.running.first())

        advanceTimeBy(1_000)
        assertTrue(work.running.first())

        drawing.complete(Unit)
        runCurrent()
        assertFalse(work.running.first())
    }

    @Test
    fun changes_while_drawing_are_drawn_once_more() = runTest {
        val first = CompletableDeferred<Unit>()
        updater {
            drawn++
            first.await()
        }
        advanceTimeBy(1_000)
        repeat(3) {
            diary.emit(Unit)
            advanceTimeBy(1_000)
        }
        assertEquals(1, drawn)

        first.complete(Unit)
        advanceTimeBy(1_000)
        assertEquals(2, drawn)
        assertFalse(work.running.first())
    }
}
