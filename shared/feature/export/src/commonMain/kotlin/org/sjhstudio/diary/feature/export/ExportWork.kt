package org.sjhstudio.diary.feature.export

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.ui.ResultNews
import org.sjhstudio.diary.core.ui.launchSafely

/** 만들기와 저장의 끝. 화면을 떠났으면 앱 틀에서 알림 */
sealed interface ExportNews {
    data class Made(val format: ExportFormat) : ExportNews

    data class Saved(val place: ExportPlace) : ExportNews

    data class Failed(val reason: ExportProgress.Reason) : ExportNews

    /** 다 만든 파일을 기기에 두지 못함. 파일은 완료 화면에 그대로 */
    data class SaveFailed(val reason: ExportProgress.Reason, val left: Boolean = false) : ExportNews
}

/**
 * 파일 만들기, 저장, 공유. [scope]가 살아 있는 동안 이어짐
 * 넓은 화면은 만드는 중에도 다른 설정으로 갈 수 있어 설정의 내보내기는 앱 범위에서 돎
 */
class ExportWork(private val repository: ExportRepository, private val badges: BadgeRepository, private val scope: CoroutineScope) {
    private val _busy = MutableStateFlow(false)

    /** 만들거나 저장하는 동안 참. 버튼을 막음 */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _stage = MutableStateFlow<ExportStage>(ExportStage.Choosing)
    val stage: StateFlow<ExportStage> = _stage.asStateFlow()

    private val _events = MutableSharedFlow<ExportEvent>(extraBufferCapacity = EVENT_BUFFER)

    /** 화면에서 이어 할 일. 끝난 결과는 [news] */
    internal val events: SharedFlow<ExportEvent> = _events.asSharedFlow()

    internal val news = ResultNews<ExportNews>()

    private var job: Job? = null
    private var sharing: Job? = null

    /** [request]는 화면이 그려 둔 표지를 찍어 만들 거리를 냄 */
    fun export(format: ExportFormat, today: LocalDate, text: ExportText, request: suspend () -> ExportRequest) {
        if (_busy.value) return
        _busy.value = true
        news.clear()
        job =
            // 저장소가 결과로 바꾸지 못한 실패도 알림
            scope.launchSafely(onFailure = { news.arrive(ExportNews.Failed(ExportProgress.Reason.Other)) }) {
                var latest = ExportStage.Working(format, 0, 0)
                // 완료 화면에 넘기기 전까지 이 작업이 파일 주인
                var made: ExportProgress.Done? = null
                // 진행 화면이 떠 있어야 할 남은 시간
                var shownFor: Job? = null
                var reveal: Job? = null
                try {
                    // 표지·기분 얼굴은 고르기 화면에 그려 둔 것을 찍으므로 진행 화면으로 넘기기 전에 찍음
                    val ready = request()
                    reveal = launch {
                        delay(SHOW_AFTER)
                        _stage.value = latest
                        shownFor = this@launchSafely.launch { delay(MIN_SHOWN) }
                    }
                    // 편마다 오는 진행은 화면이 받을 수 있는 만큼만
                    repository.export(ready, today, text).conflate().collect { progress ->
                        when (progress) {
                            is ExportProgress.Working -> {
                                latest = latest.copy(done = progress.done, total = progress.total)
                                if (_stage.value is ExportStage.Working) _stage.value = latest
                            }

                            ExportProgress.Finishing -> {
                                latest = latest.copy(done = latest.total, finishing = true)
                                if (_stage.value is ExportStage.Working) _stage.value = latest
                            }

                            is ExportProgress.Done -> {
                                reveal.cancel()
                                made = progress
                                shownFor?.join()
                                _stage.value = ExportStage.Done(progress)
                                news.arrive(ExportNews.Made(progress.format))
                            }

                            is ExportProgress.Failed -> {
                                reveal.cancel()
                                shownFor?.join()
                                _stage.value = ExportStage.Choosing
                                news.arrive(ExportNews.Failed(progress.reason))
                            }
                        }
                    }
                } finally {
                    reveal?.cancel()
                    if (_stage.value is ExportStage.Working) _stage.value = ExportStage.Choosing
                    // 넘기기 전에 취소되면 아무도 지우지 않으니 여기서 지움
                    made?.takeIf { (_stage.value as? ExportStage.Done)?.file != it }?.let { repository.close(it, shared = false) }
                    _busy.value = false
                }
            }
    }

