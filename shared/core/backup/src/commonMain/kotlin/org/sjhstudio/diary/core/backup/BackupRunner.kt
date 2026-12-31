package org.sjhstudio.diary.core.backup

import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import okio.FileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.database.BackupMediaEntity
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.datastore.BackupPrefs
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.drive.ChunkResult
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveLocalFileFailure
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.drive.SMALL_UPLOAD_LIMIT
import org.sjhstudio.diary.core.drive.listAll
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BackupProgress
import org.sjhstudio.diary.core.model.BackupStep
import org.sjhstudio.diary.core.model.fileStamp
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.BackupNotifier
import org.sjhstudio.diary.core.platform.DeviceName
import org.sjhstudio.diary.core.platform.DriveAccount
import org.sjhstudio.diary.core.platform.DriveAuthorizer
import org.sjhstudio.diary.core.platform.NetworkState
import org.sjhstudio.diary.core.platform.TokenResult
import org.sjhstudio.diary.core.platform.isIntact

/**
 * 앱 정보
 * 목록 파일에 적음
 */
data class BackupAppInfo(val versionName: String, val versionCode: Int, val platform: String)

/** 한 번 돈 결과 */
sealed interface BackupOutcome {
    /** [photosUnusable]은 기기에서 깨지거나 없어져 올릴 수 없는 사진. [photosLeft]에 들지 않음 */
    data class Done(
        val photosUploaded: Int,
        val photosLeft: Int,
        val photosUnusable: Int = 0,
        /** Wi-Fi를 기다리는 사진과 함께 남은, 드라이브에 들어가지 않는 사진. [photosLeft]에 듦 */
        val photosWithoutRoom: Int = 0
    ) : BackupOutcome

    data class Failed(val kind: BackupFailure) : BackupOutcome

    /** 다른 백업이나 복원이 도는 중이거나 기록 이전이 끝나지 않음 */
    data object Busy : BackupOutcome

    /** 자동 백업인데 마지막 성공 뒤로 바뀐 것이 없음 */
    data object Unchanged : BackupOutcome

    /**
     * 휴지통까지 비어 일기가 한 편도 없음
     * 새 휴대폰이나 실수로 비운 앱의 빈 백업이 앞선 백업을 가리지 않게 올리지 않음
     */
    data object Empty : BackupOutcome
}

/**
 * 오래 실패했을 때의 알림
 * [text]는 까닭에 맞는 제목과 본문
 * 까닭을 모르면 null
 */
class BackupAlerts(
    private val notifier: BackupNotifier,
    private val folderText: suspend () -> Pair<String, String>,
    private val text: suspend (BackupFailure?) -> Pair<String, String>
) {
    suspend fun schedule(at: Instant, failure: BackupFailure?) {
        val (title, body) = text(failure)
        notifier.schedule(at, title, body)
    }

    /** 사용자가 지운 백업 폴더를 새로 만들었다고 한 번 알림(`docs/backup.md` "지운 폴더") */
    suspend fun folderRecreated() {
        val (title, body) = folderText()
        notifier.show(title, body)
    }
}

/**
 * 백업 상태 기계(data-model.md)
 * 사진 → 스냅샷 → 목록 파일 순서로 올리고, 파일마다 드라이브의 확인값을 견준 뒤에만 완료
 * 사진 이름이 내용 확인값이라 몇 번을 다시 올려도 결과가 같음
 */
