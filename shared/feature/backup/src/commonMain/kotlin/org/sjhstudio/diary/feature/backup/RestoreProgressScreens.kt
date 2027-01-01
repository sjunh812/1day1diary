package org.sjhstudio.diary.feature.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.designsystem.component.DiaryActionBar
import org.sjhstudio.diary.core.designsystem.component.DiaryActionScroll
import org.sjhstudio.diary.core.designsystem.component.DiaryBackHandler
import org.sjhstudio.diary.core.designsystem.component.DiaryBadgeTone
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryNote
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteBox
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsRow
import org.sjhstudio.diary.core.designsystem.component.DiaryStatusBox
import org.sjhstudio.diary.core.designsystem.component.DiaryValueRow
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.PhotoStop
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.ui.KeepScreenOn
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.rememberNotificationAccess
import org.sjhstudio.diary.core.ui.rememberOpenLink
import org.sjhstudio.diary.core.ui.workContinuesInBackground
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.restore_contact
import org.sjhstudio.diary.feature.backup.resources.restore_done_added
import org.sjhstudio.diary.feature.backup.resources.restore_done_also_updated
import org.sjhstudio.diary.feature.backup.resources.restore_done_body
import org.sjhstudio.diary.feature.backup.resources.restore_done_nothing
import org.sjhstudio.diary.feature.backup.resources.restore_done_photos
import org.sjhstudio.diary.feature.backup.resources.restore_done_trash
import org.sjhstudio.diary.feature.backup.resources.restore_done_updated
import org.sjhstudio.diary.feature.backup.resources.restore_failed_busy_body
import org.sjhstudio.diary.feature.backup.resources.restore_failed_busy_title
import org.sjhstudio.diary.feature.backup.resources.restore_failed_gone_body
import org.sjhstudio.diary.feature.backup.resources.restore_failed_gone_title
import org.sjhstudio.diary.feature.backup.resources.restore_failed_mismatch_body
import org.sjhstudio.diary.feature.backup.resources.restore_failed_mismatch_title
import org.sjhstudio.diary.feature.backup.resources.restore_failed_other_body
import org.sjhstudio.diary.feature.backup.resources.restore_failed_other_title
import org.sjhstudio.diary.feature.backup.resources.restore_failed_space_body
import org.sjhstudio.diary.feature.backup.resources.restore_failed_space_title
import org.sjhstudio.diary.feature.backup.resources.restore_fetching_body
import org.sjhstudio.diary.feature.backup.resources.restore_legacy_gaps
import org.sjhstudio.diary.feature.backup.resources.restore_legacy_gaps_body
import org.sjhstudio.diary.feature.backup.resources.restore_legacy_same_time
import org.sjhstudio.diary.feature.backup.resources.restore_legacy_same_time_body
import org.sjhstudio.diary.feature.backup.resources.restore_lock_action
import org.sjhstudio.diary.feature.backup.resources.restore_lock_body
import org.sjhstudio.diary.feature.backup.resources.restore_lock_title
import org.sjhstudio.diary.feature.backup.resources.restore_merging_body
import org.sjhstudio.diary.feature.backup.resources.restore_needs_update
import org.sjhstudio.diary.feature.backup.resources.restore_needs_update_body
import org.sjhstudio.diary.feature.backup.resources.restore_no_mail
import org.sjhstudio.diary.feature.backup.resources.restore_note_both
import org.sjhstudio.diary.feature.backup.resources.restore_note_both_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_missing
import org.sjhstudio.diary.feature.backup.resources.restore_note_missing_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_original
import org.sjhstudio.diary.feature.backup.resources.restore_note_original_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_pending
import org.sjhstudio.diary.feature.backup.resources.restore_note_pending_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_pending_file_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_pending_space_body
import org.sjhstudio.diary.feature.backup.resources.restore_note_unrepaired
import org.sjhstudio.diary.feature.backup.resources.restore_note_unrepaired_body
import org.sjhstudio.diary.feature.backup.resources.restore_photo_progress
import org.sjhstudio.diary.feature.backup.resources.restore_pick_other
import org.sjhstudio.diary.feature.backup.resources.restore_replaced_body
import org.sjhstudio.diary.feature.backup.resources.restore_replaced_title
import org.sjhstudio.diary.feature.backup.resources.restore_retry
import org.sjhstudio.diary.feature.backup.resources.restore_running_note
import org.sjhstudio.diary.feature.backup.resources.restore_running_note_open
import org.sjhstudio.diary.feature.backup.resources.restore_running_note_quiet
import org.sjhstudio.diary.feature.backup.resources.restore_running_title
import org.sjhstudio.diary.feature.backup.resources.restore_see_entries
import org.sjhstudio.diary.feature.backup.resources.restore_start
import org.sjhstudio.diary.feature.backup.resources.restore_unit_entries
import org.sjhstudio.diary.feature.backup.resources.restore_unit_photos
import org.sjhstudio.diary.feature.backup.resources.restore_update_in_store
import org.sjhstudio.diary.feature.backup.resources.restore_value_entries
import org.sjhstudio.diary.feature.backup.resources.restore_value_merged
import org.sjhstudio.diary.feature.backup.resources.restore_value_photo
import org.sjhstudio.diary.feature.backup.resources.restore_waiting_body

