package org.sjhstudio.diary.core.backup

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.sjhstudio.diary.core.data.BackupList
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.datastore.BackupPrefs
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.model.AccountChange
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BackupNudge
import org.sjhstudio.diary.core.model.BackupSkip
import org.sjhstudio.diary.core.model.BackupStatus
import org.sjhstudio.diary.core.model.ConnectFrom
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.passed
import org.sjhstudio.diary.core.platform.BackupNotifier
import org.sjhstudio.diary.core.platform.BackupScheduler
import org.sjhstudio.diary.core.platform.ConnectResult
import org.sjhstudio.diary.core.platform.DriveAuthorizer
import org.sjhstudio.diary.core.platform.TokenResult

/**
 * 마지막 백업이 Wi-Fi를 기다리느라 사진을 남겼고 지금도 Wi-Fi에서만 올림
 * 공간 부족과 아직 받지 않은 복원 사진은 Wi-Fi 기다림이 아님
 */
internal fun BackupPrefs.photosHeldForWifi(): Boolean = !photosOnCellular && photosWaitingForWifi && photosNotBackedUp > 0

/**
 * 연결한 드라이브에서 권할 백업
 * 새 백업을 먼저 고르고, 없으면 예전 앱이 올린 백업을 고름
 * 예전 백업은 편수를 몰라 0편으로 옴
 * [migrated]면 이 기기에서 이미 옮겨 온 일기와 같은 백업이라 권하지 않음
 */
fun backupToOffer(backups: List<BackupEntry>?, migrated: Boolean): BackupEntry? {
    val ready = backups.orEmpty().filter { it.state == BackupEntryState.Ready }
    return ready.firstOrNull { it.entryCount > 0 } ?: ready.firstOrNull { it.platform == PLATFORM_LEGACY && !migrated }
}

/**
 * 연결한 드라이브에서 권할 백업
 * 목록을 못 읽거나 복원 중이면 던짐. 없음으로 넘기면 다른 기기 백업을 묻기 전에 올라감
 */
suspend fun findBackupToOffer(restore: RestoreRepository, migrated: Boolean): BackupEntry? {
    val entries =
        when (val list = restore.backups()) {
            is BackupList.Loaded -> list.entries
            is BackupList.Failed -> throw DriveException(list.kind)
        }
    return offerIfNew(backupToOffer(entries, migrated), restore::look)
}

/** 복원 중이라 권할 백업을 세지 못함. 다음 찾기에서 다시 봄 */
internal class RestoreRunning : Exception("restore is running")

/**
 * 권할 백업이 이 기기에 더할 것을 실제로 갖고 있을 때만 권함
 * 같은 기기가 올린 백업처럼 더할 일기도, 받을 사진도 없으면 "백업이 있어요"를 띄우지 않음
 * 받아 보지 못했으면(오프라인, 깨진 파일) 그대로 권해 복원 화면에서 까닭을 보게 함
 */
suspend fun offerIfNew(entry: BackupEntry?, look: suspend (String) -> RestorePreparation): BackupEntry? {
    if (entry == null || entry.platform == PLATFORM_LEGACY) return entry
    return when (val looked = orElseOnFailure(null) { look(entry.snapshotName) }) {
        is RestorePreparation.Ready -> entry.takeIf { looked.preview.bringsSomething() }
        is RestorePreparation.Failed -> if (looked.reason == RestoreFailure.BUSY) throw RestoreRunning() else entry
        null -> entry
    }
}

