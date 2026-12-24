package org.sjhstudio.diary.feature.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import okio.Sink
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportSummary
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.export.PdfDecoration
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 고른 꼴과 기간
 * [decorated]는 책처럼 꾸미기를 켜려는 뜻. Plus일 때만 켜져 보이고, 무료면 안내 시트에서 결제를 마친 뒤 저절로 켜짐
 */
data class ExportChoice(
    val referenceDate: LocalDate,
    val format: ExportFormat = ExportFormat.PDF,
    val range: ExportRange = ExportRange.ThisMonth,
    val decorated: Boolean = false,
    val cover: ExportCover = ExportCover()
)

/** 표지 시트에서 고치는 표지. [readingPhoto]면 고른 사진을 줄이는 중이라 [완료]를 기다림 */
data class CoverDraft(val cover: ExportCover, val readingPhoto: Boolean = false)

/** 표지 제목과 그림. 제목을 비우면 기간 */
data class ExportCover(val title: String = "", val art: CoverArt = CoverArt.Scene(DiaryCoverScene.SUNSET))

sealed interface CoverArt {
    data class Scene(val scene: DiaryCoverScene) : CoverArt

    /** 고른 사진을 줄인 JPEG */
    class Photo(val image: ImageBitmap) : CoverArt
}

/** 화면 단계. 고르기 → (0.5초 넘으면) 만드는 중 → 완료 */
sealed interface ExportStage {
    data object Choosing : ExportStage

    /** [format]은 만들기 시작할 때 고른 형식, [finishing]은 마지막 편까지 쓰고 파일을 닫는 중 */
    data class Working(val format: ExportFormat, val done: Int, val total: Int, val finishing: Boolean = false) : ExportStage

    /**
     * 다 만든 파일. 여기서 기기에 저장하거나 공유함
     * [saved]는 기기에 둔 곳이고 아직 두지 않았으면 null
     * [shared]면 받는 앱이 아직 읽을 수 있어 닫아도 사본을 두고 다음 내보내기 때 지움
     */
    data class Done(val file: ExportProgress.Done, val saved: ExportPlace? = null, val shared: Boolean = false) : ExportStage
}

/** 표지 고르기 */
sealed interface CoverEdit {
    data class Title(val title: String) : CoverEdit

    data class Scene(val scene: DiaryCoverScene) : CoverEdit

    class Photo(val picked: PickedImage) : CoverEdit
}

/** 한 번만 일어날 일 */
sealed interface ExportEvent {
    /** 이 기기는 묻지 않고 둘 수 없어 저장 창으로 고름 */
    data class Pick(val name: String, val extension: String) : ExportEvent

    data class Failed(val reason: ExportProgress.Reason) : ExportEvent

    /** 다 만든 파일을 기기에 두지 못함. 파일은 완료 화면에 그대로 */
    data class SaveFailed(val reason: ExportProgress.Reason) : ExportEvent

    /** 공유 창을 열지 못함. 파일은 완료 화면에 그대로 */
    data object ShareFailed : ExportEvent

    /** Plus 안내 시트에서 [Plus 알아보기]를 누름 */
    data object OpenPlus : ExportEvent

    data object PhotoFailed : ExportEvent
}

/**
 * 일기 내보내기
 * 누르면 바로 만들기 시작하고 버튼만 막음. 0.5초 안에 끝나면 진행 화면 없이 완료 화면
 * 넘으면 진행 화면을 띄우고, 떴으면 0.5초는 보임(깜빡이지 않게)
 * 완료 화면에서 [기기에 저장]·[공유하기]를 고름
 */
