package org.sjhstudio.diary.feature.write

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.sjhstudio.diary.core.data.ContextTips
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.autofill.AutoField
import org.sjhstudio.diary.core.data.autofill.AutoFill
import org.sjhstudio.diary.core.data.autofill.AutoFillPreferences
import org.sjhstudio.diary.core.data.diary.DraftRepository
import org.sjhstudio.diary.core.data.diary.canSave
import org.sjhstudio.diary.core.model.AddPhotosResult
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.Draft
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.DraftPhoto
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.richtext.toPlainText
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.platform.LocationState
import org.sjhstudio.diary.core.platform.NoLocationState
import org.sjhstudio.diary.core.platform.NoPlaceFinder
import org.sjhstudio.diary.core.platform.PlaceFinder
import org.sjhstudio.diary.core.ui.BodyLook
import org.sjhstudio.diary.core.ui.bodyLookIn
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 쓰기와 수정
 * 내용이 바뀌면 입력이 멈추고 1초 뒤 임시 저장본에 쓰고, 화면을 떠날 때는 바로 씀
 * 본문은 글자마다 HTML로 바꾸지 않고 바뀜 표시만 해 두었다가 쓰기 직전에 편집기에서 꺼냄
 * 빈 글은 임시 저장본을 만들지 않음
 * 사진은 고른 즉시 저장소로 들어감
 */
