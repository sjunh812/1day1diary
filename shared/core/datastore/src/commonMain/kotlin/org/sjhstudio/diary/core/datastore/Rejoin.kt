package org.sjhstudio.diary.core.datastore

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

/**
 * 첫 값 전에 실패하면 [fallback]을 내고, 그 뒤의 실패는 보던 값을 둔 채 잠시 뒤 다시 붙음
 * 앱 틀·알림·잠금이 함께 보는 값이라 화면마다 [다시 시도]를 두지 않음. 한 번 실패로 멈추면 그 뒤 바뀐 값이 반영되지 않음
 */
fun <T> Flow<T>.rejoiningOr(fallback: T): Flow<T> = flow {
    var told = false
    emitAll(
        onEach { told = true }.retryWhen { cause, _ ->
            (cause is Exception).also { retry ->
                if (retry) {
                    if (!told) emit(fallback)
                    told = true
                    delay(REJOIN_AFTER)
                }
            }
        }
    )
}

/** 읽기에 실패한 뒤 다시 붙기까지 */
val REJOIN_AFTER = 5.seconds
