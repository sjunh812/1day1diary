package org.sjhstudio.diary.core.widget

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    /** 위젯을 고르는 화면의 견본. 내 일기가 없어 놓인 위젯보다 급하지 않음 */
    suspend fun refreshSamples() = Unit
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
    private val turn = Mutex()

    /** 앱 틀이 그려짐. 기록 이전 관문을 지난 뒤라 일기 DB를 열어도 됨. 화면 언어가 바뀌어도 부름 */
    fun shown(language: String) {
        if (this.language.compareAndSet(expect = null, update = language)) scope.launch { follow() } else this.language.value = language
    }

    /** 앱을 엶. 마지막에 그리지 못했으면 다시 그림 */
    fun opened() {
        if (host.missed) retries.update { it + 1 }
    }

    /**
     * 앱 잠금을 저장하기 전에 일기를 가림([WidgetRepository.whileLocking])
     * 저장한 직후 앱이 꺼지면 잠금을 풀 때까지 다시 그릴 기회가 없어, 잠긴 앱의 일기가 위젯에 남음
     * 앱 틀이 그려지기 전(옛 앱의 잠금을 이을 때)에는 [follow]가 처음부터 가려서 그림
     */
    suspend fun hide() {
        if (language.value != null) draw()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal suspend fun follow() = coroutineScope {
        // 견본은 오래 걸려 다음 변화가 기다리지 않게 따로
        val drawn = Channel<Unit>(Channel.CONFLATED)
        launch { drawn.consumeEach { work.holding { quietly { host.refreshSamples() } } } }
        combine(setup, diaryChanges, language.filterNotNull(), retries) { _, _, _, _ -> }
            .transformLatest {
                work.holding {
                    delay(GATHER)
                    emit(it)
                }
            }
            // 그리는 동안 온 변화는 마지막 하나만 기다림
            .buffer(Channel.RENDEZVOUS)
            .collect {
                draw()
                drawn.send(Unit)
            }
    }

    /** 한 번에 하나씩 끝까지 그림. 잠그기 전에 읽은 일기를 [hide]가 가린 뒤에 다시 보이지 않음 */
    private suspend fun draw() = work.holding { turn.withLock { quietly { host.refresh() } } }

    private companion object {
        /** 저장 한 번에 일기, 사진, 배지가 차례로 바뀌어 모아서 한 번만 */
        val GATHER = 300.milliseconds
    }
}
