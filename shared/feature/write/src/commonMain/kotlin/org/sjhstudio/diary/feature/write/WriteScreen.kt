package org.sjhstudio.diary.feature.write

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextState
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberCameraPickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.io.buffered
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.data.autofill.AutoField
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryDialog
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconButton
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassTextButton
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiaryNotice
import org.sjhstudio.diary.core.designsystem.component.DiaryPageEdge
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.fieldName
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.ChecklistEdit
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.checkLineAt
import org.sjhstudio.diary.core.ui.checklistActions
import org.sjhstudio.diary.core.ui.checklistMarks
import org.sjhstudio.diary.core.ui.icon
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberLocationAccess
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberSystemDialog
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.core.ui.weatherName
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_add_photo
import org.sjhstudio.diary.feature.write.resources.write_adding_photos
import org.sjhstudio.diary.feature.write.resources.write_camera_off_message
import org.sjhstudio.diary.feature.write.resources.write_camera_off_title
import org.sjhstudio.diary.feature.write.resources.write_close
import org.sjhstudio.diary.feature.write.resources.write_close_failed
import org.sjhstudio.diary.feature.write.resources.write_continue_failed
import org.sjhstudio.diary.feature.write.resources.write_discard
import org.sjhstudio.diary.feature.write.resources.write_discard_confirm
import org.sjhstudio.diary.feature.write.resources.write_discard_edit
import org.sjhstudio.diary.feature.write.resources.write_discard_edit_title
import org.sjhstudio.diary.feature.write.resources.write_discard_failed
import org.sjhstudio.diary.feature.write.resources.write_discard_message
import org.sjhstudio.diary.feature.write.resources.write_discard_title
import org.sjhstudio.diary.feature.write.resources.write_entry_changed
import org.sjhstudio.diary.feature.write.resources.write_hint
import org.sjhstudio.diary.feature.write.resources.write_mood
import org.sjhstudio.diary.feature.write.resources.write_open_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_add_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_add_some_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_limit
import org.sjhstudio.diary.feature.write.resources.write_photo_move_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_no_space
import org.sjhstudio.diary.feature.write.resources.write_photo_remove_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_removed
import org.sjhstudio.diary.feature.write.resources.write_photo_undo
import org.sjhstudio.diary.feature.write.resources.write_photo_undo_failed
import org.sjhstudio.diary.feature.write.resources.write_photo_unreadable
import org.sjhstudio.diary.feature.write.resources.write_place
import org.sjhstudio.diary.feature.write.resources.write_place_settings
import org.sjhstudio.diary.feature.write.resources.write_save
import org.sjhstudio.diary.feature.write.resources.write_save_failed
import org.sjhstudio.diary.feature.write.resources.write_weather

private enum class Sheet { Mood, Weather, Place, DateTime }

/**
 * 쓰기 화면(Figma "쓰기 (S2)")
 * 위 줄, 첨부 칩, 사진 줄, 본문, 서식 도구 줄 순
 * 폭 840부터는 본문을 가운데 두고 기분·날씨·사진·장소를 옆 칸으로 옮김
 * 사진 고르기는 iOS 때문에 시트가 아닌 이 화면에서 기억함
 * 저장본을 읽기 전에는 내용 칸을 그리지 않음. 빈 안내 문구와 칩이 먼저 보였다가 내용이 튀어나오지 않게
 */
