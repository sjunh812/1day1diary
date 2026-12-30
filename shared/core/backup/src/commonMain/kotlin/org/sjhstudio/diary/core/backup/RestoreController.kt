package org.sjhstudio.diary.core.backup

import androidx.room3.withWriteTransaction
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.datastore.BackupPrefs
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.model.PhotoProgress
import org.sjhstudio.diary.core.model.PhotoRun
import org.sjhstudio.diary.core.model.PhotoStop
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.core.model.RollbackRun
import org.sjhstudio.diary.core.model.WaitingPhotos
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.BackupScheduler
import org.sjhstudio.diary.core.platform.ErrorReporter
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.NetworkState
import org.sjhstudio.diary.core.platform.NoBackupScheduler
import org.sjhstudio.diary.core.platform.SaveTarget

abstract class BackupFilesController internal constructor(
    protected val catalog: Lazy<RestoreCatalog>,
    private val exporter: Lazy<BundleExporter>,
    protected val store: BackupStore,
    protected val scope: CoroutineScope,
    protected val gate: BackupGate
) : RestoreRepository {
    override suspend fun savedBackups(): List<BackupEntry> = orElseOnFailure(emptyList()) {
        val prefs = store.current()
        if (prefs.accountKey == null || prefs.accountKey != prefs.listedAccount) emptyList() else catalog.value.saved()
    }

    override suspend fun bundleEstimate(): BundleEstimate = exporter.value.estimate()

    override fun stagedTarget(name: String): SaveTarget = exporter.value.stagedTarget(name)

    override val folderRecreated: Flow<Boolean> = store.prefs.map { it.folderRecreated }

    override fun dismissFolderRecreated() {
        scope.launch { store.update { it.copy(folderRecreated = false) } }
    }

    /** 작업 폴더가 하나라 한 번에 하나만 만듦. 앱 안에 만든 파일은 둘 곳을 고를 때까지 쥠 */
    private val bundle = Mutex()

    /**
     * 앱을 나가도 이어 쓰게 시간을 받아 둠
     * 쓰다 만 파일을 지운 뒤에 시간과 표시를 돌려줌. 먼저 돌려주면 지우기 전에 앱이 꺼질 수 있음
     */
    override suspend fun writeBundle(target: SaveTarget, onProgress: (done: Int, total: Int) -> Unit): Unit = gate.longWork.holding {
        bundle.lock()
        try {
            exporter.value.write(target, onProgress)
        } finally {
            target.discard()
            if (!target.waiting) finishBundle()
        }
    }

    override suspend fun placeStaged(pick: suspend () -> String?): String? = exporter.value.place(pick)

    override suspend fun stagedPlaced(): Unit = gate.longWork.holding {
        try {
            exporter.value.placed()
        } finally {
            dropStaged()
        }
    }

    override suspend fun dropStaged() = withContext(NonCancellable) {
        clearStaged()
        finishBundle()
    }

    /** 앱을 열 때 불려 exporter를 화면 스레드에서 처음 만들지 않게 함 */
    private suspend fun clearStaged() = withContext(Dispatchers.IO) { quietly { exporter.value.clear() } }

    private suspend fun finishBundle() {
        withContext(NonCancellable) { quietly { store.update { it.copy(bundleStep = null) } } }
        bundle.unlock()
    }

    override suspend fun takeStoppedBundle(): BundleStep? {
        // 지금 만드는 중이면 멈춘 것이 아님
        if (!bundle.tryLock()) return null
        return try {
            // 저장했다고 적은 뒤 지우기 전에 꺼졌으면 표시 없이 파일만 남음
            clearStaged()
            store.current().bundleStep?.also { store.update { it.copy(bundleStep = null) } }
        } finally {
            bundle.unlock()
        }
    }
}

/** 시작한 복원. 실패하면 같은 백업으로 같은 일을 다시 함 */
private class RestoreAttempt(
    val shown: RestorePreparation.Ready,
    val mode: RestoreMode,
    val work: suspend (PreparedBackup) -> RestoreResult
) {
    val source = RestoreSource.of(shown.entry)
}

/** 일기를 들인 백업. 묶음 파일은 사진을 꺼낼 자리로 옮겨져 있음 */
private class Arrived(
    val ready: PreparedRestore,
    /** 이번 백업에서 다시 받아 고칠 손상 사진 */
    val repairs: List<LocalPhotoRow>
)