class BackupRunner(
    private val db: DiaryDatabase,
    private val drive: DriveApi,
    private val authorizer: DriveAuthorizer,
    private val store: BackupStore,
    private val network: NetworkState,
    private val deviceName: DeviceName,
    private val fileSystem: FileSystem,
    private val mediaDir: Path,
    private val workDir: Path,
    private val app: BackupAppInfo,
    private val readme: suspend () -> String,
    private val settings: suspend () -> ManifestSettings,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val alerts: BackupAlerts? = null,
    private val gate: BackupGate = BackupGate(),
    private val dataReady: suspend () -> Boolean = { true },
    private val events: BackupEvents = object : BackupEvents {},
    // 사진 올리기 작업자의 디스패처
    // 시험은 비워 두어 부르는 쪽 가상 시간에서 돎
    private val io: CoroutineContext = Dispatchers.IO
) {
    private val failures = BackupFailureLog(store, clock, alerts)
    private val _progress = MutableStateFlow<BackupProgress?>(null)

    private val changes = BackupChanges()
    private val photosToUpload = PhotoUploads()
    private val snapshots = SnapshotUploads()
    private val uploader = DriveUploader()

    /**
     * 도는 동안의 단계와 숫자
     * 홈과 설정이 같이 봄
     */
    val progress: StateFlow<BackupProgress?> = _progress.asStateFlow()

    /** [cellularOnce]는 사용자가 이번만 모바일 데이터로 사진을 올리겠다고 고른 경우 */
    suspend fun run(cellularOnce: Boolean = false): BackupOutcome =
        events.reporting(BackupTrigger.MANUAL) { running(cellularOnce, automatic = false) }

    private suspend fun running(cellularOnce: Boolean, automatic: Boolean, stillAllowed: suspend () -> Boolean = { true }): BackupOutcome =
        runCatchingFailure {
            // 기록 이전이 끝나기 전의 일기는 일부뿐
            // 그 상태를 가장 새 백업으로 남기지 않음
            if (!dataReady() || !gate.tryEnter()) return@runCatchingFailure BackupOutcome.Busy
            try {
                // 잠금을 쥔 뒤 다시 봄. 앞서 본 뒤 계정이 바뀌어도 새 드라이브를 찾기 전에 올리지 않게
                // 재시도·지금 백업도 이 자리를 지나 찾은 백업에 답하기 전에는 올리지 않음
                val prefs = store.readOrThrow()
                if (prefs.foundBackupWaiting || !stillAllowed()) return@runCatchingFailure BackupOutcome.Unchanged
                if (db.backupDao().entryRows() == 0) return@runCatchingFailure BackupOutcome.Empty
                // 끝난 뒤에 적음. 도중에 멈추거나 앱이 꺼진 백업은 다음에 열 때 바로 이음
                runCatchingFailure { backUp(cellularOnce, automatic) }
                    .also { quietly { store.updateIfConnected(prefs.accountKey) { it.copy(lastAttemptAt = clock.now()) } } }
            } finally {
                clearOutgoing()
                _progress.value = null
                gate.leave()
            }
        }

    /**
     * 자동 백업
     * 일기, 사진, 설정이 마지막 성공 뒤로 그대로이고 그 백업이 드라이브에 있으면 올리지 않음(contracts/backup-flow.md)
     * 올리지 못한 사진이 남아 있어도 이번에 더 올릴 수 없으면 같음
     * 같은 내용 백업이 쌓이면 최근 5개 시점이 밀려남
     */
    suspend fun runIfChanged(trigger: BackupTrigger = BackupTrigger.AUTO, stillAllowed: suspend () -> Boolean = { true }): BackupOutcome =
        events.reporting(trigger) {
            runCatchingFailure {
                val prefs = store.readOrThrow()
                val nothingToUpload = prefs.photosNotBackedUp == 0 || !mayUploadPhotos(prefs.photosOnCellular)
                if (nothingToUpload && !changes.repaired(prefs.unusablePhotos) && changes.sameAsLastBackup(prefs, changes.fingerprint())) {
                    // 사진이 남은 채 건너뛰는 것은 올릴 수 없는 연결일 때뿐. 드라이브가 차서 남은 것이 아니면 Wi-Fi 기다림으로 적음
                    val waiting = prefs.photosNotBackedUp > 0 && prefs.bytesShort == 0L
                    store.updateIfConnected(prefs.accountKey) { it.copy(lastAttemptAt = clock.now(), photosWaitingForWifi = waiting) }
                    failures.unchanged(prefs.accountKey)
                    BackupOutcome.Unchanged
                } else {
                    running(cellularOnce = false, automatic = true, stillAllowed)
                }
            }
        }

    /** 지금 연결로 사진을 올려도 되는지 */
    internal fun mayUploadPhotos(onCellular: Boolean) = network.isUnmetered || onCellular

    /**
     * 임시 사본을 지우지 못해도 잠금은 풀어야 함
     * 남은 사본은 다음 백업이 덮어씀
     */
    private fun clearOutgoing() {
        try {
            fileSystem.deleteRecursively(workDir / OUTGOING, mustExist = false)
        } catch (_: IOException) {
            return
        }
    }

    /**
     * 어떤 실패도 앱을 끄지 않게 결과로 바꿈
     * 멈추라는 신호만 그대로 내보냄
     * 저장 공간이 차면 SQLite 예외가, 공용 와이파이의 안내 페이지를 받으면 JSON 예외가 옴
     * 예외 메시지에는 일기 내용이 섞일 수 있어 어디에도 적지 않고 종류만 남김
     */
    private suspend fun runCatchingFailure(block: suspend () -> BackupOutcome): BackupOutcome {
        val connectedAtStart = store.current().accountKey
        return try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: NoRoomForText) {
            fail(connectedAtStart, error.kind, error.bytesShort)
        } catch (error: DriveException) {
            fail(connectedAtStart, error.kind)
        } catch (_: IOException) {
            fail(connectedAtStart, BackupFailure.LOCAL_IO)
        } catch (_: Exception) {
            fail(connectedAtStart, BackupFailure.UNKNOWN)
        }
    }

    private suspend fun fail(accountKey: String?, kind: BackupFailure, bytesShort: Long = 0): BackupOutcome {
        failures.record(accountKey, kind, onWifi = network.isUnmetered, bytesShort)
        return BackupOutcome.Failed(kind)
    }

    private fun step(step: BackupStep, done: Int = 0, total: Int = 0, bytesDone: Long = 0, bytesTotal: Long = 0) {
        _progress.value = BackupProgress(step, done, total, bytesDone, bytesTotal)
    }

    private suspend fun backUp(cellularOnce: Boolean, automatic: Boolean): BackupOutcome {
        val fingerprint = changes.fingerprint()
        step(BackupStep.Preparing)
        val account = signedIn()
        // 성공 기록은 시작할 때 연결돼 있던 계정의 것
        val connectedAtStart = store.readOrThrow().accountKey
        val deviceId = store.deviceId()
        val folders = openFolders(account)

        step(BackupStep.Snapshotting)
        val now = clock.now()
        val base = snapshotBaseName(fileStamp(now, timeZone()), deviceName.current(), deviceId)
        val snapshot = SnapshotWriter(db, fileSystem).write(workDir / OUTGOING / "$base.db")
        val packed = snapshots.pack(snapshot, base)

        val photos = photosToUpload.sendPhotos(snapshot, packed, folders, account, now, cellularOnce)
        // 사진을 더 올리지 못했고 글도 그대로면 같은 내용 백업
        if (automatic && photos.uploaded.isEmpty() && changes.sameAsLastBackup(store.readOrThrow(), fingerprint)) {
            store.updateIfConnected(connectedAtStart) {
                it.copy(
                    photosNotBackedUp = photos.left,
                    photosWaitingForWifi = photos.waitingForWifi,
                    photoRoom = photos.room,
                    unusablePhotos = photos.unusable
                )
            }
            failures.unchanged(connectedAtStart, photos.bytesShort)
            return BackupOutcome.Unchanged
        }

        val snapshotFile = snapshots.sendSnapshot(packed, folders, deviceId)
        val manifest = snapshots.sendManifest(base, snapshot, packed, photos, folders, deviceId, now)

        step(BackupStep.Verifying)
        check(snapshotFile.id.isNotEmpty())
        db.rememberBases(snapshot.path)
        store.updateIfConnected(connectedAtStart) {
            it.copy(
                lastSuccessAt = now,
                lastSuccessSnapshot = base,
                lastSuccessFingerprint = fingerprint,
                bytesShort = photos.bytesShort,
                failingSince = null,
                lastFailure = BackupFailure.NO_SPACE.takeIf { photos.bytesShort > 0 },
                photosNotBackedUp = photos.left,
                photosWaitingForWifi = photos.waitingForWifi,
                photoRoom = photos.room,
                unusablePhotos = photos.unusable
            )
        }

        step(BackupStep.Pruning)
        // 성공은 이미 적었음
        // 뒷정리가 실패해도 백업은 끝났고 정리는 다음 백업이 다시 함
        quietly {
            failures.stillFine(now)
            snapshots.prune(folders, deviceId, now, photos.damaged, manifest)
        }
        return BackupOutcome.Done(photos.uploaded.size, photos.left, photos.unusable.size, photos.withoutRoom)
    }

    private suspend fun signedIn(): DriveAccount = when (val token = authorizer.accessToken()) {
        is TokenResult.Token -> token.account
        TokenResult.NeedsUser -> throw DriveException(BackupFailure.AUTH)
        is TokenResult.Failed -> throw DriveException(token.kind)
    }

    private suspend fun openFolders(account: DriveAccount): DriveFolders {
        val before = store.readOrThrow()
        val folders = DriveLayout(drive, fileSystem).ensure(workDir / OUTGOING, readme())
        // 처음 백업이나 다른 계정이면 지운 폴더가 아니라 원래 없던 폴더
        val recreated = folders.created && before.rootFolderId != null && before.rootFolderAccount == account.key
        store.update {
            it.copy(rootFolderId = folders.root, rootFolderAccount = account.key, folderRecreated = it.folderRecreated || recreated)
        }
        if (recreated) quietly { alerts?.folderRecreated() }
        return folders
    }

    /** 사진을 올린 결과 */
    private class PhotoRound(
        val local: List<LocalPhotoRow>,
        /** 복원한 뒤 아직 받지 못한 사진과, 이 기기가 파일을 잃었지만 드라이브에 있는 사진. 목록 파일이 [local]과 함께 가리킴 */
        val elsewhere: List<LocalPhotoRow>,
        val inBackup: Set<String>,
        val uploaded: Set<String>,
        val unusable: Set<String>,
        val left: Int,
        val bytesShort: Long,
        val damaged: List<DriveFile>,
        /** 사진을 올릴 수 없는 연결이라 올릴 사진을 남김 */
        val waitingForWifi: Boolean,
        /** 다음에 올릴 사진과 함께 남은, 드라이브에 들어가지 않는 사진 */
        val withoutRoom: Int,
        /** 사진까지 올린 뒤 남은 드라이브 공간 */
        val room: Long?
    )

    /** [unknown]은 드라이브가 확인값을 주지 않고 이 기기에도 견줄 사진이 없는 파일 */
    private class CheckedPhotos(val damaged: List<DriveFile>, val verified: List<DriveFile>, val unknown: List<DriveFile>)

    /** 올린 목록 파일 */
    private class SentManifest(val manifest: Manifest, val path: Path, val file: DriveFile)

    private sealed interface Sent {
        data class Uploaded(val sha256: String, val bytes: Long) : Sent

        data class Unusable(val sha256: String) : Sent

        data object NoSpace : Sent
    }

    private inner class BackupChanges {
        suspend fun sameAsLastBackup(prefs: BackupPrefs, fingerprint: String): Boolean =
            prefs.lastSuccessFingerprint == fingerprint && stillOnDrive(prefs.lastSuccessSnapshot)

        /** 깨졌던 사진 파일이 돌아왔으면 올릴 수 있음 */
        suspend fun repaired(unusable: Set<String>): Boolean {
            if (unusable.isEmpty()) return false
            return db.backupDao().localPhotoFiles().any { row ->
                row.sha256 in unusable && row.fileName?.let { fileSystem.isIntact(mediaDir / it, row.sha256) } == true
            }
        }

        private suspend fun exists(name: String, kind: String): Boolean =
            drive.list(DriveQuery(name = name, props = mapOf(DriveLayout.KEY_KIND to kind))).files.isNotEmpty()

        /**
         * 사용자가 드라이브에서 지웠으면 일기가 그대로여도 백업이 없는 것
         * 연결 권한을 잃었으면 재연결을 알리고 일시적인 조회 실패는 다음 기회에 확인
         */
        private suspend fun stillOnDrive(snapshot: String?): Boolean {
            if (snapshot == null) return false
            return try {
                exists("$snapshot.json", DriveLayout.KIND_MANIFEST) &&
                    (exists("$snapshot$PACKED_SUFFIX", DriveLayout.KIND_SNAPSHOT) || exists("$snapshot.db", DriveLayout.KIND_SNAPSHOT))
            } catch (error: CancellationException) {
                throw error
            } catch (error: DriveException) {
                if (error.kind == BackupFailure.AUTH) throw error
                true
            } catch (_: Exception) {
                true
            }
        }

        suspend fun fingerprint(): String {
            val dao = db.backupDao()
            // 2.8.1까지의 목록에는 잃은 사진이 없어, 업데이트한 뒤 한 번은 새 목록을 올림
            val lost = dao.missingFiles().size.takeIf { it > 0 }?.let { "|lost=$it" }.orEmpty()
            return "${dao.entriesFingerprint()}|${dao.mediaFingerprint()}|${settings()}$lost"
        }
    }

    private inner class PhotoUploads {
        suspend fun sendPhotos(
            snapshot: Snapshot,
            packed: OutgoingSnapshot,
            folders: DriveFolders,
            account: DriveAccount,
            now: Instant,
            cellularOnce: Boolean
        ): PhotoRound {
            val props = mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_PHOTO)
            val listed = drive.listAll(DriveQuery(parentId = folders.media, props = props))
            // 깨진 사본은 없는 사진으로 보아 다시 올리고 뒷정리에서 휴지통에 넣음
            val local = snapshot.photos.onePerPhoto(fileSystem, mediaDir)
            // 목록 파일에 없으면 다른 기기가 마지막 사본을 정리함. 지금 드라이브에 없어도 다른 기기가 나중에 올릴 수 있음
            val elsewhere = snapshot.pendingFiles + snapshot.lostFiles
            val checked = checkPhotos(listed, local)
            val driveHashes = checked.verified.mapTo(HashSet(), ::hashOf)
            val dao = db.backupDao()
            // 드라이브가 원본
            // 표에는 있는데 드라이브에 없어진 사진은 잊고 다시 올림
            dao.forget(account.key, dao.confirmed(account.key).map { it.sha256 }.filter { it !in driveHashes })
            dao.confirmListed(account.key, checked.verified, now)

            // 이 기기에 없는 사진은 내용을 확인하지 못해도 있다고 적음. 복원하는 기기가 받아 확인
            // 같은 사진의 사본이 여럿이면 모두 지킴
            val wanted = (local + elsewhere).mapTo(HashSet()) { it.sha256 }
            val present = drive.reclaim((checked.verified + checked.unknown).filter { hashOf(it) in wanted }).mapTo(HashSet(), ::hashOf)
            val missing = local.filter { it.sha256 !in present && it.fileName != null }
            val allowed = cellularOnce || mayUploadPhotos(store.readOrThrow().photosOnCellular)
            val quotaLimit = drive.about().free
            if (quotaLimit != null && quotaLimit < packed.reserve) throw NoRoomForText(packed.reserve - quotaLimit)
            val quotaRoom = quotaLimit?.minus(packed.reserve)
            val knownUnusable = store.readOrThrow().unusablePhotos
            // 깨진 사진이 앞에서 자리를 차지하면 들어갈 사진이 계속 남음
            val candidates = missing.sortedBy { it.sha256 in knownUnusable }
            val planned = if (allowed) UnsentPhotos(candidates, quotaRoom).fitting else emptyList()
            val unusable = HashSet<String>()
            val uploaded = uploadPhotos(planned, folders, account.key, unusable)
            // 이번에 살펴보지 않은 사진은 지난번 판단을 이어 감
            val tried = planned.mapTo(HashSet()) { it.sha256 }
            val hashes = local.mapTo(HashSet()) { it.sha256 }
            unusable += knownUnusable.filter { it !in tried && it in hashes }
            val inBackup = present + uploaded
            // 들어갈 줄 알고 보낸 사진을 드라이브가 받지 않았으면 공간이 없는 것
            val full = planned.any { it.sha256 !in uploaded && it.sha256 !in unusable }
            val room = if (full) 0 else quotaRoom?.minus(planned.filter { it.sha256 in uploaded }.sumOf { it.byteSize ?: 0 })
            val unsent = UnsentPhotos(missing.filter { it.sha256 !in uploaded && it.sha256 !in unusable }, room)
            return PhotoRound(
                local,
                elsewhere,
                inBackup,
                uploaded,
                unusable,
                local.count {
                    it.sha256 !in inBackup && it.sha256 !in unusable
                },
                bytesShort = unsent.bytesShort,
                damaged = checked.damaged,
                // 하나도 안 들어가면 Wi-Fi에 연결돼도 못 올라가 공간 부족으로 알림
                waitingForWifi = !allowed && unsent.fitting.isNotEmpty(),
                withoutRoom = unsent.withoutRoom,
                room = room
            )
        }

        /** 드라이브가 SHA-256을 주지 않으면 검증한 기기 파일의 MD5와 대조 */
        private fun checkPhotos(listed: List<DriveFile>, local: List<LocalPhotoRow>): CheckedPhotos {
            val byHash by lazy { local.associateBy { it.sha256 } }
            val damaged = mutableListOf<DriveFile>()
            val verified = mutableListOf<DriveFile>()
            val unknown = mutableListOf<DriveFile>()
            for (file in listed) {
                val hash = hashOf(file)
                when {
                    RestoreNames.isDamaged(file) -> damaged += file

                    file.sha256 != null -> verified += file

                    hash !in byHash -> unknown += file

                    else -> {
                        // 대조할 원본이 없으면 휴지통에 넣지 않고 복원할 때 실제 내용으로 확인
                        val source = byHash[hash]?.fileName?.let { hashesOrNull(mediaDir / it) }
                        if (source != null && source.sha256 == hash && file.md5 != null) {
                            if (file.md5 == source.md5) verified += file else damaged += file
                        }
                    }
                }
            }
            return CheckedPhotos(damaged, verified, unknown)
        }

        private fun hashOf(file: DriveFile) = file.name.substringBefore('.')

        private fun hashesOrNull(path: Path): FileHashes? = try {
            fileSystem.hashes(path)
        } catch (_: IOException) {
            null
        }

        /**
         * 올린 사진의 확인값 반환
         * 파일이 없거나 내용이 이름과 다르면 [unusable]에 적고 건너뜀
         * 깨진 내용을 이 이름으로 올리면 복원할 수 없는 사진을 백업됐다고 말하게 되고, 드라이브에 이미 있다고 보여 좋은 사본도 못 올라감
         */
        private suspend fun uploadPhotos(
            photos: List<LocalPhotoRow>,
            folders: DriveFolders,
            accountKey: String,
            unusable: MutableSet<String>
        ): Set<String> {
            val done = LinkedHashSet<String>()
            val bytesTotal = photos.sumOf { it.byteSize ?: 0L }
            var bytesDone = 0L
            step(BackupStep.UploadingPhotos, 0, photos.size, 0, bytesTotal)
            // 사진 한 장은 작아 기다리는 시간이 대부분이라 여러 장을 함께 올림
            // 작업자 수만큼만 띄워 사진이 많아도 메모리가 그대로
            val queue = Channel<LocalPhotoRow>(Channel.UNLIMITED)
            photos.forEach(queue::trySend)
            queue.close()
            val results = Channel<Sent>()
            // 드라이브가 차면 새로 올리지 않고 보내던 것만 끝냄(contracts/backup-format.md)
            val full = MutableStateFlow(false)
            // 큰 사진은 회선을 채워 함께 보내도 빨라지지 않고 조각 메모리만 늘어 한 장씩
            val large = Mutex()
            coroutineScope {
                launch {
                    coroutineScope {
                        repeat(PARALLEL_UPLOADS) {
                            launch(io) {
                                // 큰 사진은 차례를 기다리는 사이 드라이브가 찰 수 있어 차례를 받은 뒤에 봄
                                suspend fun sendUnlessFull(photo: LocalPhotoRow) =
                                    if (full.value) null else sendPhoto(photo, folders, accountKey)
                                for (photo in queue) {
                                    val sent =
                                        if ((photo.byteSize ?: 0L) > SMALL_UPLOAD_LIMIT) {
                                            large.withLock { sendUnlessFull(photo) }
                                        } else {
                                            sendUnlessFull(photo)
                                        } ?: break
                                    if (sent == Sent.NoSpace) full.value = true
                                    results.send(sent)
                                }
                            }
                        }
                    }
                    results.close()
                }
                // 숫자와 기록은 여기 한 곳에서 차례로 정함
                for (sent in results) {
                    when (sent) {
                        is Sent.Uploaded -> {
                            done += sent.sha256
                            bytesDone += sent.bytes
                            step(BackupStep.UploadingPhotos, done.size, photos.size, bytesDone, bytesTotal)
                        }

                        is Sent.Unusable -> unusable += sent.sha256

                        Sent.NoSpace -> Unit
                    }
                }
            }
            return done
        }

        /** 사진 한 장. 공간 부족 말고 다른 드라이브 오류는 백업을 멈춤 */
        private suspend fun sendPhoto(photo: LocalPhotoRow, folders: DriveFolders, accountKey: String): Sent {
            val path = mediaDir / requireNotNull(photo.fileName)
            val hashes = hashesOrNull(path)
            if (hashes == null || hashes.sha256 != photo.sha256) return Sent.Unusable(photo.sha256)
            return try {
                val file =
                    uploader.upload(
                        path,
                        NewFile(path.name, folders.media, mimeOf(path.name), mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_PHOTO)),
                        hashes
                    )
                db.backupDao().confirm(
                    listOf(BackupMediaEntity(accountKey, photo.sha256, file.id, hashes.byteSize, clock.now().toEpochMilliseconds()))
                )
                Sent.Uploaded(photo.sha256, hashes.byteSize)
            } catch (_: DriveLocalFileFailure) {
                Sent.Unusable(photo.sha256)
            } catch (error: DriveException) {
                if (error.kind == BackupFailure.NO_SPACE) Sent.NoSpace else throw error
            }
        }

        private fun extOf(name: String?): String = name?.substringAfterLast('.', "jpg") ?: "jpg"

        private fun mimeOf(name: String): String = when (extOf(name).lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            else -> "image/jpeg"
        }
    }

    private inner class SnapshotUploads {
        /** 뜬 스냅샷을 드라이브에 올릴 파일로 줄임 */
        fun pack(snapshot: Snapshot, base: String): OutgoingSnapshot {
            val path = workDir / OUTGOING / "$base$PACKED_SUFFIX"
            fileSystem.gzip(snapshot.path, path)
            return OutgoingSnapshot(path.name, fileSystem.hashes(path), ManifestSnapshot.GZIP)
        }

        suspend fun sendSnapshot(packed: OutgoingSnapshot, folders: DriveFolders, deviceId: String): DriveFile {
            step(BackupStep.UploadingSnapshot)
            return sendText(
                packed,
                workDir / OUTGOING / packed.fileName,
                NewFile(packed.fileName, folders.snapshots, "application/gzip", deviceProps(DriveLayout.KIND_SNAPSHOT, deviceId)),
                packed.hashes
            )
        }

        /** 남은 공간을 봤어도 그사이 차거나, 공간을 알려 주지 않는 계정이면 거절됨. 글이 모두 들어갈 만큼을 알림 */
        private suspend fun sendText(packed: OutgoingSnapshot, path: Path, file: NewFile, hashes: FileHashes): DriveFile = try {
            uploader.upload(path, file, hashes)
        } catch (error: DriveException) {
            throw if (error.kind == BackupFailure.NO_SPACE) NoRoomForText(packed.reserve) else error
        }

        suspend fun sendManifest(
            base: String,
            snapshot: Snapshot,
            packed: OutgoingSnapshot,
            photos: PhotoRound,
            folders: DriveFolders,
            deviceId: String,
            now: Instant
        ): SentManifest {
            step(BackupStep.UploadingManifest)
            val format = Manifest.driveFormat(snapshot.newMoods)
            val manifest =
                manifestOf(
                    format,
                    packed,
                    now,
                    timeZone(),
                    app,
                    deviceId,
                    deviceName.current(),
                    snapshot,
                    photos.local,
                    photos.elsewhere,
                    photos.inBackup,
                    settings()
                )
            val manifestPath = workDir / OUTGOING / "$base.json"
            fileSystem.write(manifestPath) { writeUtf8(ManifestCodec.encode(manifest)) }
            val file =
                sendText(
                    packed,
                    manifestPath,
                    NewFile(
                        manifestPath.name,
                        folders.snapshots,
                        "application/json",
                        deviceProps(DriveLayout.KIND_MANIFEST, deviceId) + (DriveLayout.KEY_FORMAT to "$format")
                    ),
                    fileSystem.hashes(manifestPath)
                )
            return SentManifest(manifest, manifestPath, file)
        }

        private fun deviceProps(kind: String, deviceId: String) = mapOf(
            DriveLayout.KEY_KIND to kind,
            DriveLayout.KEY_DEVICE to deviceId
        )

        /**
         * 끝까지 된 내 백업만 정리
         * 지우지 않고 드라이브 휴지통에 넣고, 목록 파일을 먼저 넣음
         * 사진은 모든 기기의 백업을 보고 정리
         */
        suspend fun prune(folders: DriveFolders, deviceId: String, now: Instant, damaged: List<DriveFile>, sent: SentManifest) {
            val mine = drive.listAll(DriveQuery(parentId = folders.snapshots, props = mapOf(DriveLayout.KEY_DEVICE to deviceId)))
            val manifests = mine.filter { it.props[DriveLayout.KEY_KIND] == DriveLayout.KIND_MANIFEST }
            val snapshots = mine.filter { it.props[DriveLayout.KEY_KIND] == DriveLayout.KIND_SNAPSHOT }
            val backups =
                manifests.map {
                    val created = Instant.fromEpochMilliseconds(it.createdAt)
                    RetainedBackup(
                        it.name.removeSuffix(".json"),
                        it.createdAt,
                        created.toLocalDateTime(timeZone()).let { t ->
                            "${t.year}-${(t.month.ordinal + 1).toString().padStart(2, '0')}"
                        }
                    )
                }
            for (name in RetentionPolicy.toDelete(backups)) {
                manifests.filter { it.name == "$name.json" }.forEach { drive.trash(it.id) }
                snapshots.filter { snapshotBase(it.name) == name }.forEach { drive.trash(it.id) }
            }
            // 목록 파일 없이 7일 넘게 남은 스냅샷은 끊긴 백업
            val named = manifests.map { it.name.removeSuffix(".json") }.toSet()
            val cutoff = (now - 7.days).toEpochMilliseconds()
            snapshots.filter { snapshotBase(it.name) !in named && it.createdAt < cutoff }.forEach { drive.trash(it.id) }
            // 덜 급한 정리라 끝. 실패해도 위의 보관 정리는 끝남
            damaged.forEach { drive.trash(it.id) }
            // 보관 정리로 밀려난 백업이 가리키던 사진까지 보게 맨 끝
            val cache = ManifestCache(drive, fileSystem, workDir, receiving = workDir / OUTGOING)
            quietly { cache.keep(sent.file, sent.path) }
            MediaJanitor(drive, cache).sweep(folders.media, sent.manifest, sent.file.createdAt)
        }

        /** 형식 2(`.db`)와 3(`.db.gz`) 스냅샷이 같은 백업 이름을 가리키게 함 */
        private fun snapshotBase(name: String): String = name.removeSuffix(PACKED_SUFFIX).removeSuffix(".db")
    }

    private inner class DriveUploader {
        /**
         * 올리고 드라이브의 확인값을 견줌
         * 다르면 지우고 한 번 더 올림
         */
        suspend fun upload(path: Path, meta: NewFile, hashes: FileHashes): DriveFile {
            val first = send(path, meta, hashes.byteSize)
            if (matches(first, hashes)) return first
            drive.trash(first.id)
            val second = send(path, meta, hashes.byteSize)
            if (matches(second, hashes)) return second
            drive.trash(second.id)
            throw DriveException(BackupFailure.DRIVE_ERROR)
        }

        private fun matches(file: DriveFile, hashes: FileHashes): Boolean = file.sha256?.let {
            it == hashes.sha256
        } ?: (file.md5 == hashes.md5)

        private suspend fun send(path: Path, meta: NewFile, size: Long): DriveFile {
            if (size <= SMALL_UPLOAD_LIMIT) return drive.uploadSmall(meta, path)
            var session = drive.startResumable(meta, size)
            var from = 0L
            var restarts = 0
            var stalls = 0
            var furthest = 0L
            // 드라이브가 끝을 주지 않아도 백업이 잠금을 쥔 채 머물지 않게 횟수 계산
            while (true) {
                when (val result = drive.uploadChunk(session, from, path)) {
                    is ChunkResult.Done -> return result.file

                    is ChunkResult.Progress -> {
                        // 확인 위치가 오르내려도 같은 구간을 끝없이 보내지 않도록 세션의 최댓값과 비교
                        stalls = if (result.confirmedBytes > furthest) 0 else stalls + 1
                        furthest = maxOf(furthest, result.confirmedBytes)
                        if (stalls > MAX_STALLS) throw DriveException(BackupFailure.DRIVE_ERROR)
                        from = result.confirmedBytes
                    }

                    // 세션이 없어졌으면 처음부터 다시 올림
                    ChunkResult.Expired -> {
                        if (++restarts > MAX_RESTARTS) throw DriveException(BackupFailure.DRIVE_ERROR)
                        session = drive.startResumable(meta, size)
                        from = 0
                        furthest = 0
                        stalls = 0
                    }
                }
            }
        }
    }

    internal companion object {
        const val OUTGOING = "outgoing"

        /** 형식 3의 줄인 스냅샷. 형식 2는 `.db` 그대로 */
        const val PACKED_SUFFIX = ".db.gz"
        const val MANIFEST_RESERVE = 1024L * 1024

        /** 이어 올리기 세션을 다시 여는 횟수 */
        const val MAX_RESTARTS = 3

        /** 조각을 보내도 받은 양이 늘지 않을 때 더 보내 보는 횟수 */
        const val MAX_STALLS = 3

        /** 드라이브에 동시에 올리는 사진 수 */
        const val PARALLEL_UPLOADS = 4
    }
}

/** 일기 글을 올릴 자리도 없음. [bytesShort]만큼 더 있어야 함 */
private class NoRoomForText(val bytesShort: Long) : DriveException(BackupFailure.NO_SPACE)

/** 일기 글을 올리는 데 드라이브에 남아 있어야 하는 공간 */
private val OutgoingSnapshot.reserve: Long get() = hashes.byteSize + BackupRunner.MANIFEST_RESERVE