class WriteViewModel(
    private val target: WriteTarget,
    private val drafts: DraftRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
    private val mediaPath: (String) -> String = { it },
    settings: SettingsRepository,
    /** 받아 둔 글꼴 파일 */
    fonts: FontInstaller,
    private val plans: PlanRepository,
    private val places: PlaceFinder = NoPlaceFinder,
    /** 날씨·장소 자동 입력. 없으면 받지 않음 */
    private val autoFill: AutoFill? = null,
    private val autoFillPreferences: AutoFillPreferences? = null,
    private val location: LocationState = NoLocationState,
    /** 앱이 종료되거나 잠겼다 돌아와 이어 쓰는 새 일기 */
    private val restored: RestoredDraft? = null,
    /** 사진 순서를 바꾸면 그 팁을 끝냄 */
    private val tips: ContextTips? = null,
    /** 수정을 저장함. 다듬기 배지 진행 */
    private val editSaved: suspend () -> Unit = {}
) : ViewModel() {
    /** 한 편에 넣을 수 있는 사진 수. 요금제를 바꾸면 바로 따름 */
    val photoLimit: StateFlow<Int> =
        plans.confirmed.filterNotNull()
            .map { it.photoLimit }
            .stateInSafely(viewModelScope, SharingStarted.Eagerly, Plan.FREE.photoLimit)

    /** 새 체크리스트를 만들 수 있는지. 구독이 끝나도 이미 쓴 체크리스트는 수정하고 체크할 수 있음 */
    val checklistOpen: StateFlow<Boolean> =
        plans.confirmed.filterNotNull()
            .map { it.checklist }
            .stateInSafely(viewModelScope, SharingStarted.Eagerly, Plan.FREE.checklist)

    /** 장소 시트의 최근 장소. 글을 새로 시작해도 그대로. 곁일이라 읽지 못하면 비워둠 */
    val recentPlaces: StateFlow<List<String>> =
        flow { emit(orElseOnFailure(emptyList()) { drafts.recentPlaces() }) }
            .stateInSafely(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 본문은 고른 글꼴과 글자 크기로 보임 */
    val look: StateFlow<BodyLook> = settings.bodyLookIn(viewModelScope, fonts)

    fun mediaPath(fileName: String): String = mediaPath.invoke(fileName)

    private val _state = MutableStateFlow(WriteUiState(isEdit = target is WriteTarget.Edit).blank((target as? WriteTarget.New)?.date))
    val state: StateFlow<WriteUiState> = _state.asStateFlow()

    private val _events = Channel<WriteEvent>(Channel.BUFFERED)
    val events: Flow<WriteEvent> = _events.receiveAsFlow()

    // 사진을 뺄 때마다 한 번. 화면이 그 사진의 [되돌리기] 토스트를 띄움
    // 상태로 두면 화면을 다시 그릴 때(회전, 잠금 풀기, 결제 화면에서 돌아오기) 토스트가 또 뜸
    private val _photoRemovals = Channel<RemovedPhoto>(Channel.BUFFERED)
    val photoRemovals: Flow<RemovedPhoto> = _photoRemovals.receiveAsFlow()

    // 저장 실패 안내는 [저장]을 다시 누르라고 하니 사진 빼기·닫기 같은 일은 따로 알림
    private val _failures = Channel<WriteFailure>(Channel.BUFFERED)
    val failures: Flow<WriteFailure> = _failures.receiveAsFlow()

    private var key: DraftKey = DraftKey.New()
    private var isFavorite = false
    private var pending: Job? = null
    private var photosJob: Job? = null

    /** 날씨·장소 자동 입력. 받은 값은 [fillAuto]로 넣음 */
    private val auto: AutoFillSession =
        AutoFillSession(
            viewModelScope,
            autoFill,
            autoFillPreferences,
            location,
            today = { currentDate(clock, timeZone).toString() },
            state = _state,
            fill = { fields.fillAuto(it) }
        )

    private val placeSearch = PlaceSearch(viewModelScope, places, _state)

    /** 자동으로 칸을 채울 때마다 한 번. 칩이 톡 하고 들어오는 움직임 */
    val autoFilled: SharedFlow<AutoField> = auto.filled

    /**
     * 어떤 글을 쓸지 정해짐
     * 그 전에 임시 저장본을 쓰면 빈 글로 남겨 둔 글을 덮음
     * 카메라에서 돌아온 결과는 화면 모델이 글을 읽기 전에 들어오기도 함
     */
    private val ready = CompletableDeferred<Unit>()

    /** 사진 추가, 삭제, 되돌리기, 순서 변경. 화면을 떠나기 전에 모두 마칠 때까지 기다림 */
    private val photoWork = mutableListOf<PhotoWork>()

    /**
     * 화면을 떠나는 중. 저장, 닫기, 버리기는 모두 떠나는 길이라 먼저 시작한 하나만 감
     * 실패해 남게 되면 다시 해제하고 자동 입력도 다시 받음
     * 떠나기 시작하면 기다리던 사진·체크리스트 누름도 끝냄. 떠나는 화면에서 고르기를 열거나 표시를 넣지 않게
     */
    private var leaving: Boolean
        get() = _state.value.leaving
        set(value) {
            _state.update { it.copy(leaving = value) }
            if (value) picks.dropWaitingPicks()
            auto.leaving = value
        }

    /** 임시 저장을 기다리는 동안 바뀐 글은 다음 저장에 포함 */
    private var revision = 0L
    private var savedRevision = 0L

    /** 임시 저장본이 저장소에 있는가 */
    private var stored = false

    private val autosave = Autosave()
    internal val editor = WriteEditor(
        onEdit = { autosave.changed(contentChanged = false) },
        onBodyChanged = { revision++ },
        onRead = autosave::refreshCanSave
    )
    internal val fields: WriteFields = WriteFields(
        _state,
        auto,
        today = { currentDate(clock, timeZone) },
        moodTouched = { widgetMood.drop() }
    ) { autosave.changed() }
    internal val positioning = WriteLocation(auto, placeSearch)
    internal val picks = WritePicks(viewModelScope, _state, plans, checklistOpen) { leaving }
    internal val photos = Photos()
    internal val opening = Opening()
    internal val widgetMood = WidgetMood()

    init {
        // 권유를 기다리거나 띄운 사이 Plus가 되면(다른 기기 구독, 사진 한도 시트에서 구매) 권하지 않고 그대로 넣음
        viewModelScope.launchSafely {
            checklistOpen.filter { it }.collect {
                _state.update { state ->
                    val locked = state.checklistPick as? ChecklistPick.Locked ?: return@update state
                    state.copy(checklistPick = ChecklistPick.Allowed(locked.target))
                }
            }
        }
        viewModelScope.launchSafely {
            when (target) {
                // 쓰던 글을 읽지 못해도 저장본은 그대로 두고 빈 글로 바로 씀
                is WriteTarget.New -> orElseOnFailure(null) { opening.openNew(target) } ?: run {
                    opening.startBlankIfNotReady(target.date)
                    _failures.send(WriteFailure.CONTINUE)
                }

                // 수정할 일기를 읽지 못하면 빈 글로 덮어쓰지 않게 안내만 하고 저장 준비를 끝내지 않음
                is WriteTarget.Edit ->
                    orElseOnFailure(null) { opening.openEdit(target) } ?: opening.openFailed()
            }
        }
    }

    /** 글만 비움. 화면이 닫히는 중인지, 사진을 넣는 중인지, 편집기 판은 글이 아니라 화면의 것이라 이음 */
    private fun WriteUiState.blank(date: LocalDate?): WriteUiState {
        val now = clock.now().toLocalDateTime(timeZone)
        return WriteUiState(
            isEdit = isEdit,
            date = date ?: now.date,
            time = LocalTime(now.hour, now.minute),
            bodyVersion = bodyVersion,
            leaving = leaving,
            addingPhotos = addingPhotos
        )
    }

    /** 위젯에서 누른 기분. 오늘 기분이라 오늘 글에만 담음 */
    internal inner class WidgetMood {
        private var latest = target as? WriteTarget.New

        /** 글에 담아 주고 사용자가 아직 만지지 않은 기분. 이것뿐이면 쓴 것으로 보지 않음 */
        private var given: Mood? = null

        /** 날짜를 정하지 않고 시작해 저절로 붙은 날 */
        private var openedOn: LocalDate? = null

        /**
         * 빈 글을 시작하며 담을 기분. [date]를 정하지 않았으면 null
         * 어제 누른 채 앱이 종료됐다 다음 날 이어지면 담지 않음
         */
        fun begin(date: LocalDate?): Mood? {
            val today = currentDate(clock, timeZone)
            openedOn = today.takeIf { date == null }
            given = latest?.takeIf { it.moodDay == today && (date == null || date == today) }?.mood
            return given
        }

        fun drop() {
            given = null
        }

        /** 쓰기가 열린 채 다시 누름. 아직 아무것도 쓰지 않은 글에만 담음 */
        fun pressed(target: WriteTarget.New) {
            val mood = target.mood
            // 회전으로 화면을 다시 그려도 불림
            if (leaving || mood == null || target.moodPresses <= (latest?.moodPresses ?: 0)) return
            latest = target
            viewModelScope.launchSafely {
                // 글을 고르기 전이면 새로 쓸 때 담음
                if (!ready.isCompleted || !isUntouched()) return@launchSafely
                when (_state.value.date) {
                    currentDate(clock, timeZone) -> give(mood)

                    // 어제 열어 두고 아무것도 쓰지 않은 글은 오늘 글로 새로 시작
                    openedOn -> opening.startBlank(date = null)

                    else -> Unit
                }
            }
        }

        private fun give(mood: Mood) {
            given = mood
            _state.update { it.copy(mood = mood) }
            autosave.refreshCanSave()
        }

        private suspend fun isUntouched(): Boolean {
            if (stored) return false
            editor.takeEditorBody()
            return !hasContent(written(autosave.currentDraft()))
        }

        /** 사용자가 쓴 것만. 담아 준 기분은 뺌 */
        fun written(draft: Draft): Draft = if (given == null) draft else draft.copy(mood = null)
    }

    internal inner class Opening {
        // 열지 못한 일기에는 사진을 붙일 글이 없음. 준비를 기다리던 사진 넣기를 끝내 "넣는 중"이 남지 않게 함
        fun openFailed() {
            _state.update { it.copy(loading = false, openFailed = true) }
            photoWork.toList().forEach { it.job.cancel() }
        }

        suspend fun openNew(new: WriteTarget.New) {
            restored?.let {
                val restoredKey = if (it.key.startsWith(DraftKey.New.PREFIX)) DraftKey.New(it.key) else DraftKey.Edit(it.key)
                val draft = drafts.draft(restoredKey).first()
                if (draft != null) {
                    load(draft, isEdit = false, resumed = it.resumed)
                } else {
                    startBlank(new.date, restoredKey as? DraftKey.New ?: freshKey())
                }
                return
            }
            val existing = drafts.latestNew()
            if (existing != null) {
                // "…에 쓰던 글"은 마지막으로 고친 때. 일기 날짜를 지난날로 바꿨어도 쓴 때를 알림
                val edited = existing.updatedAt.toLocalDateTime(timeZone)
                _state.update {
                    it.blank(new.date).copy(
                        resume =
                            ResumeOffer(
                                key = existing.key,
                                date = edited.date,
                                time = edited.time,
                                preview = toPlainText(existing.bodyHtml),
                                mood = existing.mood,
                                photos = existing.photos.size
                            )
                    )
                }
                return
            }
            startBlank(new.date)
        }

        /**
         * 빈 글로 시작. 편집기에 남은 글도 함께 비움
         * 새 키를 써서 남아 있는 다른 임시 저장본을 덮거나 그 날짜를 이어받지 않음
         */
        fun startBlank(date: LocalDate?, draftKey: DraftKey = freshKey()) {
            key = draftKey
            editor.load("")
            stored = false
            savedRevision = revision
            val mood = widgetMood.begin(date)
            _state.update {
                it.blank(date).copy(loading = false, draftKey = draftKey.value, bodyVersion = it.bodyVersion + 1, mood = mood)
            }
            autosave.refreshCanSave()
            ready.complete(Unit)
            auto.begin(eligible = target is WriteTarget.New && _state.value.date == currentDate(clock, timeZone))
        }

        fun startBlankIfNotReady(date: LocalDate?) {
            if (!ready.isCompleted) startBlank(date)
        }

        suspend fun openEdit(entry: WriteTarget.Edit) {
            val edit = drafts.openEdit(entry.entryId)
            if (edit == null) {
                closed(keptDraft = false)
                return
            }
            load(edit.draft, isEdit = true, resumed = edit.resumed)
            _state.update { it.copy(entryChanged = edit.entryChanged) }
        }

        /** 화면에 보여준 글 하나에만 선택을 적용 */
        private fun takeOffer(): ResumeOffer? {
            val offer = _state.value.resume ?: return null
            _state.update { it.copy(resume = null) }
            return offer
        }

        /** [이어 쓰기] */
        fun continueDraft() {
            val offer = takeOffer() ?: return
            viewModelScope.launchSafely {
                val read = orElseOnFailure(null) { drafts.draft(offer.key).take(1).toList() }
                when {
                    leaving -> Unit

                    // 읽지 못하면 안내를 다시 띄워 또 누를 수 있게 함
                    read == null -> _state.update { it.copy(resume = offer.copy(failed = WriteFailure.CONTINUE)) }

                    else -> {
                        // 안내를 띄운 사이 글이 없어졌으면 새로 시작
                        val draft = read.single()
                        if (draft == null) startBlank((target as? WriteTarget.New)?.date) else load(draft, isEdit = false, resumed = true)
                    }
                }
            }
        }

        /** [새로 쓰기]. 쓰던 글은 버리기 전까지 그대로 두고 다른 칸에 씀 */
        fun startFresh() {
            if (takeOffer() != null) startBlank((target as? WriteTarget.New)?.date)
        }

        /**
         * 시트에서 아무것도 고르지 않고 뒤로 가면 들어온 화면으로 돌아감
         * 쓰던 글은 불러오지도, 건드리지도 않음
         */
        fun leaveOffer() {
            if (leaving || takeOffer() == null) return
            leaving = true
            viewModelScope.launchSafely { closed(keptDraft = false) }
        }

        private fun load(draft: Draft, isEdit: Boolean, resumed: Boolean) {
            // 수정과 이어 쓰기에서는 위치를 읽지 않음
            auto.end()
            key = draft.key
            editor.load(draft.bodyHtml)
            stored = true
            widgetMood.drop()
            isFavorite = draft.isFavorite
            _state.update {
                it.copy(
                    loading = false,
                    isEdit = isEdit,
                    resumed = resumed,
                    date = draft.date,
                    time = draft.time,
                    mood = draft.mood,
                    weather = draft.weather,
                    weatherAuto = draft.weatherAutoFilled,
                    placeName = draft.placeName.orEmpty(),
                    bodyVersion = it.bodyVersion + 1,
                    photos = draft.photos,
                    resume = null,
                    draftKey = draft.key.value.takeUnless { isEdit }
                )
            }
            autosave.refreshCanSave()
            autosave.watchPhotos()
            ready.complete(Unit)
        }

        /** 시트의 [버리기]: 쓰던 글을 지우고 빈 화면으로 시작 */
        fun discardOffered() {
            val offer = takeOffer() ?: return
            viewModelScope.launchSafely {
                val done = orElseOnFailure(false) {
                    drafts.discard(offer.key)
                    true
                }
                when {
                    done -> startBlank((target as? WriteTarget.New)?.date)
                    leaving -> Unit
                    else -> _state.update { it.copy(resume = offer.copy(failed = WriteFailure.DISCARD)) }
                }
            }
        }
    }

    internal inner class Photos {
        fun addPhotos(picked: List<PickedImage>) {
            if (picked.isEmpty() || leaving || _state.value.openFailed) return
            _state.update { it.copy(addingPhotos = true, photoNotice = null) }
            track {
                viewModelScope.launchSafely {
                    ready.await()
                    pending?.cancel()
                    // 사진을 붙일 임시 저장본부터 씀. 쓰지 못하면 저장 실패로 알림
                    val saved = autosave.saveOrReport { autosave.flush(force = true) }
                    val notice = if (saved) orElseOnFailure(PhotoNotice.Failed) { addToDraft(picked) } else PhotoNotice.Failed
                    failed = notice != null
                    // 성공은 함께 넣던 다른 사진의 실패 안내를 지우지 않음
                    if (failed) _state.update { it.copy(photoNotice = notice) }
                }
            }
        }

        private fun track(start: PhotoWork.() -> Job) {
            val work = PhotoWork()
            work.job = work.start()
            photoWork += work
            work.job.invokeOnCompletion {
                photoWork -= work
                if (photoWork.isEmpty()) _state.update { it.copy(addingPhotos = false) }
            }
        }

        // 공간 부족은 저장소가 결과로 알려 줌. 그 밖의 실패는 까닭을 몰라 추가하지 못했다고만 알림
        private suspend fun addToDraft(picked: List<PickedImage>): PhotoNotice? {
            autosave.watchPhotos()
            return when (val result = drafts.addPhotos(key, picked)) {
                is AddPhotosResult.Added -> if (result.failed > 0) PhotoNotice.Unreadable else null
                is AddPhotosResult.LimitReached -> PhotoNotice.Limit(result.limit, result.canUpgrade)
                is AddPhotosResult.NoSpace -> PhotoNotice.NoSpace
                is AddPhotosResult.NotStored -> if (result.added > 0) PhotoNotice.SomeFailed else PhotoNotice.Failed
            }
        }

        /**
         * 화면에 보인 [photo]를 뺌. [index]는 같은 사진이 두 장일 때 고를 자리
         * 자리 번호가 아닌 파일로 찾아, 화면이 앞 빼기를 알기 전에 눌러도 다음 사진을 빼지 않음
         */
        fun removePhoto(photo: DraftPhoto, index: Int) {
            if (leaving) return
            _state.update { it.copy(photoNotice = null) }
            track {
                write(WriteFailure.PHOTO_REMOVE, onFailure = { failed = true }) {
                    drafts.removePhoto(key, photo.fileName, index)?.let { _photoRemovals.send(it) }
                }
            }
        }

        /**
         * [removed]를 원래 자리에 되돌림. 못 넣으면 실패 안내
         * 사진 칸의 빼기 단추가 72 칸의 절반 가까이를 덮어 잘못 누르기 쉬움(TDS 토스트의 되돌리기)
         */
        fun undoRemovePhoto(removed: RemovedPhoto) {
            if (leaving) return
            track {
                viewModelScope.launchSafely {
                    failed = !orElseOnFailure(false) { drafts.restorePhoto(key, removed) }
                    if (failed) _failures.send(WriteFailure.PHOTO_UNDO)
                }
            }
        }

        /** [from]번째 사진을 [by]칸 옮김. 범위는 지금 목록으로 자름(화면이 쥔 목록은 옛것일 수 있음) */
        fun movePhoto(from: Int, by: Int, onFailure: () -> Unit = {}) {
            val size = _state.value.photos.size
            if (leaving || from !in 0 until size) return onFailure()
            val to = (from + by).coerceIn(0, size - 1)
            if (from == to) return
            val order = (0 until size).toMutableList().apply { add(to, removeAt(from)) }
            // 팁이 알리려던 것을 이미 해 봤으니 다시 띄우지 않음
            tips?.done(ContextTip.PHOTO_REORDER)
            track {
                write(
                    WriteFailure.PHOTO_MOVE,
                    onFailure = {
                        failed = true
                        onFailure()
                    }
                ) { drafts.reorderPhotos(key, order) }
            }
        }

        fun photoNoticeShown() = _state.update { it.copy(photoNotice = null) }

        /**
         * 하던 사진 작업을 기다림. 그사이 앱이 꺼져도 남게 글부터 씀
         * 못 마친 것이 있으면 false. 화면이 닫히면 알릴 수 없어 떠나지 않음
         */
        suspend fun finish(ongoing: List<PhotoWork>): Boolean {
            if (ongoing.isEmpty()) return true
            autosave.flush(force = true)
            ongoing.forEach { it.job.join() }
            return ongoing.none { it.failed }
        }
    }

    /** 하는 중인 사진 작업과 그 결과 */
    internal class PhotoWork {
        lateinit var job: Job
        var failed = false
    }

    /**
     * 쓰기 화면이 보이기 시작함. 설정에서 권한을 켰거나 멈춘 칸을 다시 받음
     * 잠금이 화면을 치우면 [onHidden]이 와서, 잠금 중에는 위치를 읽지 않음
     */
    fun onShown() {
        auto.visible = true
        auto.refresh()
    }

    /** 쓰기 화면이 가려짐(앱 내림, 잠금, 회전). 늦게 온 결과는 넣지 않음 */
    fun onHidden() {
        auto.visible = false
        auto.stop()
    }

    /** 앱이 백그라운드로 갈 때 바로 씀 */
    fun onStop() {
        // 닫히는 중이면 버린 글을 임시 저장본으로 되살리지 않음
        if (leaving) return
        pending?.cancel()
        editor.takeEditorBody()
        autosave.saveLater { autosave.flush() }
    }

    /** 연타해도 한 번만 저장. 메인에서만 불리니 표시를 먼저 세우면 두 번째나 닫기가 들어오지 못함 */
    fun save() {
        if (leaving) return
        editor.takeEditorBody()
        if (!_state.value.canSave) return
        leaving = true
        // 누른 순간 하던 작업. 바로 뒤에 끝난 실패도 놓치지 않음
        val ongoing = photoWork.toList()
        _state.update { it.copy(saving = true) }
        viewModelScope.launchSafely(
            onFailure = {
                // 저장본은 남아 있으니 다시 저장할 수 있게 함
                leaving = false
                _state.update { it.copy(saving = false, saveFailed = true) }
            }
        ) {
            pending?.cancel()
            val finished = photos.finish(ongoing)
            val written = hasContent()
            if (!finished || !written) {
                _state.update { it.copy(saving = false, canSave = written) }
                leaving = false
                return@launchSafely
            }
            autosave.flush(force = true)
            val id = drafts.commit(key)
            if (key is DraftKey.Edit) editSaved()
            _events.send(WriteEvent.Saved(id))
        }
    }

    /** 닫힘을 알리는 길은 여기 하나. 닫히는 전환 중에 뒤로 가기가 또 와도 밑의 화면까지 닫지 않게 표시를 세움 */
    private suspend fun closed(keptDraft: Boolean) {
        leaving = true
        _events.send(WriteEvent.Closed(keptDraft))
    }

    /** 뒤로 가기. 쓴 것이 있으면 묻지 않고 임시 저장 */
    fun close() {
        // 저장 중이거나 저장이 끝났으면 화면이 이미 닫히는 중. 임시 저장본을 다시 만들지 않음
        if (leaving) return
        leaving = true
        // 쓸 글을 고르기 전이면 남겨 둔 글을 건드리지 않음
        if (!ready.isCompleted) {
            viewModelScope.launchSafely { closed(keptDraft = false) }
            return
        }
        pending?.cancel()
        editor.takeEditorBody()
        val ongoing = photoWork.toList()
        // 임시 저장본을 쓰지 못하면 닫지 않음. 닫으면 쓴 글이 어디에도 남지 않음(헌법 I)
        write(WriteFailure.CLOSE, onFailure = { leaving = false }) {
            if (!photos.finish(ongoing)) {
                leaving = false
                return@write
            }
            val edit = key as? DraftKey.Edit
            when {
                !hasContent(widgetMood.written(autosave.currentDraft())) -> {
                    // 첫 자동 저장이 아직 쓰는 중이면 저장소가 그 뒤에 지움
                    drafts.discard(key)
                    closed(keptDraft = false)
                }

                edit != null -> {
                    autosave.flush(force = !stored)
                    val same = drafts.matchesEntry(edit)
                    if (same) drafts.discard(key)
                    closed(keptDraft = !same)
                }

                else -> {
                    autosave.flush(force = !stored)
                    closed(keptDraft = true)
                }
            }
        }
    }

    /** 사진 추가·삭제가 화면에 늦게 반영돼도 마지막 사진의 유무는 저장소에서 확인 */
    private suspend fun hasContent(draft: Draft = autosave.currentDraft()): Boolean = when {
        !stored -> draft.canSave()
        draft.copy(photos = emptyList()).canSave() -> true
        else -> !drafts.draft(key).first()?.photos.isNullOrEmpty()
    }

    /**
     * [버리기]. 화면이 한 번 물은 뒤에 불림
     * 수정하던 일기는 그대로 남고 고친 내용만 버림
     */
    fun discard() {
        if (leaving) return
        leaving = true
        write(WriteFailure.DISCARD, onFailure = { leaving = false }) {
            pending?.cancel()
            photoWork.map { it.job }.joinAll()
            drafts.discard(key)
            _events.send(WriteEvent.Discarded)
        }
    }

    /**
     * 사진 빼기, 닫기, 버리기처럼 저장이 아닌 쓰기
     * 실패하면 [failure]를 한 번 알림. 저장 실패 안내를 띄우지 않음
     */
    private fun write(failure: WriteFailure, onFailure: () -> Unit = {}, block: suspend () -> Unit): Job = viewModelScope.launchSafely {
        val done = orElseOnFailure(false) {
            block()
            true
        }
        if (!done) {
            onFailure()
            _failures.send(failure)
        }
    }

    private inner class Autosave {
        fun changed(contentChanged: Boolean = true) {
            if (contentChanged) revision++
            refreshCanSave()
            pending?.cancel()
            pending =
                saveLater {
                    delay(SAVE_DELAY_MILLIS)
                    flush()
                }
        }

        /**
         * 임시 저장본에 글을 씀
         * 저장 공간이 차서 실패해도 앱을 끄지 않음. 앱이 꺼지면 아직 쓰지 못한 글을 잃음
         * 글은 화면에 남아 있으니 알리고, 다음에 쓸 때 다시 해 봄
         */
        fun saveLater(block: suspend () -> Unit): Job = viewModelScope.launchSafely { saveOrReport(block) }

        /** 실패하면 저장 실패로 알리고 false */
        suspend fun saveOrReport(block: suspend () -> Unit): Boolean = orElseOnFailure(false) {
            block()
            true
        }.also { saved -> if (!saved) _state.update { it.copy(saveFailed = true) } }

        fun refreshCanSave() {
            val draft = currentDraft()
            val canSave = editor.canSave(draft)
            _state.update { it.copy(canSave = canSave && !it.openFailed) }
        }

        suspend fun flush(force: Boolean = false) {
            if (!ready.isCompleted) return
            editor.takeEditorBody()
            // 저장 중이면 곧 임시 저장본이 지워져 다시 만들지 않음
            if (force || (revision != savedRevision && !_state.value.saving)) writeDraft(force)
        }

        private suspend fun writeDraft(force: Boolean) {
            val writing = revision
            val draft = currentDraft()
            // 빈 글과 위젯 기분뿐인 글은 저장본을 만들지 않음. 다음에 "쓰던 일기가 있어요"가 뜨지 않게
            if (!stored && !widgetMood.written(draft).canSave() && !force) return
            // 한 번 시작한 쓰기는 끝까지
            // 화면을 떠나며 화면 모델이 정리되면 쓰기가 취소돼 마지막 입력을 잃을 수 있음
            withContext(NonCancellable) { drafts.save(draft) }
            stored = true
            savedRevision = writing
            _state.update { it.copy(saveFailed = false) }
            watchPhotos()
        }

        fun currentDraft(): Draft {
            val s = _state.value
            return Draft(
                key = key,
                date = s.date,
                time = s.time,
                bodyHtml = editor.currentBody(),
                mood = s.mood,
                weather = s.weather,
                placeName = s.placeName.trim().ifEmpty { null },
                isFavorite = isFavorite,
                weatherAutoFilled = s.weatherAuto,
                updatedAt = clock.now(),
                photos = s.photos
            )
        }

        fun watchPhotos() {
            if (photosJob != null) return
            photosJob =
                viewModelScope.launchSafely {
                    drafts.draft(key).collectLatest { draft ->
                        if (draft != null) {
                            _state.update { it.copy(photos = draft.photos) }
                            refreshCanSave()
                        }
                    }
                }
        }
    }

    private companion object {
        const val SAVE_DELAY_MILLIS = 1_000L

        @OptIn(ExperimentalUuidApi::class)
        fun freshKey() = DraftKey.New("${DraftKey.New.PREFIX}-${Uuid.random()}")
    }
}
