package org.sjhstudio.diary.feature.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.size
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryActionScroll
import org.sjhstudio.diary.core.designsystem.component.DiaryBackHandler
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryDialog
import org.sjhstudio.diary.core.designsystem.component.DiaryNote
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteBox
import org.sjhstudio.diary.core.designsystem.component.DiaryNotice
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiaryResultHeader
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.ProvideTopBarBack
import org.sjhstudio.diary.core.designsystem.component.revealWhenShown
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.fileStamp
import org.sjhstudio.diary.core.ui.KeepScreenOn
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.sizeText
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.file_action
import org.sjhstudio.diary.feature.backup.resources.file_body
import org.sjhstudio.diary.feature.backup.resources.file_body_empty
import org.sjhstudio.diary.feature.backup.resources.file_body_entries
import org.sjhstudio.diary.feature.backup.resources.file_create_failed
import org.sjhstudio.diary.feature.backup.resources.file_create_no_room
import org.sjhstudio.diary.feature.backup.resources.file_create_no_space
import org.sjhstudio.diary.feature.backup.resources.file_create_occupied
import org.sjhstudio.diary.feature.backup.resources.file_done
import org.sjhstudio.diary.feature.backup.resources.file_made
import org.sjhstudio.diary.feature.backup.resources.file_move_body
import org.sjhstudio.diary.feature.backup.resources.file_move_title
import org.sjhstudio.diary.feature.backup.resources.file_name
import org.sjhstudio.diary.feature.backup.resources.file_place_action
import org.sjhstudio.diary.feature.backup.resources.file_place_body
import org.sjhstudio.diary.feature.backup.resources.file_place_title
import org.sjhstudio.diary.feature.backup.resources.file_read_failed
import org.sjhstudio.diary.feature.backup.resources.file_read_needs_update
import org.sjhstudio.diary.feature.backup.resources.file_read_no_space
import org.sjhstudio.diary.feature.backup.resources.file_read_no_space_plain
import org.sjhstudio.diary.feature.backup.resources.file_read_unreadable
import org.sjhstudio.diary.feature.backup.resources.file_saved_body
import org.sjhstudio.diary.feature.backup.resources.file_saved_title
import org.sjhstudio.diary.feature.backup.resources.file_stop_action
import org.sjhstudio.diary.feature.backup.resources.file_stop_body
import org.sjhstudio.diary.feature.backup.resources.file_stop_title
import org.sjhstudio.diary.feature.backup.resources.file_title
import org.sjhstudio.diary.feature.backup.resources.file_top
import org.sjhstudio.diary.feature.backup.resources.file_trust_body
import org.sjhstudio.diary.feature.backup.resources.file_trust_title
import org.sjhstudio.diary.feature.backup.resources.file_write_failed
import org.sjhstudio.diary.feature.backup.resources.file_write_failed_removed
import org.sjhstudio.diary.feature.backup.resources.file_writing
import org.sjhstudio.diary.feature.backup.resources.restore_count_entries
import org.sjhstudio.diary.feature.backup.resources.restore_count_photos
import org.sjhstudio.diary.feature.backup.resources.restore_failed_busy_body

/**
 * 파일로 백업하기(Figma "파일로 백업하기 (B8)")
 * 저장 위치는 사용자가 시스템 창에서 고름
 */
@Composable
fun FileBackupRoute(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<FileBackupViewModel>()
    val estimate by viewModel.estimate.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val makeFile = rememberMakeFile(viewModel, state as? FileBackupUi.Made)
    // 뒤로 가면 만들기를 멈춤. 모르고 멈추지 않게 한 번 물음
    var asking by rememberSaveable { mutableStateOf(false) }
    val writing = state is FileBackupUi.Writing
    DiaryBackHandler(enabled = writing) { asking = true }
    LaunchedEffect(writing) { if (!writing) asking = false }
    if (asking && writing) {
        DiaryDialog(
            title = stringResource(Res.string.file_stop_title),
            confirmLabel = stringResource(Res.string.file_stop_action),
            onConfirm = {
                asking = false
                viewModel.stop()
                onBack()
            },
            onDismiss = { asking = false },
            message = stringResource(Res.string.file_stop_body),
            destructive = true
        )
    }
    FileBackupScreen(
        estimate,
        state,
        onMake = { scope.launch { makeFile(getString(Res.string.file_name, fileStamp())) } },
        // 다 끝났으니 닫음. 상태를 먼저 지우면 밀려 나가는 동안 만들기 화면이 보임
        onDone = onBack,
        onBack = { if (writing) asking = true else onBack() },
        modifier = modifier
    )
}

@Composable
fun FileBackupScreen(
    estimate: BundleEstimate?,
    state: FileBackupUi,
    onMake: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 만들기 시작한 뒤에는 멈추거나 나갈 단추가 있어야 함
    val started = state !is FileBackupUi.Idle && state !is FileBackupUi.WriteFailed
    DiaryPageScaffold(
        bar = {
            ProvideTopBarBack(moved = started) {
                DiaryTopBar(stringResource(Res.string.file_top), onBack = onBack)
            }
        },
        modifier = modifier
    ) { top ->
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxSize()) {
            when (state) {
                is FileBackupUi.Saved -> Saved(state, top, onDone)
                else -> Start(estimate, state, top, onMake)
            }
        }
    }
}

