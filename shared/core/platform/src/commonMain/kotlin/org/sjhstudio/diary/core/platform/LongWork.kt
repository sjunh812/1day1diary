package org.sjhstudio.diary.core.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * 앱을 나가도 끝까지 이어야 하는 일(백업, 복원, 파일 만들기·가져오기, 일기 내보내기)
 * 도는 동안 iOS가 시스템에 시간을 받아 둠(BackgroundTime). Android는 프로세스가 살아 있는 동안 이어짐
 */
class LongWork {
    private val count = MutableStateFlow(0)

    /** 하나라도 돌면 true */
    val running: Flow<Boolean> = count.map { it > 0 }.distinctUntilChanged()

    suspend fun <T> holding(block: suspend () -> T): T {
        begin()
        return try {
            block()
        } finally {
            end()
        }
    }

    /** [holding]으로 감쌀 수 없는 곳(잠금과 함께 쥐는 백업 관문)이 짝으로 부름 */
    fun begin() = count.update { it + 1 }

    fun end() = count.update { it - 1 }
}
