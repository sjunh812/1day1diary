package org.sjhstudio.diary.core.database

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineExceptionHandler

// DB를 못 열어도 Room 안쪽 작업의 예외가 앱을 끄지 않고 보고에 남아야 함
class RoomQueryContextTest {
    @Test
    fun room_work_failure_is_reported() {
        val reported = mutableListOf<Throwable>()
        val failure = IllegalStateException("db")

        roomQueryContext { reported += it }[CoroutineExceptionHandler]!!.handleException(roomQueryContext {}, failure)

        assertEquals(listOf<Throwable>(failure), reported)
    }
}