@Composable
internal fun WriteScreen(state: WriteUiState, actions: WriteActions, bodyStyle: TextStyle, modifier: Modifier = Modifier) {
    val vm = actions.viewModel
    val colors = DiaryTheme.colors
    // 화면을 돌리거나 폴더블을 펴도 고르던 시트가 닫히지 않게
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val locationAccess = rememberLocationAccess { vm.positioning.locationAnswered() }
    val location = rememberLocationFix(locationAccess)
    val cameraAccess = rememberCameraAccess()
    var cameraOff by rememberSaveable { mutableStateOf(false) }
    val openSheet = { target: Sheet -> sheet = target }
    // 재생성된 화면은 쓰던 중이었을 때만 커서와 키보드 돌려줌
    // 키보드를 내렸으면 다른 일로 넘어간 것이라 안 돌려줌
    // retain이라 잠금으로 치워지거나 앱이 종료되면 사라짐
    val memory = retain { WritingMemory() }
    var editorHasFocus by remember { mutableStateOf(false) }
    RememberWriting(memory) { editorHasFocus }
    val softKeyboard = LocalSoftwareKeyboardController.current
    // 확인창을 띄운 글에만 답을 적용
    var discardOfferKey by rememberSaveable { mutableStateOf<String?>(null) }
    val askDiscard = discardOfferKey != null && discardOfferKey == state.resume?.key?.value
    var askDiscardHere by rememberSaveable { mutableStateOf(false) }
    val editorFocus = remember { FocusRequester() }
    // 새 글은 바로 쓸 수 있게 처음 한 번만 커서를 줌
    // 수정은 먼저 읽어 보는 때가 많아 키보드를 띄우지 않음
    var autoFocused by rememberSaveable { mutableStateOf(false) }
    // 글 아래 빈 곳을 누르면 글 끝에서 이어 씀
    // 글 옆 여백이나 위를 누르면 그 줄에서 가장 가까운 자리에 커서를 둠
    // 어디든 글 끝으로 보내면 줄 앞을 누르려다 맨 아래로 끌려감
    val geometry = remember { EditorGeometry() }
    val tapToWrite =
        Modifier
            .pointerInput(actions.rich) {
                detectTapGestures { tap ->
                    actions.rich.selection = TextRange(geometry.offsetAt(tap) ?: actions.rich.annotatedString.length)
                    editorFocus.requestFocus()
                    softKeyboard?.show()
                }
            }
    val photoLimit by vm.photoLimit.collectAsStateWithLifecycle()
    // 화면 모델이 띄우는 Plus 권유
    // 닫을 때까지 화면 모델이 가져 화면을 돌려도 닫히지 않음
    val plusPrompt = plusPromptOf(state)
    // 사용자가 연 창이 먼저
    // 권유는 다른 창이 없을 때 한 장씩
    val othersOpen = sheet != null || state.resume != null || askDiscard || askDiscardHere || cameraOff
    when (val prompt = plusPrompt.takeUnless { othersOpen }) {
        is PlusPrompt.PhotoLimit -> PhotoLimitSheet(
            prompt.limit,
            onPlus = {
                vm.photos.photoNoticeShown()
                actions.onPlus()
            },
            onDismiss = vm.photos::photoNoticeShown
        )

        is PlusPrompt.Checklist -> ChecklistPlusSheet(
            onPlus = {
                vm.picks.checklistPickHandled()
                actions.onPlus()
            },
            onDismiss = vm.picks::checklistPickHandled
        )

        null -> Unit
    }
    val pickerLimitsCount = rememberPickerLimitsCount()
    val systemDialog = rememberSystemDialog()
    val pick =
        rememberFilePickerLauncher(
            type = FileKitType.Image,
            // 여는 순간의 장수
            // 요금제를 기다렸다 열면 확정된 한도로
            mode = FileKitMode.Multiple(
                maxItems = pickMaxItems((state.photoPick as? PhotoPick.Open)?.limit ?: photoLimit, state.photos.size, pickerLimitsCount)
            ),
            onError = {
                systemDialog.closed()
                vm.picks.photoPickFailed()
            }
        ) { files ->
            systemDialog.closed()
            if (files != null) vm.photos.addPhotos(files.map { it.picked() })
        }
    val camera =
        rememberCameraPickerLauncher(onError = {
            systemDialog.closed()
            vm.picks.photoPickFailed()
        }) { file ->
            systemDialog.closed()
            if (file != null) vm.photos.addPhotos(listOf(file.picked()))
        }
    // 화면 모델이 칸과 요금제를 확인한 뒤 연다고 정하면 한 번 엶
    // 사용자가 연 창과 Plus 권유가 모두 닫힌 뒤에 엶
    val pickToOpen = (state.photoPick as? PhotoPick.Open)?.takeUnless { othersOpen || plusPrompt != null }
    LaunchedEffect(pickToOpen) {
        val open = pickToOpen ?: return@LaunchedEffect
        vm.picks.photoPickOpened()
        when {
            open.source == PhotoSource.CAMERA && cameraAccess.blocked() -> cameraOff = true
            open.source == PhotoSource.CAMERA -> systemDialog.open { camera.launch() }
            else -> systemDialog.open { pick.launch() }
        }
    }
    val openPicker: () -> Unit = remember(vm) { { vm.picks.requestPhotos(PhotoSource.LIBRARY) } }
    val openCamera: () -> Unit = remember(vm) { { vm.picks.requestPhotos(PhotoSource.CAMERA) } }
    val keyScope = rememberCoroutineScope()
    val tools = remember(actions) {
        val input = EditorInput(actions.rich, colors = actions.colors) { endKey -> keyScope.launch(Dispatchers.Main) { endKey() } }
        WriteTools(input, actions.colors) { text, start, end ->
            vm.picks.requestChecklist(ChecklistTarget(text, start, end))
        }
    }
    LaunchedEffect(state.checklistPick) {
        when (val pick = state.checklistPick) {
            is ChecklistPick.Allowed -> {
                tools.applyChecklist(pick.target)
                vm.picks.checklistPickHandled()
            }

            is ChecklistPick.Waiting, is ChecklistPick.Locked, null -> Unit
        }
    }
    // 새 글은 처음 한 번 커서와 키보드를 줌
    // 시트·대화상자가 뜰 때 키보드는 그 부품이 내림(DismissBehindKeyboard)
    // 이어쓰기 시트·권유·창이 덮고 있으면 닫힌 뒤에 줌
    val covered = othersOpen || plusPrompt != null
    // 돌려줄 커서는 시트·권유·창이 덮으면 버림
    LaunchedEffect(covered) {
        if (covered) memory.drop()
    }
    val wantsFocus = !covered && (memory.waiting || (!autoFocused && state.startsWriting))
    val onAutoFocus = {
        memory.settle()
        autoFocused = true
    }
    // 하드웨어 키보드의 Ctrl/⌘+S로 저장
    val keyboard =
        Modifier.onPreviewKeyEvent { event ->
            val save = event.type == KeyEventType.KeyDown && (event.isCtrlPressed || event.isMetaPressed) && event.key == Key.S
            if (save && state.canSave && !state.leaving) vm.save()
            save
        }
    // 사진을 빼면 5초 동안 되돌릴 수 있음(TDS 토스트, 버튼이 있으면 5초)
    // 연달아 빼면 앞 토스트를 걷고 방금 뺀 사진의 토스트를 띄움
    val toast = remember { DiaryToastState() }
    val removedMessage = stringResource(Res.string.write_photo_removed)
    val undoLabel = stringResource(Res.string.write_photo_undo)
    LaunchedEffect(vm) {
        vm.photoRemovals.collectLatest { removed ->
            if (toast.show(removedMessage, undoLabel) == DiaryToastResult.ActionPerformed) vm.photos.undoRemovePhoto(removed)
        }
    }
    val failureMessages = WriteFailure.entries.associateWith { stringResource(it.message) }
    LaunchedEffect(vm) {
        // 연달아 실패하면 마지막 것만
        vm.failures.collectLatest { toast.show(failureMessages.getValue(it)) }
    }
    // 키보드 여백은 안쪽에 둠
    // 바깥에 두면 키보드가 움직이는 프레임마다 제약이 바뀌어 화면 전체를 다시 구성
    BoxWithConstraints(
        modifier
            .then(keyboard)
            .ignoreTouches(state.leaving)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
    ) {
        val wide = maxWidth >= DiaryWriteSize.twoPaneMin
        // 폴더블을 펴거나 태블릿을 돌려 배치가 바뀌어도 읽던 자리 유지
        val bodyScroll = rememberScrollState()
        // 읽기 전에는 위 줄만 그림
        // 빈 내용이 비치지 않고, 버려질 빈 편집기를 건드릴 길도 없음
        val editing = !state.loading && !state.openFailed
        val density = LocalDensity.current
        val height = maxHeight
        val folded = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // iOS는 읽을 때마다 새 객체를 줘서, 그대로 쓰면 화면을 구성할 때마다 아래 상태가 새로 생김
        val keyboardTarget by rememberUpdatedState(imeTarget().exclude(WindowInsets.systemBars))
        // 키보드가 움직이기 시작할 때 바도 같이 움직임
        val barFolded by remember(height, folded, density) {
            derivedStateOf { foldsBar(height, top = folded, keyboard = with(density) { keyboardTarget.getBottom(this).toDp() }) }
        }
        val barShown = animateFloatAsState(if (barFolded) 0f else 1f, tween(DiaryMotion.QUICK_MILLIS), label = "write bar")
        val fits by remember(bodyScroll) { derivedStateOf { bodyScroll.viewportSize == 0 || bodyScroll.maxValue == 0 } }
        DiaryPageScaffold(
            // 본문 위아래 여백이 두 바를 덮으므로 스크롤이 없으면 바 뒤는 빈 바탕
            contentBehindBar = wide || (!state.loading && (!editing || !fits)),
            barShown = { barShown.value },
            bar = { TopRow(state, onClose = vm::close, onDate = { openSheet(Sheet.DateTime) }, onSave = vm::save) },
            floating = {
                Box(Modifier.fillMaxSize().imePadding()) {
                    if (editing) {
                        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = ToolbarGap)) {
                            Box(Modifier.weight(1f).padding(horizontal = DiarySpacing.x3), contentAlignment = Alignment.Center) {
                                tools.Toolbar(
                                    onPhoto = openPicker,
                                    onCamera = openCamera,
                                    modifier = Modifier.widthIn(max = DiaryWriteSize.bodyMax),
                                    photoWaiting = state.photoPick is PhotoPick.Waiting,
                                    checklistWaiting = state.checklistPick is ChecklistPick.Waiting
                                )
                            }
                            if (wide) Spacer(Modifier.width(DiarySpacing.hairline + DiaryWriteSize.sidePanel))
                        }
                    }
                    // 서식 도구 줄 위에 띄움
                    DiaryToastHost(
                        toast,
                        Modifier.align(Alignment.BottomCenter).padding(bottom = ToolbarSpace + DiarySpacing.x3),
                        reduceMotion = rememberReduceMotion()
                    )
                }
            }
        ) { top ->
            Box(Modifier.fillMaxSize().imePadding()) {
                // 읽지 못한 일기는 실패 안내만 둠
                // 빈 일기처럼 보이지 않고, 고른 것이 저장되는 일도 없음
                if (state.openFailed) {
                    Box(Modifier.padding(top = top)) { FailureNotice(state) }
                } else if (editing) {
                    DiaryPageEdge(bodyScroll)
                    val barHeight = { lerp(folded, top, barShown.value) }
                    val viewport =
                        rememberEditorViewport(
                            bodyScroll,
                            DiaryWriteSize.editorScrollMargin,
                            top = { if (barFolded) folded else top },
                            bottom = ToolbarSpace,
                            bar = barHeight
                        )
                    // 폴더블을 펴거나 태블릿을 돌려도 편집기 자리가 같아 커서와 키보드가 남음
                    // 넓은 화면은 옆 칸만 붙임
                    Row(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = if (wide) Alignment.CenterHorizontally else Alignment.Start
                        ) {
                            // 에디터가 스스로 스크롤하면 체크 칸 자리가 글과 어긋나 바깥에서 스크롤
                            EditorScrollArea(viewport, geometry, Modifier.weight(1f).fillMaxWidth().then(tapToWrite)) {
                                // 태블릿 세로 폭에서도 줄이 너무 길어지지 않게
                                Column(Modifier.below(barHeight).widthIn(max = DiaryWriteSize.bodyMax).fillMaxWidth()) {
                                    if (!wide) NarrowAttachments(state, actions, location, openPicker, openSheet)
                                    Editor(
                                        tools.input,
                                        state.leaving,
                                        tools::plainText,
                                        bodyStyle,
                                        editorFocus,
                                        geometry,
                                        viewport,
                                        wantsFocus,
                                        onAutoFocus,
                                        Modifier.fillMaxWidth().onFocusChanged { editorHasFocus = it.hasFocus }
                                    )
                                }
                                Spacer(Modifier.height(ToolbarSpace))
                            }
                            BelowEditor(state) { askDiscardHere = true }
                        }
                        if (wide) {
                            Box(Modifier.width(DiarySpacing.hairline).fillMaxHeight().background(colors.line))
                            SidePanel(
                                state,
                                actions,
                                location,
                                barHeight,
                                onPick = openPicker,
                                onPlace = { openSheet(Sheet.Place) }
                            )
                        }
                    }
                }
            }
        }
    }
    when (sheet) {
        Sheet.Mood ->
            MoodSheet(
                mood = state.mood,
                onMood = vm.fields::selectMood,
                onClear = { vm.fields.selectMood(null) },
                onDismiss = { sheet = null }
            )

        Sheet.Weather ->
            WeatherSheet(
                weather = state.weather,
                autoLine = {
                    WeatherAutoLine(
                        state.autoWeather,
                        state.weatherAuto,
                        onRetry = vm.fields::retryWeather,
                        location = location
                    )
                },
                onWeather = { vm.fields.selectWeather(it, fromSheet = true) },
                onClear = { vm.fields.selectWeather(null) },
                onDismiss = { sheet = null }
            )

        Sheet.Place -> {
            val recentPlaces by vm.recentPlaces.collectAsStateWithLifecycle()
            PlaceSheet(
                initial = state.placeName,
                recent = recentPlaces,
                locating = state.locating,
                found = vm.positioning.placeFound,
                auto = state.autoPlace,
                autoName = state.placeName,
                onType = vm.positioning::placeTyped,
                onLocate = {
                    vm.positioning.askingToLocate()
                    locationAccess.request()
                },
                location = location,
                onDone = {
                    vm.fields.setPlace(it)
                    vm.positioning.stopFindingPlace()
                },
                onDismiss = {
                    vm.positioning.stopFindingPlace()
                    sheet = null
                }
            )
        }

        Sheet.DateTime ->
            DateTimeSheet(state.date, state.time, onDone = { date: LocalDate, time: LocalTime ->
                vm.fields.setDate(date)
                vm.fields.setTime(time)
            }, onDismiss = { sheet = null })

        null -> Unit
    }
    state.resume?.let { offer ->
        ResumeSheet(offer, vm.opening::continueDraft, vm.opening::startFresh, onDiscard = {
            discardOfferKey = offer.key.value
        }, onDismiss = vm.opening::leaveOffer)
    }
    if (askDiscardHere) {
        DiaryDialog(
            title = stringResource(if (state.isEdit) Res.string.write_discard_edit_title else Res.string.write_discard_title),
            message = stringResource(Res.string.write_discard_message),
            confirmLabel = stringResource(Res.string.write_discard_confirm),
            destructive = true,
            onConfirm = {
                askDiscardHere = false
                vm.discard()
            },
            onDismiss = { askDiscardHere = false }
        )
    }
    if (cameraOff) {
        DiaryDialog(
            title = stringResource(Res.string.write_camera_off_title),
            message = stringResource(Res.string.write_camera_off_message),
            confirmLabel = stringResource(Res.string.write_place_settings),
            onConfirm = {
                cameraOff = false
                cameraAccess.openSettings()
            },
            onDismiss = { cameraOff = false }
        )
    }
    if (askDiscard) {
        DiaryDialog(
            title = stringResource(Res.string.write_discard_title),
            message = stringResource(Res.string.write_discard_message),
            confirmLabel = stringResource(Res.string.write_discard_confirm),
            destructive = true,
            onConfirm = {
                discardOfferKey = null
                vm.opening.discardOffered()
            },
            onDismiss = { discardOfferKey = null }
        )
    }
}

