package org.sjhstudio.diary.feature.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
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
import org.sjhstudio.diary.core.export.ExportSummary
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.export.PdfDecoration
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.ui.ResultNews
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
data class CoverDraft(val cover: ExportCover, val readingPhoto: Boolean = false, val photoFailed: Boolean = false)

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

    /** 공유 창을 열지 못함. 파일은 완료 화면에 그대로 */
    data object ShareFailed : ExportEvent

    /** Plus 안내 시트에서 [Plus 알아보기]를 누름 */
    data object OpenPlus : ExportEvent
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
    badges: BadgeRepository,
    initial: ExportRange = ExportRange.ThisMonth,
    /** 화면을 떠나도 이어지는 만들기. 없으면 화면과 함께 끝남 */
    private val shared: ExportWork? = null,
    private val decode: suspend (ByteArray) -> ImageBitmap = { withContext(Dispatchers.Default) { it.decodeToImageBitmap() } }
) : ViewModel() {
    private val work = shared ?: ExportWork(repository, badges, viewModelScope)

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

    val busy: StateFlow<Boolean> = work.busy
    val stage: StateFlow<ExportStage> = work.stage

    /** 화면과 함께 끝나는 만들기의 결과. 앱 범위의 만들기는 앱 틀이 알려 null */
    internal val ownNews: ResultNews<ExportNews>? = work.news.takeIf { shared == null }

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events: Flow<ExportEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launchSafely { work.events.collect(_events::send) }
    }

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
        if (busy.value) return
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
                _coverDraft.update {
                    it?.copy(cover = it.cover.copy(art = CoverArt.Scene(edit.scene)), readingPhoto = false, photoFailed = false)
                }
            }

            is CoverEdit.Photo -> readPhoto(edit.picked)
        }
    }

    private fun readPhoto(picked: PickedImage) {
        photoJob?.cancel()
        _coverDraft.update { it?.copy(readingPhoto = true, photoFailed = false) }
        photoJob =
            viewModelScope.launchSafely(onFailure = { photoUnread() }) {
                val image = repository.coverPhoto(picked)?.let { decode(it) }
                if (image == null) {
                    photoUnread()
                } else {
                    _coverDraft.update {
                        it?.copy(cover = it.cover.copy(art = CoverArt.Photo(image)), readingPhoto = false, photoFailed = false)
                    }
                }
            }
    }

    private fun photoUnread() = _coverDraft.update { it?.copy(readingPhoto = false, photoFailed = true) }

    /** 고르기 창이 열리지 못함. 읽던 앞 사진은 계속 읽음. 토스트는 시트에 가려 시트 안에 적음 */
    fun photoFailed() = _coverDraft.update { it?.copy(photoFailed = true) }

    /** 저장 창이 열리지 못함 */
    fun saveFailed() = work.saveFailed()

    /** [look]은 화면이 그려 둔 표지·기분 얼굴을 찍음. 꾸미기를 켠 Plus만 부르고, 찍는 동안에도 버튼은 막혀 있음 */
    fun export(text: ExportText, look: (suspend () -> ExportLook)? = null) {
        val choice = _choice.value
        work.export(choice.format, choice.referenceDate, text) {
            val decorate = look?.takeIf {
                choice.format == ExportFormat.PDF && choice.decorated && plans.awaitConfirmed() == Plan.PLUS
            }
            val decoration = decorate?.invoke()?.let { PdfDecoration(choice.cover.title, it.dateColor, it.cover, it.faces, font()) }
            ExportRequest(choice.range, choice.format, page(), decoration)
        }
    }

    fun cancel() = work.cancel()

    fun close() = work.close()

    // 화면과 함께 끝나는 만들기는 완료 화면째 떠나도 사본을 놓음
    override fun onCleared() {
        if (shared == null) work.close() else shared.left()
    }

    fun save(folder: String) = work.save(folder)

    fun saveTo(target: SaveTarget) = work.saveTo(target)

    fun share(open: suspend (String, String) -> Boolean) = work.share(open)
}
