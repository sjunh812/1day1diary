package org.sjhstudio.diary.app.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BackupNudge
import org.sjhstudio.diary.core.model.BackupProgress
import org.sjhstudio.diary.core.model.BackupStatus
import org.sjhstudio.diary.core.model.BackupStep
import org.sjhstudio.diary.core.model.DamageReason
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.feature.backup.BackupFoundSheet
import org.sjhstudio.diary.feature.backup.BackupNudgeContent
import org.sjhstudio.diary.feature.backup.BackupOptionsScreen
import org.sjhstudio.diary.feature.backup.BackupSettingsScreen
import org.sjhstudio.diary.feature.backup.BackupStatusLine
import org.sjhstudio.diary.feature.backup.RestoreListScreen
import org.sjhstudio.diary.feature.backup.RestoreListUi
import org.sjhstudio.diary.feature.backup.RestorePreviewScreen
import org.sjhstudio.diary.feature.backup.RestoreProgressScreen
import org.sjhstudio.diary.feature.lock.ForgotPinSheet
import org.sjhstudio.diary.feature.lock.LockScreen
import org.sjhstudio.diary.feature.lock.LockUiState
import org.sjhstudio.diary.feature.migration.SupportAttachSheet
import org.sjhstudio.diary.feature.settings.MigrationReportScreen
import org.sjhstudio.diary.feature.settings.MigrationReportUiState
import org.sjhstudio.diary.feature.welcome.FeatureIntroSheet
import org.sjhstudio.diary.feature.welcome.FullLetterScreen
import org.sjhstudio.diary.feature.welcome.LetterScreen

/** 실제 저장소나 로그인 없이 확인하는 예시 화면 */
object DevSamples {
    const val FEATURE_INTRO = "feature_intro"
    const val RESTORE_LIST = "restore_list"
    const val RESTORE_LOADING = "restore_loading"
    const val RESTORE_CHECK = "restore_check"
    const val RESTORE_NO_SPACE = "restore_no_space"
    const val LETTER = "letter"
    const val FULL_LETTER = "full_letter"
    const val RESTORE_LEGACY = "restore_legacy"
    const val RESTORE_LEGACY_RESULT = "restore_legacy_result"
    const val RESTORE_RUNNING = "restore_running"
    const val RESTORE_RESULT = "restore_result"
    const val RESTORE_FAILED = "restore_failed"
    const val RESTORE_FOUND = "restore_found"
    const val BACKUP_CONNECTED = "backup_connected"
    const val BACKUP_ROLLBACK = "backup_rollback"
    const val BACKUP_NO_SPACE = "backup_no_space"
    const val BACKUP_OPTIONS = "backup_options"
    const val BACKUP_LINES = "backup_lines"
    const val BACKUP_NUDGE = "backup_nudge"
    const val MIGRATION_REPORT = "migration_report"
    const val SUPPORT_SHEET = "support_sheet"
    const val LOCK_FORGOT = "lock_forgot"

    const val MIGRATION_DONE = "migration_done"
    const val MIGRATION_PHOTOS = "migration_photos"
    const val LOCK_INSECURE = "lock_insecure"

