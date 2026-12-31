package org.sjhstudio.diary.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.model.WidgetLink
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.widget.WidgetEntries

/** 앱 밖에서 들어온 요청 */
sealed interface LaunchRequest {
    /** "한 줄만 남겨 보세요" 알림 */
    data object Write : LaunchRequest

    /** 홈 화면 위젯. [day]는 누른 날 */
    data class Widget(val target: WidgetTarget, val day: LocalDate) : LaunchRequest
}

/**
 * 앱 밖에서 들어온 길
 * 플랫폼 쪽이 요청을 남기고, 앱 틀이 그려질 때 가져감
 * 앱 틀은 잠금과 기록 이전 관문을 지난 뒤에만 그려져 잠금을 풀어야 요청한 화면이 열림
 */
class AppLaunch(private val telemetry: Telemetry? = null, private val today: Today = Today()) {
    private val requested = MutableStateFlow<LaunchRequest?>(null)
    val request: StateFlow<LaunchRequest?> = requested.asStateFlow()

    /** 쓰기 알림을 누름 */
    fun requestWrite() {
        requested.value = LaunchRequest.Write
    }

    /** 위젯을 누름. 위젯 주소가 아니면 false */
    fun requestWidget(uri: String): Boolean {
        val link = WidgetLink.parse(uri) ?: return false
        // 누른 기분과 일기는 보내지 않음
        telemetry?.log(AnalyticsEvents.WIDGET_OPENED, mapOf("widget" to link.kind.id, "size" to link.size.id))
        requested.value = LaunchRequest.Widget(link.target, today.read())
        return true
    }

    /** 처리하는 사이 새 요청이 왔으면 그대로 둠 */
    internal fun handled(request: LaunchRequest) {
        requested.compareAndSet(request, null)
    }
}

/** 들어온 요청대로 화면 열기. 보던 화면을 떠나기 직전에 [onLeave] */
@Composable
internal fun OpenRequestedScreens(launch: AppLaunch, entries: WidgetEntries, nav: TabNavigation, onLeave: () -> Unit = {}) {
    val request by launch.request.collectAsStateWithLifecycle()
    val leave by rememberUpdatedState(onLeave)
    LaunchedEffect(request) {
        val asked = request ?: return@LaunchedEffect
        val open = screenFor(asked, entries, nav)
        launch.handled(asked)
        if (open == null) return@LaunchedEffect
        leave()
        open()
    }
}

/**
 * 쓰는 중이면 무엇을 눌렀든 쓰던 화면으로 돌아감. 앱만 열면 되면 null
 * 일기를 찾는 사이 쓰기를 열 수 있어 쓰는 중인지는 다 찾은 뒤에 봄
 */
private suspend fun screenFor(request: LaunchRequest, entries: WidgetEntries, nav: TabNavigation): (() -> Unit)? {
    val open = requestedScreen(request, entries, nav)
    if (!nav.isWriting) return open
    return {
        nav.resumeWriting()
        if (request is LaunchRequest.Widget) (request.target as? WidgetTarget.Today)?.mood?.let { nav.giveMood(it.id, request.day) }
    }
}

private suspend fun requestedScreen(request: LaunchRequest, entries: WidgetEntries, nav: TabNavigation): (() -> Unit)? = when (request) {
    LaunchRequest.Write -> { -> nav.push(WriteKey()) }

    is LaunchRequest.Widget ->
        when (val target = request.target) {
            is WidgetTarget.Today -> openEntryOr(nav, entries.today()) {
                nav.push(WriteKey(mood = target.mood?.id, moodDay = request.day.toString()))
            }

            is WidgetTarget.Entry -> openEntryOr(nav, target.id.takeIf { entries.exists(it) }, nav::openHome)

            WidgetTarget.Memory -> openEntryOr(nav, entries.memory(), nav::openHome)

            WidgetTarget.ThisMonth -> nav::openThisMonth

            WidgetTarget.App -> null
        }
}

// 넓은 화면에서 일기가 설정 목록 옆에 붙지 않게 늘 홈 목록 옆에 엶
private fun openEntryOr(nav: TabNavigation, entryId: String?, otherwise: () -> Unit): () -> Unit =
    if (entryId == null) otherwise else ({ nav.openInTab(HomeKey, EntryDetailKey(entryId)) })

private val TabNavigation.isWriting: Boolean get() = stacks.values.any { stack -> stack.any { key -> key is WriteKey } }
