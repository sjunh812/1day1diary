package org.sjhstudio.diary.app.backup

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.sjhstudio.diary.core.backup.BackupController
import org.sjhstudio.diary.core.backup.BackupOutcome
import org.sjhstudio.diary.core.backup.BackupRunner
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BackupProgress
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.BackupAlertPoster
import org.sjhstudio.diary.core.platform.BackupNotifier
import org.sjhstudio.diary.core.platform.BackupProgressNotifications
import org.sjhstudio.diary.core.platform.BackupScheduler
import org.sjhstudio.diary.core.platform.appIsVisible
import org.sjhstudio.diary.core.widget.WidgetHost
import org.sjhstudio.diary.feature.backup.backupChannelName
import org.sjhstudio.diary.feature.backup.backupDoneText
import org.sjhstudio.diary.feature.backup.backupProgressChannelName
import org.sjhstudio.diary.feature.backup.backupProgressText
import org.sjhstudio.diary.feature.backup.backupProgressTitle
import org.sjhstudio.diary.feature.backup.backupStoppedText
import org.sjhstudio.diary.feature.backup.restoreDoneText
import org.sjhstudio.diary.feature.backup.restoreProgressText
import org.sjhstudio.diary.feature.backup.restoreProgressTitle

/**
 * 시스템이 때를 골라 돌리는 백업
 * 네트워크가 있을 때만 돌고, 잠깐 실패하거나 다른 일과 겹치면 시스템이 다시 부름
 */
class BackupWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {
    override suspend fun doWork(): Result = get<BackupController>().runAutomatic().asWorkResult()
}

/** 복원과 겹쳐 돌지 못한 것을 끝났다고 하면 Wi-Fi를 기다리던 예약이 사라짐 */
internal fun BackupOutcome.asWorkResult(): ListenableWorker.Result {
    val again = this == BackupOutcome.Busy || (this is BackupOutcome.Failed && kind in RESUMABLE)
    return if (again) ListenableWorker.Result.retry() else ListenableWorker.Result.success()
}

/**
 * 사용자가 누른 지금 백업
 * 앱을 나가도 끊기지 않게 진행 알림과 함께 실행
 * 알림 권한이 없어도 백업은 돌고, 진행은 앱 안에서 봄
 */
class BackupNowWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {
    private val notifications = BackupProgressNotifications(context)

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground(null)

    override suspend fun doWork(): Result {
        val runner = get<BackupRunner>()
        try {
            setForeground(foreground(null))
        } catch (_: IllegalStateException) {
            // 시스템이 포그라운드 전환을 막으면 앱이 살아 있는 동안만 실행
            // 백업은 이어서 할 수 있음
        }
        val outcome =
            notifications.during(
                runner.progress.filterNotNull().distinctUntilChangedBy { it.photosDone to it.step },
                { update(backupProgressTitle(), backupProgressText(it), it.photosDone, it.photosTotal) }
            ) { runner.runAfterOther(inputData.getBoolean(KEY_CELLULAR, false)) }
        // 올린 사진은 남아 있으니 네트워크가 돌아오면 시스템이 이어서 돌림
        val again = outcome as? BackupOutcome.Failed
        if (again != null && again.kind in RESUMABLE && runAttemptCount < MAX_RESUMES) return Result.retry()
        get<BackupController>().nowFinished(outcome)
        tellIfAway(outcome)
        return Result.success()
    }

    /** 연결 직후처럼 자동 백업이 먼저 돌면 끝날 때까지 알림으로 지키고, 남은 것이 있으면 이어 감 */
    private suspend fun BackupRunner.runAfterOther(cellular: Boolean): BackupOutcome {
        val outcome = run(cellular)
        return if (outcome == BackupOutcome.Busy && waitForOther()) run(cellular) else outcome
    }

    /**
     * 먼저 돌던 백업이 끝날 때까지 기다림
     * 막 시작해 아직 진행이 없을 수 있어 잠깐 기다려 보고, 복원 중이라 진행이 없으면 false
     */
    private suspend fun BackupRunner.waitForOther(): Boolean {
        withTimeoutOrNull(START_WAIT_MILLIS) { progress.first { it != null } } ?: return false
        progress.first { it == null }
        return true
    }