/**
 * 본문 아래 실패 안내와 버리기. 있을 때만 떠 있는 도구 줄 높이까지 자리를 차지함
 * 버리기는 쓰는 동안 자리를 차지하지 않게 키보드가 아래 자리를 비웠을 때만 보임
 */
@Composable
private fun BelowEditor(state: WriteUiState, onDiscard: () -> Unit) {
    val discard = state.canDiscard && !imeTakesSpace()
    val photo = photoNotice(state)
    if (!discard && !state.saveFailed && photo == null) return
    Column(Modifier.padding(bottom = ToolbarSpace)) {
        if (photo != null) StickyNotice(photo, failure = state.photoNotice !is PhotoNotice.Limit)
        FailureNotice(state)
        if (discard) DiscardButton(state.isEdit, onClick = onDiscard)
    }
}

@Composable
private fun DiscardButton(isEdit: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        DiaryButton(
            stringResource(if (isEdit) Res.string.write_discard_edit else Res.string.write_discard),
            onClick,
            kind = DiaryButtonKind.QuietText
        )
    }
}

/** 날짜는 화면의 제목. 유리는 닫기와 [저장]에만 둬 세 덩이가 나란히 서지 않음 */
@Composable
internal fun DateTitle(text: String, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .heightIn(min = DiarySpacing.minTouchTarget)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = DiarySpacing.x2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
    ) {
        // 다른 상단 제목처럼 1.3배까지만 커지고, 그래도 넘치면 날짜가 잘리지 않게 먼저 줄임
        val style = DiaryTheme.typography.headline.copy(color = colors.textPrimary).limitFontScale()
        BasicText(
            text,
            Modifier.weight(1f, fill = false),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(style, DATE_MIN_SCALE)
        )
        DiaryIcon(DiaryIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary, size = DiaryIconSize.i16)
    }
}