    @Composable
    fun Show(screen: String, introId: String?, close: () -> Unit, modifier: Modifier = Modifier, afterLetter: () -> Unit = close) {
        Box(modifier.fillMaxSize()) {
            when (screen) {
                MIGRATION_DONE, MIGRATION_PHOTOS, MIGRATION_REPORT, SUPPORT_SHEET -> {
                    MigrationReportScreen(
                        state = MigrationReportUiState(report(screen), LocalDate(2026, 11, 1)),
                        onBack = close,
                        onExportOriginal = {},
                        onContact = {}
                    )
                    if (screen == SUPPORT_SHEET) SupportAttachSheet(onDismiss = close, onContactWithout = close, onContactWith = close)
                }

                LOCK_INSECURE, LOCK_FORGOT -> {
                    LockScreen(LockUiState(), showBiometric = false, onDigit = {}, onDelete = {}, onBiometric = {}, onForgotPin = {})
                    ForgotPinSheet(deviceSecure = screen == LOCK_FORGOT, onDismiss = close, onConfirm = close)
                }

                RESTORE_LOADING -> RestoreListScreen(RestoreListUi.Loading, {}, {}, { close() })

                RESTORE_LIST ->
                    RestoreListScreen(
                        RestoreListUi.Loaded(
                            listOf(
                                SAMPLE_BACKUP,
                                SAMPLE_BACKUP.copy(snapshotName = "b", state = BackupEntryState.Damaged(DamageReason.SNAPSHOT_MISSING)),
                                SAMPLE_BACKUP.copy(snapshotName = "c", state = BackupEntryState.NeedsNewerApp),
                                SAMPLE_BACKUP.copy(snapshotName = "d", deviceId = "ipad", deviceName = "iPad", platform = "ios")
                            )
                        ),
                        onPick = {},
                        onRetry = {},
                        onBack = close
                    )

                RESTORE_CHECK ->
                    RestorePreviewScreen(
                        RestorePreparation.Ready(SAMPLE_BACKUP, SAMPLE_PREVIEW.copy(entriesHere = 1_204)),
                        onMerge = {},
                        onRetry = {},
                        onBack = close,
                        replacedBefore = true
                    )

                RESTORE_NO_SPACE ->
                    RestorePreviewScreen(
                        RestorePreparation.Ready(SAMPLE_BACKUP, SAMPLE_PREVIEW.copy(deviceBytesFree = 200_000_000)),
                        onMerge = {},
                        onRetry = {},
                        onBack = close
                    )

                LETTER -> LetterScreen(1_204, onStart = afterLetter)

                FEATURE_INTRO -> {
                    val id = introId
                    Column(Modifier.fillMaxSize().background(DiaryTheme.colors.canvas)) {}
                    FeatureIntroSheet(
                        FeatureIntro.entries.firstOrNull {
                            it.id == id
                        } ?: FeatureIntro.entries.last(),
                        close,
                        close
                    )
                }

                FULL_LETTER -> FullLetterScreen(1204, onBack = close)

                RESTORE_LEGACY ->
                    RestorePreviewScreen(
                        RestorePreparation.Ready(
                            SAMPLE_BACKUP.copy(platform = PLATFORM_LEGACY),
                            SAMPLE_PREVIEW.copy(entriesAdded = 85, entriesUnchanged = 1_120, entriesKeptBoth = 3)
                        ),
                        onMerge = {},
                        onRetry = {},
                        onBack = close
                    )

                RESTORE_LEGACY_RESULT ->
                    Progress(RestoreState.Done(RestoreResult(85, 0, 3, 0, 40, 0, fromLegacy = true)))

                RESTORE_RUNNING -> Progress(RestoreState.FetchingPhotos(1_324, 120, 340))

                RESTORE_RESULT -> Progress(
                    RestoreState.Done(RestoreResult(120, 8, 2, 328, 0, 0, photosOnOriginal = 12, lockWasOn = true))
                )

                RESTORE_FAILED -> Progress(RestoreState.Failed(RestoreFailure.MISMATCH))

                RESTORE_FOUND -> BackupFoundSheet(SAMPLE_BACKUP, onLater = close, onRestore = close)

                BACKUP_CONNECTED -> BackupSample(close, SAMPLE_STATUS)

                BACKUP_ROLLBACK -> BackupSample(
                    close,
                    SAMPLE_STATUS,
                    RollbackInfo(Instant.fromEpochMilliseconds(SAMPLE_NOW + WEEK), 1_204, 1_324)
                )

                BACKUP_NO_SPACE ->
                    BackupSample(
                        close,
                        SAMPLE_STATUS.copy(lastFailure = BackupFailure.NO_SPACE, bytesShort = 1_200_000_000, photosNotBackedUp = 340)
                    )

                BACKUP_OPTIONS -> BackupOptionsScreen(SAMPLE_STATUS, onChangeAccount = {
                }, onPhotosOnCellular = {}, onDisconnect = {}, onBack = close)

                BACKUP_LINES -> BackupLines()

                BACKUP_NUDGE -> BackupNudgeContent(BackupNudge(10_004, 5_003), {
                }, {}, Modifier.statusBarsPadding().padding(horizontal = DiarySpacing.x5))

                else -> LaunchedEffect(screen, close) { close() }
            }
        }
    }
    private fun report(screen: String): MigrationReport {
        if (screen != MIGRATION_DONE && screen != MIGRATION_PHOTOS) return SAMPLE_REPORT
        val missing = screen == MIGRATION_PHOTOS
        return SAMPLE_REPORT.copy(
            entriesMigrated = SAMPLE_REPORT.entriesTotal,
            entriesUnreadable = 0,
            photosMissing = if (missing) SAMPLE_REPORT.photosMissing else 0,
            dateDiffers = 0,
            dateUnparsed = 0,
            outcome = if (missing) MigrationOutcome.PARTIAL else MigrationOutcome.DONE
        )
    }

