package org.sjhstudio.diary.core.widget

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 놓인 위젯이 함께 쓰는 한 벌
 * 읽기는 한 번에 하나. 먼저 시작한 읽기가 늦게 끝나 새 내용을 덮지 않음
 */
class SharedFrame<T : Any>(private val read: suspend () -> T?) {
    private val frame = MutableStateFlow<T?>(null)
    private val reading = Mutex()
    val current: StateFlow<T?> = frame.asStateFlow()

    /** 지금 것이 [usable]이면 다시 읽지 않음 */
    suspend fun ensure(usable: (T) -> Boolean) = reading.withLock {
        if (frame.value?.let(usable) != true) replace()
    }

    suspend fun refresh() = reading.withLock { replace() }

    /** 읽지 못하면 앞서 만든 것도 버림. 잠금을 막 켰다면 가리지 않은 일기가 남음 */
    @Suppress("TooGenericExceptionCaught") // 무엇으로 실패하든 버림
    private suspend fun replace() {
        try {
            frame.value = read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            frame.value = null
            throw e
        }
    }
}