@Composable
private fun TopRow(state: WriteUiState, onClose: () -> Unit, onDate: () -> Unit, onSave: () -> Unit) {
    val colors = DiaryTheme.colors
    val dateKnown = !state.loading && !state.openFailed
    val dates = rememberDiaryDateFormat()
    val today = rememberToday()
    Layout(
        content = {
            DiaryGlassIconButton(
                DiaryIcons.Close,
                stringResource(Res.string.write_close),
                onClick = onClose,
                // 유리는 터치 칸보다 2씩 작음
                modifier = Modifier.padding(start = LocalScreenGutter.current - DiarySpacing.x0_5)
            )
            // 읽기 전이나 읽지 못하면 날짜를 모름
            // 기본값이 비치거나 이름 없는 버튼으로 읽히지 않게 빈 칸만 둠
            if (dateKnown) {
                // 올해가 아니면 연도까지
                // 요일만 보면 지난해 일기인지 알 수 없음
                DateTitle(
                    if (state.date.year == today.year) dates.dayWithWeekdayCompact(state.date) else dates.fullDateCompact(state.date),
                    onDate
                )
            } else {
                Box(Modifier.heightIn(min = DiarySpacing.minTouchTarget))
            }
            // 저장이 0.3초를 넘기면 [저장] 자리에 점을 띄움(사진을 넣는 중이면 다 들어갈 때까지 기다림)
            // 글자만 회색이 되면 눌렸는지 알기 어려움(스켈레톤과 같은 0.3초 지연)
            var slowSave by remember { mutableStateOf(false) }
            LaunchedEffect(state.saving) {
                slowSave = false
                if (state.saving) {
                    delay(SAVE_PROGRESS_DELAY_MS)
                    slowSave = true
                }
            }
            val canSave = state.canSave && !state.leaving
            DiaryGlassTextButton(
                stringResource(Res.string.write_save),
                onSave,
                Modifier.padding(end = LocalScreenGutter.current),
                tint = if (canSave) colors.accentText else colors.textPrimary,
                emphasized = true,
                enabled = canSave,
                loading = slowSave
            )
        },
        modifier = Modifier.fillMaxWidth().height(DiarySpacing.x14)
    ) { (close, title, save), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val start = close.measure(loose)
        val end = save.measure(loose)
        // 날짜는 화면 가운데
        // 길어서 양옆에 닿으면 남는 쪽으로 밀고, 그래도 모자랄 때만 말줄임
        val gap = DiarySpacing.x2.roundToPx()
        val left = start.width + gap
        val right = constraints.maxWidth - end.width - gap
        val middle = title.measure(loose.copy(maxWidth = (right - left).coerceAtLeast(0)))
        val height = constraints.maxHeight
        layout(constraints.maxWidth, height) {
            start.placeRelative(0, (height - start.height) / 2)
            middle.placeRelative(
                ((constraints.maxWidth - middle.width) / 2).coerceIn(left, maxOf(left, right - middle.width)),
                (height - middle.height) / 2
            )
            end.placeRelative(constraints.maxWidth - end.width, (height - end.height) / 2)
        }
    }
}

