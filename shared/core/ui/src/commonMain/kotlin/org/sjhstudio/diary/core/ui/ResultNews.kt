package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 화면을 떠나도 이어지는 일의 결과 소식
 * 결과 화면에서 못 봤으면 [ResultNotice]가 앱 틀에서 한 번 알림
 */
class ResultNews<T : Any> {
    /** 같은 결과가 잇달아 나와도 새 소식이라 값이 아니라 도착마다 가름 */
    class Arrival<T>(val result: T)

    private val _arrival = MutableStateFlow<Arrival<T>?>(null)

    /** 아직 보거나 알리지 않은 결과 */
    val arrival: StateFlow<Arrival<T>?> = _arrival.asStateFlow()

    /** 마지막 결과를 결과 화면에서 봄. 알림만 받은 결과는 아직 보지 않은 것 */
    var seen = false
        private set

    /** 새 일을 시작해 앞선 결과가 의미 없어짐 */
    fun clear() {
        _arrival.value = null
        seen = false
    }

    fun arrive(result: T) {
        seen = false
        _arrival.value = Arrival(result)
    }

    /** 결과 화면에서 [latest]까지 봄 */
    fun see(latest: Arrival<T>? = _arrival.value) {
        seen = true
        latest?.let(::told)
    }

    /** [latest]를 알림. 그사이 온 새 소식은 남김 */
    internal fun told(latest: Arrival<T>) {
        _arrival.compareAndSet(latest, null)
    }
}

/**
 * 결과마다 한 번만 알림
 * 결과 화면이 앞에 있으면 본 것으로 두고 [seen]을, 아니면 [quiet]가 풀린 뒤 [tell]을 부름
 */
@Composable
fun <T : Any> ResultNotice(news: ResultNews<T>, onResultScreen: Boolean, quiet: Boolean, seen: (T) -> Unit = {}, tell: (T) -> Unit) {
    val arrival by news.arrival.collectAsStateWithLifecycle()
    val latestSeen by rememberUpdatedState(seen)
    val latestTell by rememberUpdatedState(tell)
    LaunchedEffect(news, arrival, onResultScreen, quiet) {
        val latest = arrival
        when {
            onResultScreen -> {
                news.see(latest)
                latest?.let { latestSeen(it.result) }
            }

            latest != null && !quiet -> {
                news.told(latest)
                latestTell(latest.result)
            }
        }
    }
}