/**
 * [RestoreRepository]의 구현
 * 글을 먼저 합치고 사진은 그 뒤에 받아 받는 동안에도 일기를 볼 수 있음
 */
class RestoreController(
    catalog: Lazy<RestoreCatalog>,
    planner: Lazy<RestorePlanner>,
    private val applier: Lazy<MergeApplier>,
    private val fetcher: Lazy<PhotoFetcher>,
    legacy: Lazy<LegacyBackupImporter>,
    private val rollbackManager: Lazy<RollbackManager>,
    exporter: Lazy<BundleExporter>,
    private val db: Lazy<DiaryDatabase>,
    store: BackupStore,
    private val network: NetworkState,
    fileSystem: FileSystem,
    private val workDir: Path,
    private val applySettings: suspend (ManifestSettings) -> Unit,
    scope: CoroutineScope,
    gate: BackupGate = BackupGate(),
    private val scheduler: BackupScheduler = NoBackupScheduler,
    freeSpace: FreeSpace = FreeSpace { Long.MAX_VALUE },
    private val clock: Clock = Clock.System,
    private val lockOnHere: suspend () -> Boolean = { false },
    errors: ErrorReporter = ErrorReporter.None,
    failures: BackupFailureLog = BackupFailureLog(store, clock),
    /** 일기와 설정을 들이는 동안 감쌈. 배지가 이 사이 세기로 오늘 받은 것처럼 적히지 않게 함 */
    private val arriving: suspend (suspend () -> Unit) -> Unit = { it() },
    events: BackupEvents = object : BackupEvents {}
) : RestorePreparationController(
    catalog,
    planner,
    legacy,
    exporter,
    store,
    failures,
    errors,
    fileSystem,
    workDir,
    freeSpace,
    scope,
    gate,
    events
) {
    private val entries = EntryRestore()
    private val photos = PhotoRestore()
    private val downloads = DriveDownloads()

    private val _photoProgress = MutableStateFlow<PhotoProgress?>(null)
    override val photoProgress: StateFlow<PhotoProgress?> = _photoProgress.asStateFlow()
    override var lastPhotoRun: PhotoRun? = null
        private set

    private val _state = MutableStateFlow<RestoreState>(RestoreState.Idle)
    override val state: StateFlow<RestoreState> = _state.asStateFlow()

    /** 사본을 읽고 일기 수를 세는 일이 메인 스레드에서 돌지 않게 함 */
    override val rollback: Flow<RollbackInfo?> = flow { emitAll(rollbackManager.value.info) }.flowOn(Dispatchers.IO)

    private val _rollbackRun = MutableStateFlow(RollbackRun.IDLE)
    override val rollbackRun: StateFlow<RollbackRun> = _rollbackRun.asStateFlow()

    /**
     * 화면을 떠나도 끝까지 실행
     * 중간에 멈추면 일기는 돌아왔는데 되돌리기가 남음
     * 사진을 받는 중에 누르면 조용히 버리지 않고 끝난 뒤에 이어서 돌림
     */
    override suspend fun rollBack(): Boolean = scope.async {
        val before = _rollbackRun.getAndUpdate { if (it.isGoing) it else RollbackRun.RUNNING }
        if (before.isGoing) return@async false
        if (!gate.tryEnter()) {
            _rollbackRun.value = RollbackRun.WAITING
            gate.enter()
            _rollbackRun.value = RollbackRun.RUNNING
        }
        try {
            val done = orElseOnFailure(false) { rollbackManager.value.rollBack() }
            _rollbackRun.value = if (done) RollbackRun.IDLE else RollbackRun.FAILED
            // 바꾸기 결과는 이제 사실이 아님
            if (done && _state.value is RestoreState.Done) _state.value = RestoreState.Idle
            events.rolledBack(done)
            done
        } finally {
            gate.leave()
        }
    }.await()

    private val RollbackRun.isGoing: Boolean
        get() = this == RollbackRun.WAITING || this == RollbackRun.RUNNING

    override val restoring: Boolean
        get() = _state.value.let { it == RestoreState.WaitingForBackup || it == RestoreState.Merging || it is RestoreState.FetchingPhotos }

    override fun merge(shown: RestorePreparation.Ready) = entries.run(shown, RestoreMode.MERGE) { ready ->
        val backup = ready.backup
        if (backup != null) entries.mergeBackup(backup) else entries.importLegacy(requireNotNull(ready.legacy))
    }

    override fun replace(shown: RestorePreparation.Ready) =
        entries.run(shown, RestoreMode.REPLACE) { entries.replaceWith(requireNotNull(it.backup)) }

    /**
     * 실패한 복원을 사용자가 고른 그대로 다시 함
     * 바꾸기가 실패했는데 합치기로 넘어가지 않음
     */
    override fun retry() {
        entries.last?.let { entries.run(it.shown, it.mode, it.work) }
    }

    /**
     * 복원이 도는 중이면 뒤로 간 것뿐이라 그대로 둠
     * 실패한 복원이 다시 시도하려고 남긴 사본도 지움
     */
    override fun dismiss() {
        if (restoring) return
        _state.value = RestoreState.Idle
        // 이미 끝난 복원이라 취소로 세지 않고 사본만 지움
        entries.last?.let { super.discard(it.shown) }
    }

    override fun discard(shown: RestorePreparation.Ready) {
        events.restoreLeft(RestoreSource.of(shown.entry))
        super.discard(shown)
    }

    override suspend fun resumePhotos(): Boolean = downloads.resuming(cellularOnce = false)

    override fun fetchPhotosNow() {
        scope.launch { downloads.resuming(cellularOnce = true) }
    }

    override val waitingPhotos: Flow<WaitingPhotos?> =
        flow {
            val pending = db.value.backupDao().pendingFileCount()
            emitAll(combine(pending, store.prefsOrThrow, _photoProgress, downloads::waitingOf))
        }.flowOn(Dispatchers.IO)

    private inner class EntryRestore {
        /** 마지막으로 시작한 복원 */
        var last: RestoreAttempt? = null
            private set

        fun run(shown: RestorePreparation.Ready, mode: RestoreMode, work: suspend (PreparedBackup) -> RestoreResult) {
            if (restoring) return
            val attempt = RestoreAttempt(shown, mode, work).also { last = it }
            val ready = held?.takeIf { it.shown == shown }
            if (ready == null) {
                // 그사이 다른 백업을 준비함. 화면에 보인 것과 다른 백업을 들이지 않음
                failed(attempt, RestoreFailure.GONE)
                return
            }
            _state.value = RestoreState.Merging
            scope.launch {
                // 도는 백업이 있으면 끝날 때까지 기다림
                // 복원을 조용히 버리지 않고, 멈춘 것처럼 보이지 않게 기다린다고 알림
                if (!gate.tryEnter()) {
                    _state.value = RestoreState.WaitingForBackup
                    gate.enter()
                    _state.value = RestoreState.Merging
                }
                try {
                    val result = work(ready)
                    _state.value = RestoreState.Done(result)
                    events.restored(attempt.source, mode, result)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: NoRoomForRollback) {
                    failed(attempt, RestoreFailure.NO_SPACE)
                } catch (_: Exception) {
                    failed(attempt, RestoreFailure.OTHER)
                } finally {
                    gate.leave()
                }
            }
        }

        private fun failed(attempt: RestoreAttempt, reason: RestoreFailure) {
            _state.value = RestoreState.Failed(reason)
            events.restoreFailed(attempt.source, attempt.mode, reason)
        }

        suspend fun importLegacy(plan: LegacyPlan): RestoreResult {
            val result = legacy.value.apply(plan, arriving)
            release()
            // 받아 둔 파일 지우기는 곁일. 실패라고 하면 이미 들어온 일기를 두고 복원 실패로 말함
            quietly { copies.clearPicked() }
            return result
        }

        suspend fun replaceWith(ready: PreparedRestore): RestoreResult {
            val backup = ready.plan.items.map { it.first }
            lateinit var arrived: Arrived
            arriving {
                rollbackManager.value.replace(backup, SOURCE_DRIVE)
                arrived = arrive(ready)
            }
            return settle(MergeCounts(backup.count { it.entry.deletedAt == null }, 0, 0), arrived).copy(replaced = true)
        }

        suspend fun mergeBackup(ready: PreparedRestore): RestoreResult {
            // 미리보기 뒤에 일기를 고쳤을 수 있어 합치기 직전의 기기 상태로 다시 판단
            // 가른 뒤 쓰기 전에 저장한 일기를 덮어쓰지 않게 가르기부터 한 트랜잭션에 넣음
            lateinit var counts: MergeCounts
            lateinit var arrived: Arrived
            arriving {
                counts =
                    db.value.withWriteTransaction {
                        applier.value.apply(applier.value.plan(ready.plan.items.map { it.first }, ready.fromOtherDevice), SOURCE_DRIVE)
                    }
                arrived = arrive(ready)
            }
            return settle(counts, arrived)
        }

        /**
         * 합친 일기 곁의 사진 줄과 설정. 설정을 쓰지 못해도 복원이 실패했다고 하지 않고 사진을 마저 받음
         */
        private suspend fun arrive(ready: PreparedRestore): Arrived {
            // 아래 일은 사진이 많으면 오래 걸림. 그사이 앱이 꺼져도 남은 사진을 이어서 꺼내게 파일부터 옮김
            // 옮기지 못하면 있던 자리에서 꺼냄
            val bundle = ready.bundle?.let { picked -> orElseOnFailure(picked) { photos.holdBundle(picked) } }
            val inBackup = ready.manifest.media.filter { it.inBackup }.mapTo(HashSet()) { it.sha256 }
            quietly { applier.value.revive(inBackup) }
            quietly { applySettings(ready.manifest.settings) }
            // 드라이브의 사진은 여러 백업이 공유. 백업 당시 확인하지 못한 사본도 지금 받을 수 있으면 내용 검증 뒤 복구
            // 파일에 없는 손상 사진도 고치지 못한 장수에 넣음
            val candidates = ready.manifest.media.mapTo(HashSet()) { it.sha256 }
            return Arrived(ready.copy(bundle = bundle), orElseOnFailure(emptyList()) { applier.value.damaged(candidates) })
        }

        private suspend fun settle(counts: MergeCounts, arrived: Arrived): RestoreResult {
            val ready = arrived.ready
            // 파일에서 복원한 것은 드라이브 백업이 있다는 뜻이 아님
            // 드라이브에서 복원했으면 남은 사진은 그 계정 드라이브에만 있음
            quietly {
                store.update {
                    if (ready.bundle == null) {
                        val at = Instant.fromEpochMilliseconds(ready.manifest.createdAt)
                        it.copy(restoredBackupAt = at, photoAccount = it.accountKey, photoAccountLabel = it.accountLabel)
                    } else {
                        it.copy(photoAccount = null, photoAccountLabel = null)
                    }
                }
            }
            // 받아 둔 사본 지우기도 곁일. 실패라고 하면 다시 시도로 같은 백업을 또 합침
            quietly { fileSystem.delete(ready.snapshot, mustExist = false) }
            release()
            return photos.fetchPhotos(counts, ready, arrived.repairs)
        }
    }

    private inner class PhotoRestore {
        suspend fun fetchPhotos(counts: MergeCounts, ready: PreparedRestore, repairs: List<LocalPhotoRow>): RestoreResult {
            val dao = db.value.backupDao()
            // 일기는 이미 합침
            // 여기서 세기에 실패해도 복원 실패로 하지 않음. 실패라고 하면 다시 시도가 할 일이 없어 멈춰 보임
            val entries = orElseOnFailure(counts.added + counts.updated + counts.keptBoth) { dao.visibleEntryCount() }
            val before = orElseOnFailure(emptyList()) { dao.pendingFiles() }
            // 파일에 없는 사진은 꺼낼 수 없어 진행 수에서 뺌
            val absent = ready.manifest.media.filter { ready.bundle != null && !it.inBackup }.mapTo(HashSet()) { it.sha256 }
            val repairable = repairs.filterNot { it.sha256 in absent }
            val total = before.size + repairable.size
            _state.value = RestoreState.FetchingPhotos(entries, 0, total)
            val tally = PhotoTally()
            // 글은 이미 합침
            // 남은 사진은 다음에 앱을 열 때 이어 받음
            val stop =
                receiving(if (ready.bundle == null) PhotoStop.NETWORK else PhotoStop.INTERRUPTED) {
                    val zip = ready.bundle
                    watchingPhotos(total, tally, repairs) { watch ->
                        val progress = { done: Int, all: Int ->
                            watch(done, all)
                            _state.value = RestoreState.FetchingPhotos(entries, done, all)
                        }
                        if (zip != null) {
                            fetcher.value.fetchFrom(zip, tally, repairable, progress)
                        } else {
                            fetcher.value.fetch(lookOnDrive(repairs), tally, repairs, progress)
                        }
                    }
                    // 다 꺼냈을 때만 지움
                    // 멈췄으면 파일을 두어 앱을 다시 열 때 이음
                    if (zip != null) dropBundle(zip)
                }
            quietly { rememberStop(stop, tally.notThere) }
            val pending = orElseOnFailure(null) { dao.pendingFiles() } ?: tally.remaining(before)
            val left = pending.size
            // 백업에 없는 사진은 앱을 다시 열어도 오지 않아 남은 사진으로 세지 않음
            val onOriginal = if (ready.bundle == null) minOf(left, tally.notThere) else pending.count { it.sha256 in absent }
            return RestoreResult(
                entriesAdded = counts.added,
                entriesUpdated = counts.updated,
                entriesKeptBoth = counts.keptBoth,
                entriesToTrash = counts.toTrash,
                photosRestored = tally.fetched,
                photosMissing = tally.broken,
                photosUnrepaired = tally.unrepaired(repairs),
                photosPending = left - onOriginal,
                fromFile = ready.bundle != null,
                photosOnOriginal = onOriginal,
                // 이 휴대폰에 이미 잠금이 있으면 다시 설정하라고 하지 않음
                lockWasOn = ready.manifest.settings.lockEnabled && !lockOnHere(),
                photosStop = stop
            )
        }

        /**
         * 받을 사진을 드라이브에서 찾고, 드라이브에 있는 사진을 백업된 사진으로 적음
         * 적지 않으면 방금 드라이브에서 받은 사진을 다음 백업까지 "대기"로 셈
         */
        suspend fun lookOnDrive(repairs: List<LocalPhotoRow> = emptyList()): DrivePhotos {
            val account = store.current().accountKey
            val found = fetcher.value.look(repairs)
            // 확인값이 없는 사본은 내용을 몰라 백업된 사진으로 적지 않음
            val verified = found.files.values.mapNotNull { copies -> copies.firstOrNull { it.sha256 != null } }
            if (account != null) quietly { db.value.backupDao().confirmListed(account, verified, clock.now()) }
            return found
        }

        /**
         * 사진을 받다 멈춘 까닭
         * 끝까지 돌았으면 null, 달리 까닭을 모르면 [cut]
         */
        suspend fun receiving(cut: PhotoStop, work: suspend () -> Unit): PhotoStop? {
            val connected = store.current().accountKey
            return try {
                work()
                null
            } catch (_: CancellationException) {
                // 복원 자체가 취소됐으면 그대로 멈추고, 사진 요청만 끊겼으면 남은 사진을 알림
                currentCoroutineContext().ensureActive()
                PhotoStop.INTERRUPTED
            } catch (_: NoRoomForPhotos) {
                PhotoStop.NO_SPACE
            } catch (error: DriveException) {
                if (error.kind == BackupFailure.AUTH) {
                    // 백업 화면에 [다시 연결]이 뜨게 함
                    failures.record(connected, error.kind)
                    PhotoStop.ACCOUNT
                } else {
                    cut
                }
            } catch (_: Exception) {
                cut
            }
        }

        /**
         * 멈춘 까닭을 남겨 앱을 다시 열어도 화면이 사실을 말하게 함
         * 다 받았으면 사진이 온 계정도 잊음
         */
        suspend fun rememberStop(stop: PhotoStop?, notThere: Int) {
            val done = db.value.backupDao().pendingFiles().isEmpty()
            store.update {
                it.copy(
                    photoStop = stop,
                    photosUnreachable = notThere,
                    photoAccount = it.photoAccount.takeUnless { done },
                    photoAccountLabel = it.photoAccountLabel.takeUnless { done }
                )
            }
            if (stop == PhotoStop.NETWORK) retryWhenConnected(wifiOnly = !store.current().photosOnCellular)
        }

        /**
         * 고른 파일을 사진을 다 꺼낼 때까지 둘 자리로 옮김
         * 새로 고른 파일과 자리를 나누고, 앱이 꺼져도 남은 사진을 이어서 꺼낼 수 있게 함
         * 돌려주는 것은 옮긴 자리
         */
        suspend fun holdBundle(zip: Path): Path {
            val held = heldBundle
            held.parent?.let(fileSystem::createDirectories)
            // 기한부터 적음. 옮긴 뒤 앱이 꺼지면 기한 없는 파일로 보고 지움
            val previous = store.readOrThrow().unpackUntil
            store.update { it.copy(unpackUntil = clock.now() + KEEP_BUNDLE) }
            try {
                fileSystem.atomicMove(zip, held)
            } catch (error: IOException) {
                // 먼저 보관한 파일의 기한이 늘지 않게 되돌림
                store.update { it.copy(unpackUntil = previous) }
                throw error
            }
            return held
        }

        private suspend fun dropBundle(zip: Path = heldBundle) {
            fileSystem.delete(zip, mustExist = false)
            // 옮기지 못한 파일에서 꺼냈으면 먼저 보관한 파일의 기한은 그대로 둠
            if (zip == heldBundle) store.update { it.copy(unpackUntil = null) }
        }

        /**
         * 앱이 꺼지거나 공간이 차서 다 꺼내지 못한 파일에서 이음
         * 일기 사본이라 오래 두지 않음
         * 지난 뒤에는 그 파일을 다시 고르면 남은 사진이 돌아옴
         */
        suspend fun unpackLeftovers() {
            if (!holdsBundle) return
            val until = store.readOrThrow().unpackUntil
            val total = db.value.backupDao().pendingFiles().size
            if (total == 0 || until == null || clock.now() >= until) {
                dropBundle()
                store.update { it.copy(photoStop = null) }
                return
            }
            val tally = PhotoTally()
            val stop =
                receiving(PhotoStop.INTERRUPTED) {
                    watchingPhotos(total, tally) { watch -> fetcher.value.fetchFrom(heldBundle, tally, onProgress = watch) }
                    dropBundle()
                }
            rememberStop(stop, tally.notThere)
        }

        /** 앱을 나가도 사진을 계속 받게 시스템에 알리고 진행을 내보냄 */
        suspend fun <T> watchingPhotos(
            total: Int,
            tally: PhotoTally,
            repairs: List<LocalPhotoRow> = emptyList(),
            work: suspend (watch: (done: Int, all: Int) -> Unit) -> T
        ): T {
            lastPhotoRun = null
            _photoProgress.value = PhotoProgress(0, total)
            return try {
                // 시스템에 맡기지 못해도 지금 받는 사진은 계속 받음
                quietly { scheduler.keepRestoreRunning() }
                work { done, all -> _photoProgress.value = PhotoProgress(done, all) }
            } finally {
                // 진행 값이 사라지는 것을 보고 끝을 읽으니 결과를 먼저 적음
                lastPhotoRun = withContext(NonCancellable) { runOf(tally, repairs) }
                _photoProgress.value = null
            }
        }

        /** 진행 숫자에는 받지 못한 장도 들어 있어 실제로 받은 수와 남은 수로 적음 */
        private suspend fun runOf(tally: PhotoTally, repairs: List<LocalPhotoRow>): PhotoRun {
            val left = orElseOnFailure(0) { db.value.backupDao().pendingFiles().size }
            val unavailable = tally.broken + tally.notThere + tally.unrepaired(repairs)
            return PhotoRun(tally.fetched, (left - tally.notThere).coerceAtLeast(0), unavailable)
        }

        /** 앱을 다시 열 때 이어서 꺼낼 파일이 있는지 */
        val holdsBundle: Boolean
            get() = fileSystem.exists(heldBundle)

        private val heldBundle: Path
            get() = workDir / UNPACKING / BUNDLE
    }

    /** 예약하지 못해도 멈춘 까닭은 이미 적어 앱을 다시 열면 이어 받음 */
    private fun retryWhenConnected(wifiOnly: Boolean) = quietly { scheduler.waitForPhotoNetwork(wifiOnly) }

    private inner class DriveDownloads {
        /**
         * 드라이브에서 남은 사진을 받음
         * 네트워크를 기다려야 하면 true
         */
        private suspend fun fromDrive(cellularOnce: Boolean): Boolean {
            val prefs = store.current()
            val wifiOnly = !cellularOnce && !prefs.photosOnCellular
            val nothingLeft = db.value.backupDao().pendingFiles().isEmpty()
            return when {
                nothingLeft -> {
                    if (prefs.photoStop != null || prefs.photosUnreachable != 0 || prefs.photoAccount != null) photos.rememberStop(null, 0)
                    false
                }

                // 다른 계정 드라이브에는 없는 사진이라 묻지 않음
                prefs.photosOnOtherAccount -> {
                    store.update { it.copy(photoStop = PhotoStop.OTHER_ACCOUNT) }
                    false
                }

                prefs.accountKey == null -> {
                    // 이어 받을 곳이 없음. 멈춘 까닭을 지워 파일을 다시 선택하라고 알림
                    if (!photos.holdsBundle) store.update { it.copy(photoStop = null) }
                    false
                }

                !network.isConnected -> waitFor(PhotoStop.NETWORK, wifiOnly)

                wifiOnly && !network.isUnmetered -> waitFor(PhotoStop.WIFI, wifiOnly)

                else -> receiveFromDrive()
            }
        }

        private suspend fun waitFor(stop: PhotoStop, wifiOnly: Boolean): Boolean {
            store.update { it.copy(photoStop = stop) }
            retryWhenConnected(wifiOnly)
            return true
        }

        private suspend fun receiveFromDrive(): Boolean {
            val tally = PhotoTally()
            val stop =
                photos.receiving(PhotoStop.NETWORK) {
                    val found = photos.lookOnDrive()
                    if (found.reachable > 0) {
                        photos.watchingPhotos(found.reachable, tally) { watch -> fetcher.value.fetch(found, tally, emptyList(), watch) }
                    } else {
                        tally.notThere = found.notThere
                    }
                }
            photos.rememberStop(stop, tally.notThere)
            return stop == PhotoStop.NETWORK
        }

        /**
         * 백업이나 복원이 돌고 있으면 그 일이 끝난 뒤에 다시 불러야 함
         * 앱으로 돌아올 때 화면 스레드에서 불러 기기 일은 밖에서
         */
        suspend fun resuming(cellularOnce: Boolean): Boolean = withContext(Dispatchers.IO) {
            quietly { if (rollbackManager.value.expire()) events.rollbackExpired() }
            quietly { clearAbandonedCopies() }
            if (!gate.tryEnter()) return@withContext true
            try {
                quietly { photos.unpackLeftovers() }
                orElseOnFailure(false) { fromDrive(cellularOnce) }
            } finally {
                gate.leave()
            }
        }

        fun waitingOf(pending: Int, prefs: BackupPrefs, running: PhotoProgress?): WaitingPhotos? {
            val left = if (running != null) running.total - running.done else pending - prefs.photosUnreachable
            val stopped =
                when {
                    prefs.photosOnOtherAccount -> PhotoStop.OTHER_ACCOUNT

                    // 사진이 온 계정을 다시 연결함. 앱을 다시 열거나 지금 받기로 이어 받음
                    prefs.photoStop == PhotoStop.OTHER_ACCOUNT -> PhotoStop.INTERRUPTED

                    // 끊긴 연결을 다시 이음. "다시 연결하면"이 남으면 누를 것이 없음
                    prefs.photoStop == PhotoStop.ACCOUNT && prefs.accountKey != null && prefs.lastFailure != BackupFailure.AUTH ->
                        PhotoStop.INTERRUPTED

                    // 드라이브를 쓰지 않으면 남은 사진은 파일에서만 옴
                    else -> prefs.photoStop ?: if (prefs.accountKey == null) PhotoStop.FILE else PhotoStop.INTERRUPTED
                }
            val account = prefs.photoAccountLabel.takeIf { stopped == PhotoStop.OTHER_ACCOUNT }
            return WaitingPhotos(left, stopped.takeIf { running == null }, account).takeIf { left > 0 }
        }
    }

    private companion object {
        const val SOURCE_DRIVE = "drive"
        const val UNPACKING = "unpacking"
        const val BUNDLE = "bundle.zip"
        val KEEP_BUNDLE = 7.days
    }
}
