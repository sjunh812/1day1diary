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
import okio.Sink
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/** 고른 꼴과 기간 */
data class ExportChoice(val format: ExportFormat = ExportFormat.PDF, val range: ExportRange = ExportRange.ThisMonth)

/** 화면 단계. 고르기 → (0.5초 넘으면) 만드는 중 → 완료 */
sealed interface ExportStage {
    data object Choosing : ExportStage

    data class Working(val done: Int, val total: Int) : ExportStage

    /**
     * 다 만든 파일. 여기서 기기에 저장하거나 공유함
     * [saved]는 기기에 둔 곳이고 아직 두지 않았으면 null
     * [shared]면 받는 앱이 아직 읽을 수 있어 닫아도 사본을 두고 다음 내보내기 때 지움
     */
    data class Done(val file: ExportProgress.Done, val entries: Int, val saved: ExportPlace? = null, val shared: Boolean = false) :
        ExportStage
}

/** 한 번만 일어날 일 */
sealed interface ExportEvent {
    data class Share(val path: String, val mimeType: String) : ExportEvent

    /** 이 기기는 묻지 않고 둘 수 없어 저장 창으로 고름 */
    data class Pick(val name: String, val extension: String) : ExportEvent

    data class Failed(val reason: ExportProgress.Reason) : ExportEvent
}

/**
 * 일기 내보내기(스펙 017)
 * 누르면 바로 만들기 시작하고 버튼만 막음. 0.5초 안에 끝나면 진행 화면 없이 완료 화면
 * 넘으면 진행 화면을 띄우고, 떴으면 0.5초는 보임(깜빡이지 않게)
 * 완료 화면에서 [기기에 저장]·[공유하기]를 고름
 */
class ExportViewModel(
    private val repository: ExportRepository,
    private val today: () -> LocalDate,
    private val page: () -> PageSize,
    initial: ExportRange = ExportRange.ThisMonth
) : ViewModel() {
    private val _choice = MutableStateFlow(ExportChoice(range = initial))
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

    private val _stage = MutableStateFlow<ExportStage>(ExportStage.Choosing)
    val stage: StateFlow<ExportStage> = _stage.asStateFlow()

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
                var latest = ExportStage.Working(0, 0)
                // 진행 화면이 떠 있어야 할 남은 시간
                var shownFor: Job? = null
                val reveal = launch {
                    delay(SHOW_AFTER)
                    _stage.value = latest
                    shownFor = this@launchSafely.launch { delay(MIN_SHOWN) }
                }
                try {
                    repository.export(request, today(), text).collect { progress ->
                        when (progress) {
                            is ExportProgress.Working -> {
                                latest = ExportStage.Working(progress.done, progress.total)
                                if (_stage.value is ExportStage.Working) _stage.value = latest
                            }

                            is ExportProgress.Done -> {
                                reveal.cancel()
                                shownFor?.join()
                                _stage.value = ExportStage.Done(progress, latest.total)
                            }

                            is ExportProgress.Failed -> {
                                reveal.cancel()
                                _stage.value = ExportStage.Choosing
                                _events.send(ExportEvent.Failed(progress.reason))
                            }
                        }
                    }
                } finally {
                    reveal.cancel()
                    if (_stage.value is ExportStage.Working) _stage.value = ExportStage.Choosing
                    _busy.value = false
                }
            }
    }

    /** 만들던 파일을 지우고 고르기로 */
    fun cancel() {
        job?.cancel()
    }

    /** 완료 화면에서 고르기로. 공유하지 않은 앱 안 사본은 지움 */
    fun close() {
        val done = _stage.value as? ExportStage.Done ?: return
        _stage.value = ExportStage.Choosing
        if (!done.shared) viewModelScope.launchSafely { repository.discard(done.file) }
    }

    /** 묻지 않고 기기에 둠. [folder]는 다운로드 안의 폴더 이름 */
    fun save(folder: String) = saveWith { repository.save(it, folder) }

    /** 저장 창에서 고른 곳에 복사 */
    fun saveTo(open: () -> Sink) = saveWith { repository.copy(it, open) }

    fun share() {
        val done = _stage.value as? ExportStage.Done ?: return
        _stage.value = done.copy(shared = true)
        viewModelScope.launchSafely { _events.send(ExportEvent.Share(done.file.path, done.file.format.mimeType)) }
    }

    private fun saveWith(write: suspend (ExportProgress.Done) -> ExportSaveResult) {
        val done = _stage.value as? ExportStage.Done ?: return
        if (_busy.value || done.saved != null) return
        _busy.value = true
        viewModelScope.launchSafely {
            try {
                when (val result = write(done.file)) {
                    is ExportSaveResult.Saved -> _stage.update { (it as? ExportStage.Done)?.copy(saved = result.place) ?: it }

                    ExportSaveResult.NeedsPicker -> _events.send(
                        ExportEvent.Pick(done.file.name.substringBeforeLast('.'), done.file.format.extension)
                    )

                    is ExportSaveResult.Failed -> _events.send(ExportEvent.Failed(result.reason))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    private companion object {
        val SHOW_AFTER = 500.milliseconds
        val MIN_SHOWN = 500.milliseconds
    }
}