@Suppress("TooManyFunctions") // 내보내기 화면의 사용자 동작마다 하나
class ExportViewModel(
    private val repository: ExportRepository,
    private val plans: PlanRepository,
    /** 설정에서 고른 글꼴. 꾸민 PDF에만 씀 */
    private val font: suspend () -> DiaryFont,
    private val today: () -> LocalDate,
    private val page: () -> PageSize,
    private val badges: BadgeRepository,
    initial: ExportRange = ExportRange.ThisMonth,
    private val decode: suspend (ByteArray) -> ImageBitmap = { withContext(Dispatchers.Default) { it.decodeToImageBitmap() } }
) : ViewModel() {
    // 월이 바뀌어도 화면에서 확인한 기간과 파일에 담기는 기간을 일치시킴
    private val _choice = MutableStateFlow(ExportChoice(today(), range = initial))
    val choice: StateFlow<ExportChoice> = _choice.asStateFlow()

    private val range = _choice.map { it.range to it.referenceDate }.distinctUntilChanged()

    /** 다시 시도마다 올라 고른 기간을 새로 읽음 */
    private val attempt = MutableStateFlow(0)

    private val summaryRead = read(repository::summary)
    private val previewRead = read(repository::preview)

    /** 고른 기간의 일기 수와 제목 기간. 읽기 전이나 읽지 못하면 null */
    val summary: StateFlow<ExportSummary?> =
        summaryRead.map { it?.getOrNull() }.stateInSafely(viewModelScope, WhileUiSubscribed, null)

    /** 미리보기에 그릴 앞 두 편. 읽기 전이나 읽지 못하면 null, 일기가 없으면 빈 목록이고 견본을 보임 */
    val preview: StateFlow<List<ExportPreviewEntry>?> =
        previewRead.map { it?.getOrNull() }.stateInSafely(viewModelScope, WhileUiSubscribed, null)

    /** 고른 기간의 일기를 읽지 못함. 다시 시도를 보임 */
    val loadFailed: StateFlow<Boolean> =
        combine(summaryRead, previewRead) { summary, preview -> summary?.isFailure == true || preview?.isFailure == true }
            .stateInSafely(viewModelScope, WhileUiSubscribed, false)

    /** 꾸민 PDF를 쓸 수 있음. 요금제를 모르는 동안은 null이라 Plus 표시도 그리지 않음 */
    val plus: StateFlow<Boolean?> =
        plans.confirmed.map { it?.let { plan -> plan == Plan.PLUS } }
            .stateInSafely(viewModelScope, WhileUiSubscribed, plans.confirmedNow?.let { it == Plan.PLUS })

    private val _plusSheet = MutableStateFlow(false)

    /** 무료 사용자가 책처럼 꾸미기를 눌러 Plus 안내 시트가 떠 있음. 요금제가 늦게 Plus로 확정되면 내려감 */
    val plusSheet: StateFlow<Boolean> =
        combine(_plusSheet, plans.confirmed) { open, plan -> open && plan != Plan.PLUS }
            .stateInSafely(viewModelScope, WhileUiSubscribed, false)

    private val _coverDraft = MutableStateFlow<CoverDraft?>(null)

    /** [완료]를 눌러야 [choice]에 들어가고 그냥 닫으면 버림. 시트가 닫혀 있으면 null */
    val coverDraft: StateFlow<CoverDraft?> = _coverDraft.asStateFlow()

    // 마지막에 고른 사진만 읽음
    private var photoJob: Job? = null

    private val _busy = MutableStateFlow(false)

    /** 만드는 동안 참. 버튼을 막음 */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _stage = MutableStateFlow<ExportStage>(ExportStage.Choosing)
    val stage: StateFlow<ExportStage> = _stage.asStateFlow()

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events: Flow<ExportEvent> = _events.receiveAsFlow()

    private var job: Job? = null

    /** 이 기기 용지. 꾸민 PDF 표지를 이 크기로 그림 */
    val pageSize: PageSize get() = page()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> read(source: (ExportRange, LocalDate) -> Flow<T>): StateFlow<Result<T>?> = attempt.flatMapLatest { tried ->
        range.flatMapLatest { (range, today) ->
            source(range, today).map { Result.success(it) }
                .catch { if (it is Exception) emit(Result.failure(it)) else throw it }
        }
            // 다시 시도하면 읽는 중으로 바꿔 누른 것이 보이게
            .onStart<Result<T>?> { if (tried > 0) emit(null) }
    }.stateInSafely(viewModelScope, WhileUiSubscribed, null)

    fun retry() {
        attempt.value++
    }

    fun selectFormat(format: ExportFormat) = _choice.update { it.copy(format = format) }

    fun selectRange(range: ExportRange) = _choice.update { it.copy(range = range, referenceDate = today()) }

    /** 무료면 켜려는 뜻만 남기고 Plus 안내 시트를 띄움 */
    fun setDecorated(on: Boolean) {
        _choice.update { it.copy(decorated = on) }
        // 요금제를 아직 모르면 확정을 기다려 산 사람에게 권유가 스치지 않게
        if (on) viewModelScope.launchSafely { if (plans.awaitConfirmed() != Plan.PLUS) _plusSheet.value = true }
    }

    /** [괜찮아요]나 밖을 눌러 닫으면 켜려던 뜻도 거둠 */
    fun dismissPlusSheet() {
        _plusSheet.value = false
        _choice.update { it.copy(decorated = false) }
    }

    /** 켜려는 뜻은 두어 결제를 마치면 저절로 켜짐 */
    fun seePlus() {
        _plusSheet.value = false
        _events.trySend(ExportEvent.OpenPlus)
    }

    /** 만드는 중에 고친 표지는 이번 파일에 들어가지 않아 열지 않음 */
    fun openCover() {
        if (_busy.value) return
        _coverDraft.value = CoverDraft(_choice.value.cover)
    }

    fun commitCover() {
        val draft = _coverDraft.value ?: return
        if (draft.readingPhoto) return
        _choice.update { it.copy(cover = draft.cover) }
        _coverDraft.value = null
    }

    fun discardCover() {
        photoJob?.cancel()
        _coverDraft.value = null
    }

    fun editCover(edit: CoverEdit) {
        when (edit) {
            is CoverEdit.Title -> _coverDraft.update { it?.copy(cover = it.cover.copy(title = edit.title)) }

            is CoverEdit.Scene -> {
                photoJob?.cancel()
                _coverDraft.update { it?.copy(cover = it.cover.copy(art = CoverArt.Scene(edit.scene)), readingPhoto = false) }
            }

            is CoverEdit.Photo -> readPhoto(edit.picked)
        }
    }

    private fun readPhoto(picked: PickedImage) {
        photoJob?.cancel()
        _coverDraft.update { it?.copy(readingPhoto = true) }
        photoJob =
            viewModelScope.launchSafely(onFailure = { failPhoto() }) {
                val image = repository.coverPhoto(picked)?.let { decode(it) }
                if (image == null) {
                    failPhoto()
                } else {
                    _coverDraft.update { it?.copy(cover = it.cover.copy(art = CoverArt.Photo(image)), readingPhoto = false) }
                }
            }
    }

    private fun failPhoto() {
        _coverDraft.update { it?.copy(readingPhoto = false) }
        _events.trySend(ExportEvent.PhotoFailed)
    }

    /** 사진 고르기 창이 열리지 못함 */
    fun photoPickFailed() {
        _events.trySend(ExportEvent.PhotoFailed)
    }

    /** 저장 창이 열리지 못함 */
    fun saveFailed() {
        _events.trySend(ExportEvent.SaveFailed(ExportProgress.Reason.Other))
    }

    /** [look]은 화면이 그려 둔 표지·기분 얼굴을 찍음. 꾸미기를 켠 Plus만 부르고, 찍는 동안에도 버튼은 막혀 있음 */
    fun export(text: ExportText, look: (suspend () -> ExportLook)? = null) {
        if (_busy.value) return
        _busy.value = true
        val choice = _choice.value
        job =
            // 저장소가 결과로 바꾸지 못한 실패도 알림
            viewModelScope.launchSafely(onFailure = { _events.trySend(ExportEvent.Failed(ExportProgress.Reason.Other)) }) {
                var latest = ExportStage.Working(choice.format, 0, 0)
                // 완료 화면에 넘기기 전까지 이 작업이 파일 주인
                var made: ExportProgress.Done? = null
                // 진행 화면이 떠 있어야 할 남은 시간
                var shownFor: Job? = null
                var reveal: Job? = null
                try {
                    // 표지·기분 얼굴은 고르기 화면에 그려 둔 것을 찍으므로 진행 화면으로 넘기기 전에 찍음
                    val decorate = look?.takeIf {
                        choice.format == ExportFormat.PDF && choice.decorated &&
                            plans.awaitConfirmed() == Plan.PLUS
                    }
                    val decoration = decorate?.invoke()?.let { PdfDecoration(choice.cover.title, it.dateColor, it.cover, it.faces, font()) }
                    reveal = launch {
                        delay(SHOW_AFTER)
                        _stage.value = latest
                        shownFor = this@launchSafely.launch { delay(MIN_SHOWN) }
                    }
                    val request = ExportRequest(choice.range, choice.format, page(), decoration)
                    // 편마다 오는 진행은 화면이 받을 수 있는 만큼만
                    repository.export(request, choice.referenceDate, text).conflate().collect { progress ->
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
                            }

                            is ExportProgress.Failed -> {
                                reveal.cancel()
                                shownFor?.join()
                                _stage.value = ExportStage.Choosing
                                _events.send(ExportEvent.Failed(progress.reason))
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

    // 완료 화면째 떠나도 사본을 놓음
    override fun onCleared() {
        (_stage.value as? ExportStage.Done)?.let { repository.close(it.file, it.shared) }
    }

    /** 묻지 않고 기기에 둠. [folder]는 다운로드 안의 폴더 이름 */
    fun save(folder: String) = saveWith { repository.save(it, folder) }

    /**
     * 저장 창에서 고른 곳에 복사. [discard]는 그 파일을 지움
     * 창이 떠 있는 사이 앱이 종료되면 넘길 파일이 없어 창이 만든 빈 파일을 지우고 알림
     */
    fun saveTo(open: () -> Sink, discard: suspend () -> Unit) {
        if (_stage.value is ExportStage.Done) {
            saveWith { repository.copy(it, open, discard) }
        } else {
            viewModelScope.launchSafely {
                discard()
                _events.send(ExportEvent.SaveFailed(ExportProgress.Reason.Other))
            }
        }
    }

    private var sharing: Job? = null

    /** 공유 창이 실제로 열린 뒤에만 받는 앱을 위해 사본을 남김 */
    fun share(open: suspend (String, String) -> Boolean) {
        val done = _stage.value as? ExportStage.Done ?: return
        if (sharing?.isActive == true) return
        sharing = viewModelScope.launchSafely(onFailure = { _events.trySend(ExportEvent.ShareFailed) }) {
            if (open(done.file.path, done.file.format.shareType)) {
                _stage.update { (it as? ExportStage.Done)?.copy(shared = true) ?: it }
                exported()
            } else {
                _events.send(ExportEvent.ShareFailed)
            }
        }
    }

    // 기기에 두거나 공유 창으로 보냄
    private fun exported() {
        viewModelScope.launchSafely { badges.used(Badge.EXPORTED) }
    }

    private fun saveWith(write: suspend (ExportProgress.Done) -> ExportSaveResult) {
        val done = _stage.value as? ExportStage.Done ?: return
        if (_busy.value || done.saved != null) return
        _busy.value = true
        viewModelScope.launchSafely(onFailure = { _events.trySend(ExportEvent.SaveFailed(ExportProgress.Reason.Other)) }) {
            try {
                when (val result = write(done.file)) {
                    is ExportSaveResult.Saved -> {
                        _stage.update { (it as? ExportStage.Done)?.copy(saved = result.place) ?: it }
                        exported()
                    }

                    ExportSaveResult.NeedsPicker -> _events.send(
                        ExportEvent.Pick(done.file.name.substringBeforeLast('.'), done.file.format.extension)
                    )

                    is ExportSaveResult.Failed -> _events.send(ExportEvent.SaveFailed(result.reason))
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