@Composable
private fun ColumnScope.Start(estimate: BundleEstimate?, state: FileBackupUi, top: Dp, onMake: () -> Unit) {
    DiaryActionScroll(
        bottom = {
            if (state is FileBackupUi.Writing) {
                KeepScreenOn()
                Caption(Res.string.file_writing)
                DiaryProgressBar(state.done.toFloat() / state.total.coerceAtLeast(1))
            } else {
                val made = state is FileBackupUi.Made
                if (made) Caption(Res.string.file_made, TextAlign.Center)
                DiaryButton(
                    stringResource(if (made) Res.string.file_place_action else Res.string.file_action),
                    onMake,
                    Modifier.fillMaxWidth(),
                    size = DiaryButtonSize.XLarge,
                    enabled = estimate?.entries != 0
                )
            }
        },
        top = top,
        bottomAlignment = if (state is FileBackupUi.Writing) Alignment.Start else Alignment.CenterHorizontally
    ) {
        DiaryResultHeader(DiaryIcons.Package, stringResource(Res.string.file_title), description = estimate?.let { bodyOf(it) }.orEmpty())
        Column(Modifier.padding(horizontal = LocalScreenGutter.current), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)) {
            DiaryNoteBox(
                listOf(
                    DiaryNote(
                        DiaryIcons.FolderOpen,
                        stringResource(Res.string.file_place_title),
                        stringResource(Res.string.file_place_body)
                    ),
                    DiaryNote(DiaryIcons.Smartphone, stringResource(Res.string.file_move_title), stringResource(Res.string.file_move_body)),
                    DiaryNote(
                        DiaryIcons.ShieldCheck,
                        stringResource(Res.string.file_trust_title),
                        stringResource(Res.string.file_trust_body)
                    )
                )
            )
            if (state is FileBackupUi.WriteFailed) {
                DiaryNotice(stringResource(state.file.message()), Modifier.revealWhenShown(), failure = true)
            }
        }
    }
}

@Composable
private fun Caption(text: StringResource, align: TextAlign = TextAlign.Start) {
    PhraseText(stringResource(text), style = DiaryTheme.typography.caption.copy(color = DiaryTheme.colors.textSecondary, textAlign = align))
}

@Composable
private fun ColumnScope.Saved(saved: FileBackupUi.Saved, top: Dp, onDone: () -> Unit) {
    DiaryActionScroll(
        bottom = {
            DiaryButton(stringResource(Res.string.file_done), onDone, Modifier.fillMaxWidth(), size = DiaryButtonSize.XLarge)
        },
        top = top
    ) {
        Spacer(Modifier.height(DiarySpacing.x10))
        DiaryResultHeader(
            DiaryIcons.CircleCheck,
            stringResource(Res.string.file_saved_title),
            description = stringResource(Res.string.file_saved_body)
        )
        // 파일 이름은 설명 글과 섞이지 않게 따로 둠
        // 파일 앱에서 찾을 때 이 줄을 봄
        DiaryNoteBox(
            listOf(
                if (saved.name.isBlank()) {
                    DiaryNote(DiaryIcons.Download, sizeText(saved.bytes), null)
                } else {
                    DiaryNote(DiaryIcons.Download, saved.name, sizeText(saved.bytes))
                }
            ),
            Modifier.padding(horizontal = LocalScreenGutter.current)
        )
    }
}

@Composable
internal fun readFailedText(failed: FileRestoreUi.Failed): String = when (failed.reason) {
    RestoreFailure.NEEDS_UPDATE -> stringResource(Res.string.file_read_needs_update)

    RestoreFailure.BUSY -> stringResource(Res.string.restore_failed_busy_body)

    RestoreFailure.UNREADABLE -> stringResource(Res.string.file_read_unreadable)

    RestoreFailure.NO_SPACE ->
        if (failed.bytesShort > 0) {
            stringResource(Res.string.file_read_no_space, sizeText(failed.bytesShort))
        } else {
            stringResource(Res.string.file_read_no_space_plain)
        }

    else -> stringResource(Res.string.file_read_failed)
}

private fun UnfinishedFile.message(): StringResource = when (this) {
    UnfinishedFile.NOT_STARTED -> Res.string.file_create_failed
    UnfinishedFile.OCCUPIED -> Res.string.file_create_occupied
    UnfinishedFile.NO_SPACE -> Res.string.file_create_no_space
    UnfinishedFile.NO_ROOM -> Res.string.file_create_no_room
    UnfinishedFile.REMOVED -> Res.string.file_write_failed_removed
    UnfinishedFile.LEFT -> Res.string.file_write_failed
}

/** 크기를 알려 주지 않는 저장소도 있음 */
internal fun PlatformFile.sizeOrNull(): Long? = try {
    size().takeIf { it > 0 }
} catch (_: Exception) {
    null
}

@Composable
private fun bodyOf(estimate: BundleEstimate): String {
    val entries = pluralStringResource(Res.plurals.restore_count_entries, estimate.entries, estimate.entries.grouped())
    val photos = pluralStringResource(Res.plurals.restore_count_photos, estimate.photos, estimate.photos.grouped())
    val size = sizeText(estimate.bytes)
    return when {
        estimate.entries == 0 -> stringResource(Res.string.file_body_empty)
        estimate.photos == 0 -> stringResource(Res.string.file_body_entries, entries, size)
        else -> stringResource(Res.string.file_body, entries, photos, size)
    }
}