// 복원 진행·결과·실패 화면

/**
 * 복원하는 중과 결과(Figma B5, B6)
 * 뒤로 가면 멈추지 않고 홈으로 감
 * 나간 뒤에 나온 결과는 앱 틀의 토스트로 다시 알림([RestoreResultNotice])
 */
@Composable
fun RestoreProgressRoute(onHome: () -> Unit, onLock: () -> Unit, onPickOther: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<RestoreProgressViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 결과를 닫으면 상태가 비는데, 밀려 나가는 동안 빈 화면이 되지 않게 마지막 화면을 그대로 그림
    val held = remember { HeldState() }
    val shown = if (state == RestoreState.Idle) held.last else state.also { held.last = it }
    var leaving by remember { mutableStateOf(false) }
    val finish = {
        leaving = true
        onHome()
        viewModel.dismiss()
    }
    val access = rememberNotificationAccess()
    // 받을 사진이 있을 때 한 번 물음. 앱을 나가도 끝나면 알리려는 것이라 바로 끝나는 복원에서는 묻지 않음
    // 거절해도 복원은 그대로 실행
    val fetching = (state as? RestoreState.FetchingPhotos)?.let { it.total > 0 } == true
    LaunchedEffect(access, fetching) { if (fetching) access.askInContext() }
    val home by rememberUpdatedState(onHome)
    // 할 일 없이 열렸을 때만 바로 나감. 결과를 닫아 비었을 때는 이미 나가는 중
    LaunchedEffect(state) { if (state == RestoreState.Idle && !leaving) home() }
    DiaryBackHandler(onBack = if (state is RestoreState.Done) finish else onHome)
    val updates = koinInject<AppUpdateRepository>()
    RestoreProgressScreen(shown, onHome, finish, onLock, viewModel::retry, onPickOther, modifier, onUpdate = updates::openStorePage)
}

/** 나가는 동안 그릴 마지막 상태. 그리기 상태가 아니라 다시 그리지 않음 */
private class HeldState {
    var last: RestoreState = RestoreState.Idle
}

@Composable
fun RestoreProgressScreen(
    state: RestoreState,
    onSeeEntries: () -> Unit,
    onStart: () -> Unit,
    onLock: () -> Unit,
    onRetry: () -> Unit,
    onPickOther: () -> Unit,
    modifier: Modifier = Modifier,
    onUpdate: () -> Unit = {}
) {
    Box(modifier.fillMaxSize().background(DiaryTheme.colors.canvas).statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxSize()) {
            when (state) {
                RestoreState.Idle -> Unit
                RestoreState.WaitingForBackup -> Running(null, onSeeEntries, Res.string.restore_waiting_body)
                RestoreState.Merging -> Running(null, onSeeEntries, Res.string.restore_merging_body)
                is RestoreState.FetchingPhotos -> Running(state, onSeeEntries, Res.string.restore_fetching_body)
                is RestoreState.Done -> Result(state.result, onLock, onStart)
                is RestoreState.Failed -> Failure(state.reason, onRetry, onPickOther, onUpdate)
            }
        }
    }
}