abstract class AutomaticBackupController internal constructor(
    protected val store: BackupStore,
    protected val runner: Lazy<BackupRunner>,
    protected val scheduler: BackupScheduler,
    protected val notifier: BackupNotifier,
    protected val clock: Clock,
    protected val failures: BackupFailureLog
) : BackupRepository {
    // 복원과 겹쳐 시작도 못 한 것은 한 것이 아님
    override suspend fun runIfDue(): Boolean = !isDue() || runAutomatic().let { it != BackupOutcome.Busy && it !is BackupOutcome.Failed }

    /**
     * 자동 백업 한 번
     * 바뀐 것이 없어 올리지 않은 날도 백업은 잘 되는 중이라 7일 알림을 뒤로 미룸
     */
    suspend fun runAutomatic(trigger: BackupTrigger = BackupTrigger.AUTO): BackupOutcome {
        // 끄거나 끊은 뒤에 남아 있던 시스템 작업이 깨워도 올리지 않음
        if (!store.current().autoAllowed()) return BackupOutcome.Unchanged
        // 잠금을 쥔 뒤 한 번 더 봄. 그 사이 계정이 바뀌어도 새 드라이브를 찾기 전에 올리지 않게
        return runner.value.runIfChanged(trigger) { store.current().autoAllowed() }.also { askForWifi() }
    }

    /**
     * Wi-Fi를 기다리는 사진이 있으면 연결될 때 이어 올리게 맡김
     * 자동 백업을 끈 사람의 사진은 저절로 올리지 않음
     */
    protected suspend fun askForWifi() {
        val prefs = store.current()
        if (prefs.photosHeldForWifi() && prefs.autoAllowed()) scheduler.scheduleWifiPhotos()
    }

    /** 자동 백업이 올려도 되는지. 끄거나 끊었거나 그 드라이브를 아직 찾지 못했으면 아님 */
    private fun BackupPrefs.autoAllowed(): Boolean = accountKey != null && autoEnabled && !foundBackupWaiting

    protected suspend fun isDue(): Boolean {
        val prefs = store.current()
        val paused = prefs.foundBackupWaiting || prefs.lastFailure == BackupFailure.AUTH
        if (paused || prefs.accountKey == null || !prefs.autoEnabled) return false
        // 기다리던 Wi-Fi에 연결됐으면 하루가 안 됐어도 이어 올림. 시스템 예약이 없는 iOS의 길
        val wifiArrived = prefs.photosHeldForWifi() && runner.value.mayUploadPhotos(prefs.photosOnCellular)
        val now = clock.now()
        val behind = prefs.lastSuccessAt.passed(BACKUP_EVERY, now) || prefs.failingSince != null
        return wifiArrived || (behind && prefs.lastAttemptAt.passed(RECHECK_AFTER, now))
    }

    override suspend fun setAuto(enabled: Boolean) {
        store.update { it.copy(autoEnabled = enabled) }
        if (enabled) {
            scheduler.scheduleDaily()
            // 끌 때 지운 알림 다시 예약
            // 없으면 자동 백업이 멈춰도 아무도 모름
            failures.stillFine(clock.now())
            askForWifi()
        } else {
            scheduler.cancelDaily()
            notifier.cancel()
        }
    }

    override suspend fun setPhotosOnCellular(enabled: Boolean) = store.update { it.copy(photosOnCellular = enabled) }
}

/**
 * [BackupRepository]의 구현
 * 드라이브와 일기 DB는 처음 쓸 때 열기
 */
