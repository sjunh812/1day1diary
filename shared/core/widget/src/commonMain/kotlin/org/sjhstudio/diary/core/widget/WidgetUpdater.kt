package org.sjhstudio.diary.core.widget

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.LongWork

/** 홈 화면에 놓은 위젯 하나의 종류와 크기 */
data class PlacedWidget(val kind: WidgetKind, val size: WidgetSize)

fun interface PlacedWidgets {
    suspend fun read(): Set<PlacedWidget>
}

/** 운영체제의 위젯. 지금 내용으로 다시 그림 */
interface WidgetHost {
    /** 마지막에 지금 내용으로 다 그리지 못함 */
    val missed: Boolean

    suspend fun refresh()
}

/**
 * 일기, 모양, 앱 잠금, 언어가 바뀌면 위젯을 다시 그림
 * 실패해도 저장과 앱 화면에는 닿지 않고, 다음 변화나 앱을 다시 열 때 맞춰짐
 * 저장하자마자 홈으로 나가도 끝까지 그리게 변화를 받은 때부터 [work]로 시간을 받아 둠
 */
class WidgetUpdater(
    private val setup: Flow<WidgetSetup>,
    private val diaryChanges: Flow<Unit>,
    private val host: WidgetHost,
    private val work: LongWork,
    private val scope: CoroutineScope
) {
    private val language = MutableStateFlow<String?>(null)
    private val retries = MutableStateFlow(0)

    /** 앱 틀이 그려짐. 기록 이전 관문을 지난 뒤라 일기 DB를 열어도 됨. 화면 언어가 바뀌어도 부름 */
    fun shown(language: String) {
        if (this.language.compareAndSet(expect = null, update = language)) scope.launch { follow() } else this.language.value = language
    }

    /** 앱을 엶. 마지막에 그리지 못했으면 다시 그림 */
    fun opened() {
        if (host.missed) retries.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal suspend fun follow() {
        var locked = false
        combine(setup, diaryChanges, language.filterNotNull(), retries) { setup, _, _, _ -> setup.locked }
            .transformLatest { nowLocked ->
                work.holding {
                    if (locked || !nowLocked) delay(GATHER)
                    emit(nowLocked)
                }
            }
            // 그리는 동안 온 변화는 마지막 하나만 기다림
            .buffer(Channel.RENDEZVOUS)
            .collect { nowLocked ->
                locked = nowLocked
                work.holding { quietly { host.refresh() } }
            }
    }

    private companion object {
        /** 저장 한 번에 일기, 사진, 배지가 차례로 바뀌어 모아서 한 번만. 잠금을 켤 때는 바로 가림 */
        val GATHER = 300.milliseconds
    }
}
