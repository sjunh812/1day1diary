package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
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
        WidgetUpdater(setup, diary.onStart { emit(Unit) }, FakeHost(draw), work, backgroundScope).also { it.shown("ko") }

    private class FakeHost(private val draw: suspend () -> Unit) : WidgetHost {
        override var missed = false

        override suspend fun refresh() {
            missed = true
            draw()
            missed = false
        }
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

    @Test
    fun turning_the_lock_on_draws_at_once() = runTest {
        updater()
        advanceTimeBy(1_000)
        setup.value = setup(locked = true)
        runCurrent()
        assertEquals(2, drawn)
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