@Composable
private fun Chips(state: WriteUiState, autoFilled: Flow<AutoField>, onMood: () -> Unit, onWeather: () -> Unit, onPlace: () -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = LocalScreenGutter.current),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        val mood = state.mood
        DiaryChip(
            text = mood?.let { moodName(it) } ?: stringResource(Res.string.write_mood),
            selected = mood != null,
            onClick = onMood,
            leadingIcon = if (mood == null) DiaryIcons.Smile else null,
            leading = mood?.let { { MoodFace(it, DiaryIconSize.i20) } }
        )
        WeatherChip(state, autoFilled, onWeather)
        PlaceChip(state, autoFilled, onPlace)
    }
}

/** 받는 중이면 글 뒤에 점 세 개, 채우는 순간 톡 */
@Composable
private fun WeatherChip(state: WriteUiState, autoFilled: Flow<AutoField>, onClick: () -> Unit) {
    val weather = state.weather
    val pop = rememberAutoPop(AutoField.WEATHER, autoFilled)
    DiaryChip(
        text = weather?.let { weatherName(it) } ?: stringResource(Res.string.write_weather),
        selected = weather != null,
        onClick = onClick,
        modifier = Modifier.popScale(pop),
        leadingIcon = weather?.icon() ?: DiaryIcons.WeatherSunny,
        trailing = if (state.autoWeather == AutoSlot.Finding) ({ AutoFindingDots() }) else null
    )
}