    /**
     * 앱을 나가 있으면 끝났다고 알림
     * 화면을 보고 있으면 화면이 보여 줌
     */
    private suspend fun tellIfAway(outcome: BackupOutcome) {
        if (appIsVisible()) return
        val text =
            when (outcome) {
                // 짐작하지 않고 이번 백업이 기록한 부족 공간과 Wi-Fi 기다림으로 까닭 구분
                is BackupOutcome.Done -> {
                    val prefs = get<BackupStore>().current()
                    backupDoneText(
                        outcome.photosLeft,
                        prefs.bytesShort > 0,
                        prefs.photosWaitingForWifi,
                        prefs.autoEnabled,
                        outcome.photosWithoutRoom
                    )
                }

                is BackupOutcome.Failed -> backupStoppedText(outcome.kind)

                else -> return
            }
        BackupAlertPoster(applicationContext, backupChannelName()).show(text.first, text.second)
    }

    private suspend fun foreground(progress: BackupProgress?): ForegroundInfo {
        notifications.createChannel(backupProgressChannelName())
        val notification = notifications.build(backupProgressTitle(), progress?.let { backupProgressText(it) }, 0, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(BackupProgressNotifications.ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(BackupProgressNotifications.ID, notification)
        }
    }
}

/**
 * 복원 사진을 받는 동안 앱을 지킴
 * 받기는 앱 범위에서 돌고, 이 작업은 앱을 나가도 시스템이 멈추지 않게 알림과 함께 떠 있음
 * 앱이 끝내 죽으면 시스템이 이 작업을 다시 부르고, 그때 남은 사진을 여기서 이어 받음
 */
class RestorePhotosWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {
    private val notifications = BackupProgressNotifications(context)

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground()

    override suspend fun doWork(): Result {
        val restore = get<RestoreRepository>()
        val waited = inputData.getBoolean(KEY_WAITED, false)
        val earlier = restore.lastPhotoRun
        try {
            setForeground(foreground())
        } catch (_: IllegalStateException) {
            // 시스템이 포그라운드 전환을 막으면 앱이 살아 있는 동안만 받음
            // 남은 사진은 다음에 앱을 열 때 이어 받음
        }
        val again =
            notifications.during(
                restore.photoProgress.filterNotNull(),
                { update(restoreProgressTitle(), restoreProgressText(it.done, it.total), it.done, it.total) }
            ) { restore.resumePhotos().also { restore.photoProgress.first { it == null } } }
        // 앱 화면 없이 받은 사진도 지난 오늘 위젯에 보이게
        quietly { get<WidgetHost>().refresh() }
        // 조건을 건 작업이라 네트워크가 돌아오면 시스템이 다시 부름
        if (waited && again && runAttemptCount < MAX_RESUMES) return Result.retry()
        // 기다리다 깨어난 작업은 이번에 받은 결과만 알림
        val finished = restore.lastPhotoRun?.takeUnless { waited && it === earlier }
        if (finished != null && !appIsVisible()) {
            val text = restoreDoneText(finished)
            BackupAlertPoster(applicationContext, backupChannelName()).show(text.first, text.second)
        }
        return Result.success()
    }

    private suspend fun foreground(): ForegroundInfo {
        notifications.createChannel(backupProgressChannelName())
        val notification = notifications.build(restoreProgressTitle(), null, 0, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(BackupProgressNotifications.ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(BackupProgressNotifications.ID, notification)
        }
    }
}

/**
 * [work]가 도는 동안 [progress]를 진행 알림으로 보임
 * 연결을 끊어 작업을 거둬도 알림이 남지 않게, 늦게 올라온 진행까지 끝난 뒤 지움
 */
private suspend fun <P, T> BackupProgressNotifications.during(
    progress: Flow<P>,
    show: suspend BackupProgressNotifications.(P) -> Unit,
    work: suspend () -> T
): T = try {
    coroutineScope {
        val updates = launch { progress.collect { show(it) } }
        work().also { updates.cancel() }
    }
} finally {
    clear()
}

/**
 * 7일 실패 알림
 * 예약한 때까지 백업이 없었다는 뜻
 * 내용은 예약할 때 받은 그대로
 */
class BackupAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE)
        val body = inputData.getString(KEY_BODY)
        if (title != null && body != null) BackupAlertPoster(applicationContext, backupChannelName()).show(title, body)
        return Result.success()
    }
}

/** 앱이 돌지 못해도 때가 되면 오도록 작업 관리자에 미리 맡김 */
class AndroidBackupNotifier(private val context: Context, private val clock: Clock = Clock.System) : BackupNotifier {
    private val manager get() = WorkManager.getInstance(context)