@Composable
internal fun ColumnScope.Running(photos: RestoreState.FetchingPhotos?, onSeeEntries: () -> Unit, body: StringResource) {
    // 화면이 꺼지면 iOS에서는 받기가 멈춤
    KeepScreenOn()
    DiaryActionScroll(
        bottom = {
            if (photos != null) {
                DiaryButton(
                    stringResource(Res.string.restore_see_entries),
                    onSeeEntries,
                    Modifier.fillMaxWidth(),
                    size = DiaryButtonSize.XLarge,
                    kind = DiaryButtonKind.Secondary
                )
            }
        },
        // 사진을 받기 전에 앱이 꺼지면 이어 받을 것이 없음
        note = when {
            photos == null -> null
            !workContinuesInBackground -> stringResource(Res.string.restore_running_note_open)
            notificationsAllowed() -> stringResource(Res.string.restore_running_note)
            else -> stringResource(Res.string.restore_running_note_quiet)
        }
    ) {
        Spacer(Modifier.height(DiarySpacing.x10))
        Hero(
            DiaryIcons.Restore,
            stringResource(Res.string.restore_running_title),
            stringResource(body),
            fill = false
        )
        if (photos != null) {
            ValueGroup(Modifier.padding(horizontal = LocalScreenGutter.current)) {
                DiaryProgressBar(if (photos.total > 0) photos.done.toFloat() / photos.total else 1f)
                Spacer(Modifier.height(DiarySpacing.x3))
                DiaryValueRow(
                    stringResource(Res.string.restore_value_entries),
                    stringResource(
                        Res.string.restore_value_merged,
                        pluralStringResource(Res.plurals.restore_unit_entries, photos.entries, photos.entries.grouped())
                    )
                )
                DiaryValueRow(
                    stringResource(Res.string.restore_value_photo),
                    stringResource(
                        Res.string.restore_photo_progress,
                        photos.done.grouped(),
                        pluralStringResource(Res.plurals.restore_unit_photos, photos.total, photos.total.grouped())
                    )
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.Result(result: RestoreResult, onLock: () -> Unit, onStart: () -> Unit) {
    val notes = resultNotes(result)
    // 덧붙일 안내가 없으면 다른 완료 화면처럼 가운데에
    val start: @Composable ColumnScope.() -> Unit = {
        DiaryButton(stringResource(Res.string.restore_start), onStart, Modifier.fillMaxWidth(), size = DiaryButtonSize.XLarge)
    }
    if (notes.isEmpty() && !result.lockWasOn) {
        Hero(DiaryIcons.CircleCheck, resultTitle(result), resultBody(result))
        DiaryActionBar(content = start)
    } else {
        DiaryActionScroll(bottom = start) { ResultNotes(result, notes, onLock) }
    }
}

@Composable
private fun ColumnScope.ResultNotes(result: RestoreResult, notes: List<DiaryNote>, onLock: () -> Unit) {
    Spacer(Modifier.height(DiarySpacing.x10))
    Hero(DiaryIcons.CircleCheck, resultTitle(result), resultBody(result), fill = false)
    Column(Modifier.padding(horizontal = LocalScreenGutter.current), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)) {
        DiaryNoteBox(notes)
        if (result.lockWasOn) {
            DiaryStatusBox(
                DiaryIcons.Lock,
                stringResource(Res.string.restore_lock_title),
                stringResource(Res.string.restore_lock_body),
                actionLabel = stringResource(Res.string.restore_lock_action),
                onAction = onLock
            )
        }
    }
}

@Composable
internal fun resultTitle(result: RestoreResult): String = when {
    result.replaced -> stringResource(Res.string.restore_replaced_title)

    result.entriesAdded > 0 -> pluralStringResource(Res.plurals.restore_done_added, result.entriesAdded, result.entriesAdded.grouped())

    result.entriesUpdated > 0 -> pluralStringResource(
        Res.plurals.restore_done_updated,
        result.entriesUpdated,
        result.entriesUpdated.grouped()
    )

    result.entriesToTrash > 0 -> pluralStringResource(
        Res.plurals.restore_done_trash,
        result.entriesToTrash,
        result.entriesToTrash.grouped()
    )

    else -> stringResource(Res.string.restore_done_nothing)
}

@Composable
internal fun resultBody(result: RestoreResult): String {
    val updated = result.entriesUpdated
    val photos = result.photosRestored
    return listOfNotNull(
        // 제목은 추가한 편수만 알림
        if (!result.replaced && result.entriesAdded > 0 && updated > 0) {
            pluralStringResource(Res.plurals.restore_done_also_updated, updated, updated.grouped())
        } else {
            null
        },
        if (result.receivedAllPhotos) pluralStringResource(Res.plurals.restore_done_photos, photos, photos.grouped()) else null,
        stringResource(if (result.replaced) Res.string.restore_replaced_body else Res.string.restore_done_body)
    ).joinToString(" ")
}

@Composable
internal fun resultNotes(result: RestoreResult): List<DiaryNote> = if (result.fromLegacy) legacyNotes(result) else backupNotes(result)

@Composable
internal fun legacyNotes(result: RestoreResult): List<DiaryNote> = buildList {
    if (result.entriesKeptBoth > 0) {
        add(
            DiaryNote(
                DiaryIcons.Copy,
                pluralStringResource(Res.plurals.restore_legacy_same_time, result.entriesKeptBoth, result.entriesKeptBoth.grouped()),
                stringResource(Res.string.restore_legacy_same_time_body)
            )
        )
    }
    if (result.photosMissing > 0) {
        add(
            DiaryNote(
                DiaryIcons.ImageOff,
                pluralStringResource(Res.plurals.restore_legacy_gaps, result.photosMissing, result.photosMissing.grouped()),
                stringResource(Res.string.restore_legacy_gaps_body)
            )
        )
    }
}

@Composable
internal fun backupNotes(result: RestoreResult): List<DiaryNote> = buildList {
    if (result.entriesKeptBoth > 0) {
        add(
            DiaryNote(
                DiaryIcons.Copy,
                pluralStringResource(Res.plurals.restore_note_both, result.entriesKeptBoth, result.entriesKeptBoth.grouped()),
                stringResource(Res.string.restore_note_both_body)
            )
        )
    }
    if (result.photosOnOriginal > 0) {
        add(
            DiaryNote(
                DiaryIcons.Smartphone,
                pluralStringResource(Res.plurals.restore_note_original, result.photosOnOriginal, result.photosOnOriginal.grouped()),
                stringResource(Res.string.restore_note_original_body)
            )
        )
    }
    if (result.photosPending > 0) {
        add(
            DiaryNote(
                DiaryIcons.Download,
                pluralStringResource(Res.plurals.restore_note_pending, result.photosPending, result.photosPending.grouped()),
                stringResource(pendingBody(result))
            )
        )
    }
    if (result.photosMissing > 0) {
        add(
            DiaryNote(
                DiaryIcons.ImageOff,
                pluralStringResource(Res.plurals.restore_note_missing, result.photosMissing, result.photosMissing.grouped()),
                stringResource(Res.string.restore_note_missing_body)
            )
        )
    }
    if (result.photosUnrepaired > 0) {
        add(
            DiaryNote(
                DiaryIcons.ImageOff,
                pluralStringResource(Res.plurals.restore_note_unrepaired, result.photosUnrepaired, result.photosUnrepaired.grouped()),
                stringResource(Res.string.restore_note_unrepaired_body)
            )
        )
    }
}

/** 남은 사진마다 까닭과 할 일이 달라 나눠 말함 */
internal fun pendingBody(result: RestoreResult): StringResource = when {
    result.photosStop == PhotoStop.NO_SPACE -> Res.string.restore_note_pending_space_body
    result.fromFile && result.photosStop == null -> Res.string.restore_note_pending_file_body
    else -> Res.string.restore_note_pending_body
}

/**
 * Figma "B6 · 백업을 확인하지 못했어요"
 * 어떤 실패든 기기의 기록은 그대로
 * 새 버전이 필요하면 다시 시도 대신 스토어의 이 앱 화면을 엶. 받기 진행은 두지 않음
 * 확인한 백업이 남아 있지 않으면 다시 시도해도 같아 백업을 다시 고르게 함
 */
@Composable
internal fun ColumnScope.Failure(reason: RestoreFailure, onRetry: () -> Unit, onPickOther: () -> Unit, onUpdate: () -> Unit) {
    val (title, body) =
        when (reason) {
            RestoreFailure.MISMATCH -> Res.string.restore_failed_mismatch_title to Res.string.restore_failed_mismatch_body
            RestoreFailure.NO_SPACE -> Res.string.restore_failed_space_title to Res.string.restore_failed_space_body
            RestoreFailure.NEEDS_UPDATE -> Res.string.restore_needs_update to Res.string.restore_needs_update_body
            RestoreFailure.BUSY -> Res.string.restore_failed_busy_title to Res.string.restore_failed_busy_body
            RestoreFailure.GONE -> Res.string.restore_failed_gone_title to Res.string.restore_failed_gone_body
            RestoreFailure.UNREADABLE, RestoreFailure.OTHER -> Res.string.restore_failed_other_title to Res.string.restore_failed_other_body
        }
    DiaryActionScroll(
        bottom = {
            val (label, onClick) =
                when (reason) {
                    RestoreFailure.NEEDS_UPDATE -> Res.string.restore_update_in_store to onUpdate
                    RestoreFailure.GONE -> Res.string.restore_pick_other to onPickOther
                    else -> Res.string.restore_retry to onRetry
                }
            DiaryButton(stringResource(label), onClick, Modifier.fillMaxWidth(), size = DiaryButtonSize.XLarge)
        }
    ) {
        Spacer(Modifier.height(DiarySpacing.x10))
        Hero(
            DiaryIcons.CircleAlert,
            stringResource(title),
            stringResource(body),
            tone = DiaryBadgeTone.Danger,
            fill = false
        )
        if (reason != RestoreFailure.GONE) {
            DiarySettingsRow(stringResource(Res.string.restore_pick_other), onClick = onPickOther, leadingIcon = DiaryIcons.History)
        }
        val openLink = rememberOpenLink()
        var noMail by rememberSaveable { mutableStateOf(false) }
        DiarySettingsRow(stringResource(Res.string.restore_contact), onClick = {
            // 메일 앱이 없으면 보낼 곳을 글로 알림
            noMail = !openLink(SUPPORT_MAIL)
        }, leadingIcon = DiaryIcons.Mail)
        if (noMail) {
            PhraseText(
                stringResource(Res.string.restore_no_mail, SUPPORT_ADDRESS),
                style = DiaryTheme.typography.caption.copy(color = DiaryTheme.colors.textSecondary),
                modifier = Modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x2)
            )
        }
    }
}
