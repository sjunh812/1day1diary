package org.sjhstudio.diary.feature.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/** 고른 꼴과 기간 */
data class ExportChoice(val format: ExportFormat = ExportFormat.PDF, val range: ExportRange = ExportRange.ThisMonth)

/** 0.5초 넘게 걸릴 때 띄우는 진행 */
data class ExportWorking(val done: Int, val total: Int)

/** 한 번만 일어날 일 */
sealed interface ExportEvent {
    /** 다 만든 파일을 공유 창에 넘김 */
    data class Share(val path: String, val mimeType: String) : ExportEvent

    data class Failed(val reason: ExportProgress.Reason) : ExportEvent
}

/**
 * 일기 내보내기(스펙 017)
 * 누르면 바로 만들기 시작하고 버튼만 막음. 0.5초 안에 끝나면 진행 화면 없이 공유 창
 * 넘으면 진행 화면을 띄우고, 떴으면 0.5초는 보임(깜빡이지 않게)
 */
class ExportViewModel(private val repository: ExportRepository, private val today: () -> LocalDate, private val page: () -> PageSize) :
    ViewModel() {
    private val _choice = MutableStateFlow(ExportChoice())
    val choice: StateFlow<ExportChoice> = _choice.asStateFlow()

    /** 고른 기간의 일기 수. 읽기 전에는 null */
    @OptIn(ExperimentalCoroutinesApi::class)
    val count: StateFlow<Int?> =
        _choice
            .map { it.range }
            .flatMapLatest { repository.count(it, today()) }
            .stateInSafely(viewModelScope, WhileUiSubscribed, null)

    private val _busy = MutableStateFlow(false)

    /** 만드는 동안 참. 버튼을 막음 */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _working = MutableStateFlow<ExportWorking?>(null)
    val working: StateFlow<ExportWorking?> = _working.asStateFlow()

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events: Flow<ExportEvent> = _events.receiveAsFlow()

    private var job: Job? = null

    fun selectFormat(format: ExportFormat) = _choice.update { it.copy(format = format) }

    fun selectRange(range: ExportRange) = _choice.update { it.copy(range = range) }

    fun export(text: ExportText) {
        if (_busy.value) return
        _busy.value = true
        val request = ExportRequest(_choice.value.range, _choice.value.format, page())
        job =
            viewModelScope.launchSafely {
                var latest = ExportWorking(0, 0)
                // 진행 화면이 떠 있어야 할 남은 시간
                var shownFor: Job? = null
                val reveal = launch {
                    delay(SHOW_AFTER)
                    _working.value = latest
                    shownFor = this@launchSafely.launch { delay(MIN_SHOWN) }
                }
                try {
                    repository.export(request, today(), text).collect { progress ->
                        when (progress) {
                            is ExportProgress.Working -> {
                                latest = ExportWorking(progress.done, progress.total)
                                if (_working.value != null) _working.value = latest
                            }

                            is ExportProgress.Done -> {
                                reveal.cancel()
                                shownFor?.join()
                                _events.send(ExportEvent.Share(progress.path, progress.format.mimeType))
                            }

                            is ExportProgress.Failed -> {
                                reveal.cancel()
                                _events.send(ExportEvent.Failed(progress.reason))
                            }
                        }
                    }
                } finally {
                    reveal.cancel()
                    _working.value = null
                    _busy.value = false
                }
            }
    }

    /** 만들던 파일을 지우고 처음 화면으로 */
    fun cancel() {
        job?.cancel()
    }

    private companion object {
        val SHOW_AFTER = 500.milliseconds
        val MIN_SHOWN = 500.milliseconds
    }
}