@Composable
private fun PlaceChip(state: WriteUiState, autoFilled: Flow<AutoField>, onClick: () -> Unit, fitVisible: Boolean = false) {
    val pop = rememberAutoPop(AutoField.PLACE, autoFilled)
    DiaryChip(
        text = state.placeName.ifEmpty { stringResource(Res.string.write_place) },
        selected = state.placeName.isNotEmpty(),
        onClick = onClick,
        modifier = Modifier.popScale(pop),
        leadingIcon = DiaryIcons.Pin,
        trailing = if (state.autoPlace == AutoSlot.Finding) ({ AutoFindingDots() }) else null,
        fitVisible = fitVisible
    )
}

/** 사진 줄 곁의 안내. 사진을 못 넣은 까닭은 [photoNotice] */
@Composable
private fun Notices(state: WriteUiState, modifier: Modifier = Modifier) {
    val message =
        when {
            state.addingPhotos -> Res.string.write_adding_photos
            state.entryChanged -> Res.string.write_entry_changed
            else -> return
        }
    DiaryNotice(stringResource(message), modifier, icon = DiaryIcons.Info)
}

/** 사진을 못 넣은 까닭. 더 넣을 수 있는 길이 있으면 시트로 알림(Figma P3) */
@Composable
private fun photoNotice(state: WriteUiState): String? = when (val notice = state.photoNotice) {
    is PhotoNotice.Limit -> if (notice.canUpgrade) null else stringResource(Res.string.write_photo_limit, notice.limit)
    PhotoNotice.NoSpace -> stringResource(Res.string.write_photo_no_space)
    PhotoNotice.Unreadable -> stringResource(Res.string.write_photo_unreadable)
    PhotoNotice.Failed -> stringResource(Res.string.write_photo_add_failed)
    PhotoNotice.SomeFailed -> stringResource(Res.string.write_photo_add_some_failed)
    null -> null
}

/** 불러오기 실패는 쓸 내용이 없어 위 줄 바로 아래에 이것만 그림 */
@Composable
private fun FailureNotice(state: WriteUiState) {
    val message =
        when {
            state.openFailed -> Res.string.write_open_failed
            state.saveFailed -> Res.string.write_save_failed
            else -> return
        }
    StickyNotice(stringResource(message), failure = true)
}

/** 저장하지 못했거나 사진을 못 넣은 것은 글이 길어도 보이게 스크롤 밖 도구 줄 위에 둠 */
@Composable
private fun StickyNotice(text: String, failure: Boolean) {
    DiaryNotice(
        text,
        Modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x2),
        icon = DiaryIcons.Info,
        failure = failure
    )
}

/**
 * 본문 초점과 화면 키보드 보임을 [memory]에 기록
 * 키보드 보임을 이 안에서만 읽어 쓰기 화면 전체를 다시 그리지 않음
 * 효과 안에서만 기록해 없어지는 화면이 잃는 초점은 남지 않음
 */
@Composable
private fun RememberWriting(memory: WritingMemory, focused: () -> Boolean) {
    val imeVisible = imeVisible()
    val hasFocus = focused()
    LaunchedEffect(hasFocus, imeVisible) { memory.update(hasFocus, imeVisible) }
}

/** 좁은 화면에서 본문 위에 두는 첨부 칩·사진 줄·안내 */
@Composable
private fun NarrowAttachments(
    state: WriteUiState,
    actions: WriteActions,
    location: LocationFix,
    onPick: () -> Unit,
    openSheet: (Sheet) -> Unit
) {
    Column {
        val gutter = Modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x2)
        Chips(
            state,
            actions.viewModel.autoFilled,
            onMood = { openSheet(Sheet.Mood) },
            onWeather = { openSheet(Sheet.Weather) },
            onPlace = { openSheet(Sheet.Place) }
        )
        // 칩과 팁 사이 12, 팁과 본문 글자 윗면 사이 12(`docs/design.md` 쓰기 칩 줄 아래 맥락 팁)
        // 칩의 누르는 칸이 보이는 칩보다 위아래 8 크고, 본문 줄 높이 위 여백이 6이라 그만큼 뺌
        AutoTip(
            state,
            actions,
            location,
            Modifier.padding(
                start = LocalScreenGutter.current,
                end = LocalScreenGutter.current,
                top = DiarySpacing.x1,
                bottom = DiarySpacing.x1_5
            )
        )
        if (state.photos.isNotEmpty()) PhotoRow(state, actions, onPick = onPick)
        PhotoReorderTip(state, gutter)
        Notices(state, gutter)
    }
}

