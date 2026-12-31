package org.sjhstudio.diary.core.datastore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

class RejoinTest {
    /** 첫 값 전에 실패하면 기본값을 내고, 다시 붙은 뒤 읽은 값을 냄 */
    @Test
    fun a_failure_before_the_first_value_falls_back_then_rejoins() = runTest {
        var calls = 0
        val source =
            flow {
                calls++
                if (calls == 1) error("첫 읽기 실패")
                emit(calls)
            }

        assertEquals(listOf(0, 2), source.rejoiningOr(0).take(2).toList())
    }

    /** 첫 값 뒤의 실패는 기본값 없이 보던 값을 두고 다시 붙음 */
    @Test
    fun a_failure_after_the_first_value_keeps_the_value_and_rejoins() = runTest {
        var calls = 0
        val source =
            flow {
                calls++
                emit(calls)
                if (calls == 1) error("중간에 실패")
            }

        assertEquals(listOf(1, 2), source.rejoiningOr(0).take(2).toList())
    }

    /** 계속 실패해도 기본값은 한 번만 */
    @Test
    fun the_fallback_comes_out_once_while_failures_go_on() = runTest {
        var calls = 0
        val source =
            flow {
                calls++
                if (calls < 4) error("읽기 실패")
                emit(calls)
            }

        assertEquals(listOf(0, 4), source.rejoiningOr(0).take(2).toList())
    }
}
