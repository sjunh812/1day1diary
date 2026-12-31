package org.sjhstudio.diary.core.widget

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 놓인 위젯이 함께 쓰는 한 벌
 * 읽기는 한 번에 하나. 먼저 시작한 읽기가 늦게 끝나 새 내용을 덮지 않음
 */
class SharedFrame<T : Any>(private val read: suspend () -> T?) {
    private var frame: T? = null
    private val reading = Mutex()

    /** 지금 것이 [usable]이면 다시 읽지 않음 */
    suspend fun get(usable: (T) -> Boolean): T? = reading.withLock {
        // 읽지 못해도 앞서 만든 것이 남지 않게 먼저 버림
        frame = frame?.takeIf(usable)
        frame ?: read().also { frame = it }
    }

    /** 내용이 바뀜. 잠금을 켠 뒤 가리지 않은 일기가 남지 않게 놓인 위젯이 없어도 버림 */
    suspend fun forget() = reading.withLock { frame = null }
}