    @Composable
    private fun BackupSample(close: () -> Unit, status: BackupStatus, rollback: RollbackInfo? = null) = BackupSettingsScreen(
        status = status,
        connecting = false,
        onConnect = {},
        onBackUp = {},
        onCellular = {},
        onAuto = {},
        onOptions = {},
        onRestore = {},
        onBack = close,
        rollback = rollback
    )

    /** 홈 맨 위 백업 줄의 상태들(B11) */
    @Composable
    private fun BackupLines() = Column(Modifier.fillMaxSize().background(DiaryTheme.colors.canvas).statusBarsPadding()) {
        BackupStatusLine(SAMPLE_STATUS, onOpen = {})
        BackupStatusLine(SAMPLE_STATUS.copy(running = BackupProgress(BackupStep.UploadingPhotos, 120, 340)), onOpen = {})
        BackupStatusLine(
            SAMPLE_STATUS.copy(
                failingSince = Instant.fromEpochMilliseconds(SAMPLE_NOW - 8 * DAY),
                lastFailure = BackupFailure.OFFLINE,
                lastSuccessAt = Instant.fromEpochMilliseconds(SAMPLE_NOW - 8 * DAY)
            ),
            onOpen = {}
        )
        BackupStatusLine(SAMPLE_STATUS.copy(connection = BackupConnection.NeedsReconnect("diary@gmail.com")), onOpen = {})
        BackupStatusLine(BackupStatus(), onOpen = {})
    }

    @Composable
    private fun Progress(state: RestoreState) =
        RestoreProgressScreen(state, onSeeEntries = {}, onStart = {}, onLock = {}, onRetry = {}, onPickOther = {})

    private const val DAY = 24 * 60 * 60 * 1000L
    private const val WEEK = 7 * DAY
    private val SAMPLE_NOW = Clock.System.now().toEpochMilliseconds()
    private val SAMPLE_STATUS =
        BackupStatus(
            connection = BackupConnection.Connected("diary@gmail.com"),
            lastSuccessAt = Instant.fromEpochMilliseconds(SAMPLE_NOW - 60 * 60 * 1000L),
            autoEnabled = true
        )

    // Figma B3·B4와 같은 숫자
    private val SAMPLE_BACKUP =
        BackupEntry(
            "a",
            "phone",
            "Galaxy S24",
            "android",
            Instant.parse("2026-10-31T12:30:00Z"),
            1_204,
            860,
            0,
            "2.0.0",
            BackupEntryState.Ready
        )
    private val SAMPLE_PREVIEW = RestorePreview(120, 8, 2, 1_074, 340, 1_200_000_000, 0, true, 8_000_000_000)

    // Figma M5 · 일부만과 같은 숫자
    private val SAMPLE_REPORT =
        MigrationReport(
            entriesTotal = 1_296,
            entriesMigrated = 1_284,
            entriesUnreadable = 12,
            photosFound = 1_998,
            photosMissing = 33,
            dateDiffers = 2,
            dateUnparsed = 0,
            thumbnailsFailed = 0,
            settingsMigrated = emptyList(),
            finishedAt = Instant.parse("2026-11-01T03:00:00Z"),
            outcome = MigrationOutcome.PARTIAL
        )
}