    /** 만들던 파일을 지우고 고르기로. 마무리(파일 닫기)는 멈출 수 없어 받지 않음 */
    fun cancel() {
        if ((_stage.value as? ExportStage.Working)?.finishing == true) return
        job?.cancel()
        if (_stage.value is ExportStage.Working) _stage.value = ExportStage.Choosing
    }

    /** 완료 화면에서 고르기로 */
    fun close() {
        val done = _stage.value as? ExportStage.Done ?: return
        sharing?.cancel()
        _stage.value = ExportStage.Choosing
        repository.close(done.file, done.shared)
    }

    /** 화면을 떠남. 본 결과는 닫고, 만들거나 저장하는 중이거나 아직 보지 않은 파일은 둠 */
    fun left() {
        if (!_busy.value && news.seen) close()
    }

    /** 묻지 않고 기기에 둠. [folder]는 다운로드 안의 폴더 이름 */
    fun save(folder: String) = saveWith { repository.save(it, folder) }

    /**
     * 저장 창에서 고른 곳에 복사
     * 창이 떠 있는 사이 앱이 종료되면 넘길 파일이 없어 창이 만든 빈 파일을 지우고 알림
     */
    fun saveTo(target: SaveTarget) {
        if (_stage.value is ExportStage.Done) {
            saveWith { repository.copy(it, target) }
        } else {
            scope.launchSafely {
                target.discard()
                saveFailed()
            }
        }
    }

    /** 저장 창이 열리지 못했거나 넘길 파일이 없음 */
    fun saveFailed() = news.arrive(ExportNews.SaveFailed(ExportProgress.Reason.Other))

    private fun saveWith(write: suspend (ExportProgress.Done) -> ExportSaveResult) {
        val done = _stage.value as? ExportStage.Done ?: return
        if (_busy.value || done.saved != null) return
        _busy.value = true
        scope.launchSafely(onFailure = { saveFailed() }) {
            try {
                when (val result = write(done.file)) {
                    is ExportSaveResult.Saved -> {
                        _stage.update { (it as? ExportStage.Done)?.copy(saved = result.place) ?: it }
                        news.arrive(ExportNews.Saved(result.place))
                        exported()
                    }

                    ExportSaveResult.NeedsPicker -> _events.emit(
                        ExportEvent.Pick(done.file.name.substringBeforeLast('.'), done.file.format.extension)
                    )

                    is ExportSaveResult.Failed -> news.arrive(ExportNews.SaveFailed(result.reason, result.left))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    /** 공유 창이 실제로 열린 뒤에만 받는 앱을 위해 사본을 남김 */
    fun share(open: suspend (String, String) -> Boolean) {
        val done = _stage.value as? ExportStage.Done ?: return
        if (sharing?.isActive == true) return
        sharing = scope.launchSafely(onFailure = { _events.tryEmit(ExportEvent.ShareFailed) }) {
            if (open(done.file.path, done.file.format.shareType)) {
                _stage.update { (it as? ExportStage.Done)?.copy(shared = true) ?: it }
                exported()
            } else {
                _events.emit(ExportEvent.ShareFailed)
            }
        }
    }

    // 기기에 두거나 공유 창으로 보냄
    private fun exported() {
        scope.launchSafely { badges.used(Badge.EXPORTED) }
    }

    private companion object {
        val SHOW_AFTER = 500.milliseconds
        val MIN_SHOWN = 500.milliseconds
        const val EVENT_BUFFER = 8
    }
}