/** 저장하거나 닫는 동안 누름을 받지 않음. 글을 저장한 뒤 바꾼 것은 남지 않음 */
internal fun Modifier.ignoreTouches(ignore: Boolean): Modifier = if (!ignore) {
    this
} else {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

@Composable
private fun Editor(
    input: EditorInput,
    readOnly: Boolean,
    plain: () -> String,
    style: TextStyle,
    focus: FocusRequester,
    geometry: EditorGeometry,
    viewport: EditorViewport,
    wantsFocus: Boolean,
    onAutoFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = input.state
    val colors = DiaryTheme.colors
    // 편집기는 화면 배치 단계에 만들어져 바깥에서 초점을 주면 붙기 전일 수 있음
    // 본문 입력칸은 초점을 받으면 키보드를 열어 따로 열기를 요청하지 않음
    val currentOnAutoFocus by rememberUpdatedState(onAutoFocus)
    val reveal = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(wantsFocus) {
        if (wantsFocus) {
            focus.requestFocus()
            // 외장 키보드를 쓰면 본문 칸이 줄지 않아, 회전한 뒤 커서가 화면 밖에 남을 수 있음
            scope.launch { reveal.showCaret(input, viewport) }
            currentOnAutoFocus()
        }
    }
    // 글자마다 편집기 전체를 다시 그리지 않게 비었는지와 체크리스트 항목이 바뀔 때만 읽음
    val empty by remember(state) { derivedStateOf { state.annotatedString.isEmpty() } }
    val checklistText by remember(state, plain) { derivedStateOf(SameChecklist) { plain() } }
    Box(modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3)) {
        val hint = stringResource(Res.string.write_hint)
        // 낭독기는 입력칸의 이름으로 읽음
        if (empty) BasicText(hint, Modifier.clearAndSetSemantics {}, style = style.copy(color = colors.placeholder))
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val touch = with(LocalDensity.current) { DiarySpacing.minTouchTarget.toPx() }
        // 저장하거나 닫는 동안 바꾼 체크는 남지 않아 체크 동작을 뺌
        val actions =
            if (readOnly) {
                emptyList()
            } else {
                checklistActions(checklistText) { item, _ -> state.applyEdit(Checklist.toggle(state.toText(), item.start)) }
            }
        DiaryRichEditor(
            input = input,
            readOnly = readOnly,
            modifier =
                Modifier
                    // 최소 높이를 두지 않음. 빈 곳 누르기는 바깥 스크롤 칸(tapToWrite)이 받음
                    .fillMaxWidth()
                    .followCaret(viewport, geometry, input, reveal)
                    .focusRequester(focus)
                    .fieldName(hint) { empty }
                    .semantics { customActions = actions }
                    .checklistMarks(plain, { layout }, hidden = input::hidden)
                    .pointerInput(state) {
                        // 표시를 누르면 커서를 옮기지 않고 체크만 바꿈
                        // 글자를 누르면 평소처럼 커서가 감
                        awaitEachGesture {
                            val down = awaitFirstDown(pass = PointerEventPass.Initial)
                            val text = state.toText()
                            val start =
                                layout?.checkLineAt(down.position, touch, text, editing = true, input.hidden) ?: return@awaitEachGesture
                            down.consume()
                            val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
                            up.consume()
                            state.applyEdit(Checklist.toggle(state.toText(), start))
                        }
                    },
            textStyle = style.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accentIcon),
            onTextLayout = {
                layout = it
                geometry.layout = it
            }
        )
    }
}

/** 체크리스트 항목이 같으면 같은 글로 침 */
private object SameChecklist : SnapshotMutationPolicy<String> {
    override fun equivalent(a: String, b: String): Boolean = Checklist.items(a) == Checklist.items(b)
}

internal val WriteFailure.message: StringResource
    get() =
        when (this) {
            WriteFailure.PHOTO_REMOVE -> Res.string.write_photo_remove_failed
            WriteFailure.PHOTO_UNDO -> Res.string.write_photo_undo_failed
            WriteFailure.PHOTO_MOVE -> Res.string.write_photo_move_failed
            WriteFailure.CONTINUE -> Res.string.write_continue_failed
            WriteFailure.DISCARD -> Res.string.write_discard_failed
            WriteFailure.CLOSE -> Res.string.write_close_failed
        }

internal fun RichTextState.applyEdit(edit: ChecklistEdit) = applyEdits(listOf(edit))

/**
 * 뒤에서부터 온 [edits]로 글을 바꿈. 커서와 고른 범위는 같은 글을 가리키게 옮김
 * 표시를 바꾸면 지우기와 넣기 두 번이라, 묶지 않으면 되돌릴 때 표시가 빠진 줄이 남음
 */
@OptIn(ExperimentalRichTextApi::class)
internal fun RichTextState.applyEdits(edits: List<ChecklistEdit>) {
    if (edits.isEmpty()) return
    val picked = selection
    history.group {
        // 고른 채로 그 안을 바꾸면 라이브러리가 고른 글 전체를 첫 글자의 서식으로 맞춤
        if (!picked.collapsed) selection = TextRange(edits.first().start)
        for (edit in edits) {
            when {
                edit.start == edit.end -> addTextAtIndex(edit.start, edit.text)
                edit.text.isEmpty() -> removeTextRange(TextRange(edit.start, edit.end))
                else -> replaceTextRange(TextRange(edit.start, edit.end), edit.text)
            }
        }
    }
    val moved = edits.fold(picked) { at, edit -> TextRange(edit.shifted(at.start), edit.shifted(at.end)) }
    if (selection != moved) selection = moved
}