    override suspend fun schedule(at: Instant, title: String, body: String) {
        val delay = (at - clock.now()).inWholeMilliseconds.coerceAtLeast(0)
        val work =
            OneTimeWorkRequestBuilder<BackupAlertWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_TITLE to title, KEY_BODY to body))
                .build()
        manager.enqueueUniqueWork(ALERT, ExistingWorkPolicy.REPLACE, work)
    }

    // 7일 알림과 자리를 나눔
    // 같은 작업 이름을 쓰면 예약해 둔 알림이 사라짐
    override fun show(title: String, body: String) {
        val work = OneTimeWorkRequestBuilder<BackupAlertWorker>().setInputData(workDataOf(KEY_TITLE to title, KEY_BODY to body)).build()
        manager.enqueueUniqueWork(NOTICE, ExistingWorkPolicy.REPLACE, work)
    }

    override fun cancel() {
        manager.cancelUniqueWork(ALERT)
        BackupAlertPoster(context, "").clear()
    }
}

/**
 * 작업 관리자의 하루 주기 작업 하나
 * 조건은 네트워크 연결됨, 배터리 부족 아님
 */
class AndroidBackupScheduler(private val context: Context) : BackupScheduler {
    private val manager get() = WorkManager.getInstance(context)
    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()

    override fun scheduleDaily() {
        // 주기 작업은 맡기자마자 한 번 실행됨
        // 첫 백업은 연결하는 쪽이 정해 하루 뒤부터 돌림
        val work = PeriodicWorkRequestBuilder<BackupWorker>(
            1,
            TimeUnit.DAYS
        ).setConstraints(constraints).setInitialDelay(1, TimeUnit.DAYS).build()
        manager.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, work)
    }

    override fun cancelDaily() {
        manager.cancelUniqueWork(DAILY)
        // Wi-Fi를 기다리는 사진 작업도 자동 백업의 일부
        manager.cancelUniqueWork(PHOTOS)
    }

    // 조건 없음
    // 인터넷이 없으면 조용히 기다리지 않고 바로 실패를 보여 줌
    // 실패 뒤 재시도를 기다리는 작업이 있어도 사용자가 누른 요청이 대신함
    // 대기가 끝날 때까지 기다리지 않고, "이번만 모바일 데이터" 선택도 버리지 않음
    // 올리는 중인 백업은 BackupController가 여기까지 넘기지 않음
    override fun startNow(cellularOnce: Boolean): Boolean {
        val work =
            OneTimeWorkRequestBuilder<BackupNowWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(BackoffPolicy.LINEAR, RETRY_MINUTES, TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_CELLULAR to cellularOnce))
                .build()
        manager.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, work)
        return true
    }

    override fun cancelNow() {
        manager.cancelUniqueWork(NOW)
    }

    override fun scheduleWifiPhotos() {
        val unmetered = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()
        manager.enqueueUniqueWork(
            PHOTOS,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(unmetered).build()
        )
    }

    override fun keepRestoreRunning() {
        val work = OneTimeWorkRequestBuilder<RestorePhotosWorker>().setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build()
        manager.enqueueUniqueWork(RESTORE, ExistingWorkPolicy.KEEP, work)
    }

    // 사용자가 모바일 데이터를 허용하면 앱을 열 때 바로 받으니 기다리는 작업을 바꾸지 않음
    override fun waitForPhotoNetwork(wifiOnly: Boolean) {
        val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val work =
            OneTimeWorkRequestBuilder<RestorePhotosWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_MINUTES, TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_WAITED to true))
                .build()
        manager.enqueueUniqueWork(RESTORE_WAIT, ExistingWorkPolicy.KEEP, work)
    }

    private companion object {
        const val RESTORE = "backup.restore"
        const val RESTORE_WAIT = "backup.restore.wait"
        const val DAILY = "backup.daily"
        const val NOW = "backup.now"
        const val PHOTOS = "backup.photos"
    }
}

private const val ALERT = "backup.alert"
private const val NOTICE = "backup.notice"
private const val KEY_TITLE = "title"
private const val KEY_BODY = "body"
private const val KEY_CELLULAR = "cellular"
private const val KEY_WAITED = "waited"
private const val START_WAIT_MILLIS = 3_000L
private const val MAX_RESUMES = 8
private const val RETRY_MINUTES = 1L
private val RESUMABLE = setOf(BackupFailure.OFFLINE, BackupFailure.DRIVE_ERROR)