class BackupController(
    store: BackupStore,
    private val db: Lazy<DiaryDatabase>,
    runner: Lazy<BackupRunner>,
    private val authorizer: DriveAuthorizer,
    scheduler: BackupScheduler,
    notifier: BackupNotifier,
    private val scope: CoroutineScope,
    clock: Clock = Clock.System,
    private val migrated: suspend () -> Boolean = { false },
    private val legacyAccount: suspend () -> String? = { null },
    /**
     * 드라이브에 있는 가장 최근 백업. 권할 것이 없으면 null
     * 드라이브를 못 읽으면 던짐. null로 넘기면 다른 기기 백업을 묻기 전에 올라감
     */
    private val findBackup: suspend () -> BackupEntry? = { null },
    /** 7일 실패 알림을 다시 걸 때 씀 */
    alerts: BackupAlerts? = null,
    /** 지금 백업이나 자동 백업이 올리는 중인지 */
    private val running: () -> Boolean = { runner.value.progress.value != null },
    /** 백업·복원과 함께 쓰는 잠금. 계정이 바뀌는 사이 한 번의 백업이 두 계정에 걸치지 않게 함 */
    private val gate: BackupGate = BackupGate(),
    private val events: BackupEvents = object : BackupEvents {}
) : AutomaticBackupController(store, runner, scheduler, notifier, clock, BackupFailureLog(store, clock, alerts)) {
    private val account = AccountConnection()
    private val discovery = BackupDiscovery()
    private val _foundBackup = MutableStateFlow<BackupEntry?>(null)
    override val foundBackup: StateFlow<BackupEntry?> = _foundBackup.asStateFlow()

    /** 연결한 뒤 드라이브를 찾는 동안 켜짐. 몇 초 걸려 화면이 알림 */
    private val finding = MutableStateFlow(false)

    /** 도는 드라이브 찾기. 새 찾기를 시작할 때 멈춤 */
    private var search: Job? = null
    private val searchStart = Mutex()

    private val _connectFailure = MutableStateFlow<BackupFailure?>(null)
    override val connectFailure: StateFlow<BackupFailure?> = _connectFailure.asStateFlow()

    private val _skipped = MutableSharedFlow<BackupSkip>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val skipped: SharedFlow<BackupSkip> = _skipped.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val status: Flow<BackupStatus> =
        store.prefsOrThrow.flatMapLatest { prefs ->
            // 사진만 못 올린 공간 부족에는 실패 시각이 없음. 그 뒤 사진이 바뀌었을 수 있어 지금 남은 사진으로 봄
            val textFailed = prefs.failingSince != null
            val notBackedUp = prefs.accountKey?.let { db.value.backupDao().notBackedUp(it) } ?: flowOf(emptyList())
            combine(notBackedUp.map(prefs::photosLeft), runner.value.progress, finding) { photos, running, findingBackup ->
                BackupStatus(
                    connection =
                        when {
                            prefs.accountKey == null -> BackupConnection.NotConnected
                            prefs.lastFailure == BackupFailure.AUTH -> BackupConnection.NeedsReconnect(prefs.accountLabel.orEmpty())
                            else -> BackupConnection.Connected(prefs.accountLabel.orEmpty())
                        },
                    lastSuccessAt = prefs.lastSuccessAt,
                    photosNotBackedUp = photos.left,
                    photosUnusable = photos.unusable,
                    running = running,
                    failingSince = prefs.failingSince,
                    lastFailure = if (textFailed) prefs.lastFailure else BackupFailure.NO_SPACE.takeIf { photos.bytesShort > 0 },
                    autoEnabled = prefs.autoEnabled,
                    photosOnCellular = prefs.photosOnCellular,
                    photosHeldForWifi = photos.heldForWifi,
                    photosWithoutRoom = photos.withoutRoom,
                    bytesShort = if (textFailed) prefs.bytesShort else photos.bytesShort,
                    restoredBackupAt = prefs.restoredBackupAt,
                    findingBackup = findingBackup
                )
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val nudge: Flow<BackupNudge?> =
        store.prefsOrThrow.flatMapLatest { prefs ->
            if (!mayNudge(prefs)) {
                flowOf(null)
            } else {
                val dao = db.value.backupDao()
                combine(dao.visibleEntries(), dao.visiblePhotos()) { entries, photos ->
                    // 이전한 사용자는 첫 홈부터 권하지만, 지킬 일기와 사진이 하나도 없으면 권하지 않음
                    // 없을 때 권하면 "일기 0편이 이 기기에만 있어요"가 뜸
                    val hasAny = entries > 0 || photos > 0
                    val worth = (migrated() && hasAny) || entries >= NUDGE_ENTRIES || photos > 0
                    if (worth) BackupNudge(entries, photos, legacyAccount()) else null
                }
            }
        }
            // 기록을 읽지 못하면 권하지 않음. 흐름이 끝나 홈 맨 위 칸이 멈추지 않게 함
            .catch { if (it is Exception) emit(null) else throw it }
            // 백업 기록이 바뀔 때마다 같은 값이 와도 홈 맨 위 칸이 다시 정하지 않음
            .distinctUntilChanged()

    private fun mayNudge(prefs: BackupPrefs): Boolean {
        val hidden = prefs.nudgeHiddenUntil?.let { it > clock.now() } == true
        return prefs.accountKey == null && !prefs.userDisconnected && prefs.nudgeDismissCount < NUDGE_LIMIT && !hidden
    }

    // 이미 숨긴 동안 다시 눌러도(닫히는 연출 중 연타) 넘긴 횟수를 한 번만 셈
    override suspend fun dismissNudge() {
        val now = clock.now()
        store.update {
            if (it.nudgeHiddenUntil?.let { until -> until > now } == true) return@update it
            it.copy(nudgeDismissCount = it.nudgeDismissCount + 1, nudgeHiddenUntil = now + NUDGE_HIDE.days)
        }
    }

    override suspend fun connect(hint: String?, from: ConnectFrom): ConnectResult = account.connect(hint, from)

    override suspend fun changeAccount(): AccountChange = account.changeAccount()

    override fun connectFailureShown() {
        _connectFailure.value = null
    }

    override fun skipFoundBackup() {
        if (_foundBackup.value == null) return
        _foundBackup.value = null
        // 기다림을 푼 뒤에 올림. 백업은 기다림이 남아 있으면 올리지 않음
        scope.launch {
            store.update { it.copy(foundBackupWaiting = false) }
            backUpNow()
        }
    }

    override fun takeFoundBackup() {
        _foundBackup.value = null
        scope.launch { store.update { it.copy(foundBackupWaiting = false) } }
    }

    override fun backUpNow(cellularOnce: Boolean) {
        // 시스템 작업은 새 요청이 앞선 작업을 대신해 올리는 중이면 끊지 않게 넘기지 않음
        // 도는 동안은 화면에 버튼도 없음
        if (running()) return
        scope.launch {
            // 찾은 백업에 답하기 전에는 올리지 않음. 찾지 못했던 드라이브는 다시 찾아 권유나 첫 백업으로 이어 감
            if (store.current().foundBackupWaiting) {
                if (_foundBackup.value == null && !finding.value) discovery.searchDrive(userAsked = true)
                return@launch
            }
            if (!scheduler.startNow(cellularOnce)) nowFinished(runner.value.run(cellularOnce))
        }
    }

    /**
     * 지금 백업이 끝남
     * 올리지 않고 끝난 일은 상태에 남지 않아 따로 알림
     * 실패는 상태로 알림
     */
    suspend fun nowFinished(outcome: BackupOutcome) {
        askForWifi()
        when (outcome) {
            BackupOutcome.Empty -> _skipped.tryEmit(BackupSkip.NO_ENTRIES)
            BackupOutcome.Busy -> _skipped.tryEmit(BackupSkip.BUSY)
            else -> Unit
        }
    }

    override suspend fun backUpIfDue() {
        // 찾은 백업 안내는 메모리에만 있어 앱을 다시 열면 다시 찾아 보여 줌
        if (store.current().foundBackupWaiting) {
            if (_foundBackup.value == null && !finding.value) discovery.searchDrive()
            return
        }
        if (isDue()) scope.launch { runAutomatic(BackupTrigger.APP_OPEN) }
    }

    // 화면이 닫혀도 기록 지우기와 권한 지우기가 반쯤 끊기지 않게 앱 범위에서 끝까지 돎
    override suspend fun disconnect() = scope.async { account.disconnectNow() }.await()

    private inner class AccountConnection {
        suspend fun connect(hint: String?, from: ConnectFrom): ConnectResult {
            // 다시 이을 때도 다른 계정을 고를 수 있어 잠금을 기다림
            // 연결이 끊긴 동안의 백업은 곧 권한 오류로 끝나 오래 기다리지 않음
            gate.enter()
            val result = authorizeHolding(hint, from)
            // 찾기는 앱 범위에서 끝까지 감. 화면은 찾기가 끝날 때까지 연결 중을 보이고, 나가면 기다림만 취소
            // 화면에서 돌리면 찾다 취소돼 '찾은 백업 기다림'만 남고 백업과 계정 바꾸기가 멈춤
            if (result is ConnectResult.Connected) scope.async { discovery.settle() }.await()
            return result
        }

        suspend fun changeAccount(): AccountChange {
            val before = try {
                if (gate.tryEnter()) leavingUnlessReady { store.readOrThrow().takeUnless { busyWithAccount() } } else null
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 앞 계정을 모르면 바뀌었는지 견줄 수 없음
                _connectFailure.value = BackupFailure.LOCAL_IO
                return AccountChange.KEPT
            }
            val picked = before?.let { (authorizeHolding(null, ConnectFrom.SETTINGS) as? ConnectResult.Connected)?.account?.key }
            return when {
                before == null -> AccountChange.BUSY

                picked == null -> AccountChange.KEPT

                picked == before.accountKey -> {
                    // 다시 연결이 필요하던 계정을 고르면 [다시 연결]과 같게 이어 감
                    // 알림을 다시 걸고 멈춘 백업을 이어 함
                    if (before.lastFailure == BackupFailure.AUTH) scope.launch { discovery.settle() }
                    AccountChange.KEPT
                }

                else -> {
                    // 백업 설정이 닫혀도 찾기와 첫 백업은 이어서 함
                    scope.launch { discovery.settle() }
                    AccountChange.CHANGED
                }
            }
        }

        /**
         * 잠금을 쥔 채 [block]을 부르고, 값이 없거나 실패하면 잠금을 놓음
         * 놓지 않으면 앱을 다시 켤 때까지 백업·복원이 멈춤
         */
        private suspend fun <T : Any> leavingUnlessReady(block: suspend () -> T?): T? {
            var ready: T? = null
            try {
                ready = block()
            } finally {
                if (ready == null) gate.leave()
            }
            return ready
        }

        /**
         * 앞 계정에서 하던 일이 끝나지 않음. 바꾸면 그 결과가 새 계정에 섞임
         * 드라이브에서 백업 찾기, 답하지 않은 찾은 백업
         * 저장된 '찾은 백업 기다림'만 남은 것은 끝나지 못한 찾기라 막지 않음. 새 계정은 바꾼 뒤 다시 찾음
         */
        private fun busyWithAccount(): Boolean = finding.value || _foundBackup.value != null

        /**
         * 잠금을 쥔 채 불러 권한 받기와 계정 적기를 하고 잠금을 놓음
         * 둘 사이에 백업이 끼면 앞 계정 폴더에 새 계정 토큰으로 올라감
         */
        private suspend fun authorizeHolding(hint: String?, from: ConnectFrom): ConnectResult = try {
            val result =
                try {
                    authorizer.connect(hint)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    ConnectResult.Failed(BackupFailure.UNKNOWN)
                }
            // 취소는 사용자가 고른 일이라 말없이 넘어감
            _connectFailure.value = (result as? ConnectResult.Failed)?.kind
            val ended = if (result is ConnectResult.Connected) record(result) else result.also { stillConnected() }
            ended.also { events.connected(from, it) }
        } finally {
            gate.leave()
        }

        private suspend fun record(result: ConnectResult.Connected): ConnectResult = try {
            // 자동 백업은 처음 연결할 때만 켬
            // 끊긴 연결을 다시 이을 때는 사용자가 정해 둔 값을 지킴
            // 다른 계정을 고르면 앞 계정의 백업 기록은 이 계정의 것이 아님
            store.update {
                val same = it.accountKey == result.account.key
                val kept = if (it.accountKey == null || same) it else it.withoutBackupRecord()
                // 다시 연결로 풀리는 실패만 끝난 일. 같은 계정의 드라이브 실패(공간 부족 등)는 그대로
                val cleared = !same || it.lastFailure == BackupFailure.AUTH
                kept.copy(
                    accountKey = result.account.key,
                    accountLabel = result.account.email,
                    autoEnabled = it.accountKey == null || it.autoEnabled,
                    userDisconnected = false,
                    lastFailure = if (cleared) null else it.lastFailure,
                    failingSince = if (cleared) null else it.failingSince,
                    // 새 계정은 그 드라이브를 찾기 전에 올리지 않음. 찾기가 시작되기 전 깬 자동 백업도 막음
                    foundBackupWaiting = it.foundBackupWaiting || !same
                )
            }
            result
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 공간이 차서 연결을 적지 못함
            // 연결되지 않은 것이라 실패로 알림
            _connectFailure.value = BackupFailure.UNKNOWN
            ConnectResult.Failed(BackupFailure.UNKNOWN)
        }

        /**
         * 고르다 실패해도 앞 계정 연결이 남았는지 봄
         * iOS는 권한을 뺀 새 계정이 앞 계정 로그인을 덮어 백업 설정이 연결된 채로 보이면 사실과 다름
         */
        private suspend fun stillConnected() {
            val connected = store.current().accountKey ?: return
            if (authorizer.accessToken() is TokenResult.NeedsUser) failures.record(connected, BackupFailure.AUTH)
        }

        suspend fun disconnectNow() {
            // 도는 드라이브 찾기를 먼저 멈춤. 끊은 뒤 끝나면 끊은 계정의 권유가 뜸
            searchStart.withLock { discovery.stopSearch() }
            // 기록을 먼저 삭제
            // 계정 권한부터 지우고 기록을 적지 못하면 화면은 연결된 채로 보이는데 백업은 실패함
            // 마지막 백업 기록은 끊은 계정의 것
            // 남겨 두면 다른 계정을 연결했을 때 그 계정의 백업처럼 보임
            store.update {
                it.withoutBackupRecord().copy(
                    accountKey = null,
                    accountLabel = null,
                    autoEnabled = false,
                    userDisconnected = true,
                    foundBackupWaiting = false
                )
            }
            // 권한을 지우기 전에 거둠. 그사이 도는 백업이 권한 오류로 끝나면 연결이 끊겼다고 알림
            scheduler.cancelDaily()
            scheduler.cancelNow()
            authorizer.disconnect()
            _foundBackup.value = null
            notifier.cancel()
        }

        private fun BackupPrefs.withoutBackupRecord() = copy(
            rootFolderId = null,
            lastSuccessAt = null,
            lastSuccessSnapshot = null,
            lastSuccessFingerprint = null,
            lastAttemptAt = null,
            failingSince = null,
            lastFailure = null,
            alertAt = null,
            photosNotBackedUp = 0,
            photosWaitingForWifi = false,
            photoRoom = null,
            bytesShort = 0,
            restoredBackupAt = null
        )
    }

    private inner class BackupDiscovery {
        /**
         * 연결한 계정의 드라이브에서 백업을 찾고, 없으면 첫 백업
         * 다른 기기의 백업이 있으면 사용자가 고르기 전에 올리지 않음
         * 찾는 도중 앱이 꺼져도 다음에 열 때 다시 찾고 나서 올림
         */
        suspend fun settle() {
            if (store.current().autoEnabled) scheduler.scheduleDaily()
            // 이어 놓은 일이라 앞서 걸어 둔 7일 알림을 미룸. 찾기가 실패해도 그 실패로 새로 걸림
            failures.stillFine(clock.now())
            searchDrive(userAsked = true)
        }

        /**
         * 연결한 계정의 드라이브를 찾음. 한 번에 하나만 돌고 새 찾기는 앞 찾기를 멈춤
         * 앞 찾기는 바꾸기 전 계정일 수 있어 그 결과를 버림
         * 찾지 못하면(오프라인, 권한) 기다림과 실패 까닭을 두고 다음에 앱을 열거나 지금 백업을 누를 때 다시 찾음
         * 화면을 떠나도 앱 범위에서 끝까지 감
         */
        suspend fun searchDrive(userAsked: Boolean = false) {
            val job =
                searchStart.withLock {
                    stopSearch()
                    // 앞 찾기가 다 멈춘 뒤에 켬. 먼저 켜면 앞 찾기가 끝나며 끈 기다림에 새 계정 백업이 먼저 올라감
                    store.update { it.copy(foundBackupWaiting = true) }
                    // 앞 계정에서 찾은 권유가 새 찾기가 실패해도 남지 않게
                    _foundBackup.value = null
                    finding.value = true
                    scope.launch {
                        val connected = store.current().accountKey
                        try {
                            val found = findBackup()
                            // 없을 때도 비움. 앞 계정에서 찾은 권유가 새 계정 화면에 남지 않게
                            _foundBackup.value = found
                            failures.searched(clock.now())
                            if (found == null) {
                                store.update { it.copy(foundBackupWaiting = false) }
                                // 누른 사람에게는 지금 백업, 앱을 열 때는 자동 백업. 누르지 않았는데 "다시 눌러주세요"가 뜨지 않게
                                if (userAsked) {
                                    backUpNow()
                                } else if (isDue()) {
                                    // 찾기 밖에서 돌림. 안에서 돌면 백업 내내 찾는 중으로 보이고 계정 바꾸기가 막힘
                                    scope.launch { runAutomatic(BackupTrigger.APP_OPEN) }
                                }
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: DriveException) {
                            // 드라이브를 읽지 못함. 기다림을 둬 고르기 전에 올리지 않음
                            // 아는 까닭만 화면에 둬 [지금 백업]으로 다시 찾게 함
                            if (error.kind != BackupFailure.UNKNOWN) failures.record(connected, error.kind) else notChecked(userAsked)
                        } catch (_: RestoreRunning) {
                            notChecked(userAsked, BackupSkip.BUSY)
                        } catch (_: Exception) {
                            notChecked(userAsked)
                        } finally {
                            finding.value = false
                        }
                    }.also { search = it }
                }
            job.join()
        }

        /** 도는 찾기를 멈춤. 시작하기 전에 취소된 찾기는 끝을 알리지 못해 여기서 끔. [searchStart]를 쥐고 부름 */
        suspend fun stopSearch() {
            search?.cancelAndJoin()
            finding.value = false
        }

        /** 복원 중이거나 까닭을 모르는 찾기 실패는 기록하지 않고, 누른 사람에게만 한 번 알림. 말없이 돌아오면 버튼이 고장 난 것처럼 보임 */
        private fun notChecked(userAsked: Boolean, reason: BackupSkip = BackupSkip.NOT_CHECKED) {
            if (userAsked) _skipped.tryEmit(reason)
        }
    }
}

private val BACKUP_EVERY = 24.hours

/** 앱으로 돌아올 때마다 전체 백업을 다시 해 보지 않게, 끝나지 않았거나 바뀐 것이 없던 뒤로 두는 간격 */
private val RECHECK_AFTER = 1.hours
private const val NUDGE_ENTRIES = 3
private const val NUDGE_LIMIT = 3
private const val NUDGE_HIDE = 14