/** 칩 줄 아래 자동 입력 팁. 처음 알리기와 권한 꺼짐은 함께 뜨지 않음 */
@Composable
private fun AutoTip(state: WriteUiState, actions: WriteActions, location: LocationFix, modifier: Modifier = Modifier) {
    AutoTipRow(
        state.autoTip,
        location,
        onTurnOn = actions.onConvenience,
        onClose = actions.viewModel.fields::closeAutoTip,
        modifier = modifier
    )
}

/** 넓은 화면 옆 칸: 기분, 날씨, 장소, 사진. 폰 칩 줄과 같은 순서(Figma "S2 · 태블릿") */
@Composable
private fun SidePanel(
    state: WriteUiState,
    actions: WriteActions,
    location: LocationFix,
    barHeight: () -> Dp,
    onPick: () -> Unit,
    onPlace: () -> Unit
) {
    val vm = actions.viewModel
    val scroll = rememberScrollState()
    DiaryPageEdge(scroll)
    Column(
        Modifier
            .width(DiaryWriteSize.sidePanel)
            .fillMaxHeight()
            .verticalScroll(scroll)
            .below(barHeight)
            .padding(DiarySpacing.x6),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x6)
    ) {
        AutoTip(state, actions, location)
        Section(stringResource(Res.string.write_mood)) { MoodGrid(state.mood, vm.fields::selectMood) }
        Section(stringResource(Res.string.write_weather)) {
            WeatherGrid(state.weather, vm.fields::selectWeather)
            WeatherAutoLine(
                state.autoWeather,
                state.weatherAuto,
                onRetry = vm.fields::retryWeather,
                location = location
            )
        }
        Section(stringResource(Res.string.write_place)) { PlaceChip(state, vm.autoFilled, onPlace, fitVisible = true) }
        Section(stringResource(Res.string.write_add_photo)) {
            PhotoRow(state, actions, onPick, inset = null)
            PhotoReorderTip(state)
        }
        Notices(state)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
        BasicText(title, style = DiaryTheme.typography.label.copy(color = DiaryTheme.colors.textSecondary))
        content()
    }
}

/** 상단 바만큼 위를 비움. 바가 접히면 내용도 그만큼 올라감. [barHeight]는 배치 단계에서만 읽음 */
internal fun Modifier.below(barHeight: () -> Dp) = layout { content, constraints ->
    val top = barHeight().roundToPx()
    val placed = content.measure(constraints.offset(vertical = -top))
    layout(placed.width, placed.height + top) { placed.place(0, top) }
}

/**
 * 낮은 화면에서 키보드가 올라와 바와 도구 줄 사이에 쓰는 줄이 들어갈 자리가 없는지
 * 외장 키보드를 쓸 때 나오는 얇은 도구 막대는 자리가 남아 바를 그대로 둠
 * [height]는 아래 시스템 바를 뺀 화면 높이, [keyboard]도 그만큼 뺀 높이
 */
internal fun foldsBar(height: Dp, top: Dp, keyboard: Dp): Boolean {
    if (height >= DiaryWriteSize.barRoomMin || keyboard <= Dp.Hairline) return false
    val room = height - keyboard - top - DiarySpacing.x14 - ToolbarSpace
    return room < DiaryWriteSize.editorScrollMargin
}

/** 떠 있는 도구 줄과 화면 아래 사이 */
private val ToolbarGap = DiarySpacing.x2

/** 본문 아래를 비우는 높이. 도구 줄과 그 위아래 틈 */
private val ToolbarSpace = DiaryWriteSize.toolbar + ToolbarGap * 2

/** 한 번에 읽는 조각 크기 */
private const val PHOTO_CHUNK = 64 * 1024

// 원본을 통째로 메모리에 올리지 않고 조각으로 넘김
// 수십 MB 사진 여러 장을 고르면 메모리가 모자람
private fun PlatformFile.picked() = PickedImage { write ->
    source().buffered().use { source ->
        val chunk = ByteArray(PHOTO_CHUNK)
        while (true) {
            val read = source.readAtMostTo(chunk)
            if (read < 0) break
            write(chunk, read)
        }
    }
}

/** 화면 모델이 띄우는 Plus 권유. 한 번에 한 장이고 사진 한도가 먼저 */
private sealed interface PlusPrompt {
    data class PhotoLimit(val limit: Int) : PlusPrompt

    data object Checklist : PlusPrompt
}

private fun plusPromptOf(state: WriteUiState): PlusPrompt? {
    val photo = (state.photoNotice as? PhotoNotice.Limit)?.takeIf { it.canUpgrade }
    val pick = state.checklistPick
    return when {
        photo != null -> PlusPrompt.PhotoLimit(photo.limit)
        pick is ChecklistPick.Locked -> PlusPrompt.Checklist
        else -> null
    }
}

/** "Enregistrer"처럼 긴 [저장] 옆에서 큰 글자의 지난해 날짜까지 들어가는 끝 */
private const val DATE_MIN_SCALE = 0.5f
