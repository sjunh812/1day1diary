package org.sjhstudio.diary.core.backup

import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString
import okio.ByteString.Companion.decodeHex
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.Source
import okio.buffer
import okio.openZip
import org.sjhstudio.diary.core.data.BackupList
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY
import org.sjhstudio.diary.core.model.RESTORE_FROM_FILE
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.ErrorArea
import org.sjhstudio.diary.core.platform.ErrorReporter
import org.sjhstudio.diary.core.platform.FreeSpace

/**
 * 받아서 확인한 백업. 새 백업이면 [backup], 예전 앱의 것이면 [legacy]
 * [shown]은 복원 화면이 보이는 것이고, 화면은 이것으로 어느 백업인지 말함
 */
internal class PreparedBackup(val shown: RestorePreparation.Ready, val backup: PreparedRestore? = null, val legacy: LegacyPlan? = null)

/** 받은 일기 사본이 놓이는 자리. 복원 화면이 쓰는 것과 권할지 세는 것을 나눔 */
internal class RestoreCopies(private val fileSystem: FileSystem, workDir: Path) {
    private val incoming = workDir / "incoming"
    val looked = workDir / "looked"

    /** 사용자가 고른 파일을 옮겨 둘 자리 */
    val picked = incoming / "picked"

    fun makeRoomForPicked() = fileSystem.createDirectories(incoming)

    val hasPicked: Boolean
        get() = fileSystem.exists(picked)

    fun clearPicked() = fileSystem.delete(picked, mustExist = false)

    /** 고른 파일에는 아직 꺼내지 못한 사진이 있을 수 있음 */
    fun clearBesidesPicked() {
        val (kept, copies) = fileSystem.listOrNull(incoming).orEmpty().partition { it == picked }
        if (kept.isEmpty()) clearIncoming() else copies.forEach { fileSystem.deleteRecursively(it) }
    }

    fun clearIncoming() = fileSystem.deleteRecursively(incoming, mustExist = false)

    fun clearLooked() = fileSystem.deleteRecursively(looked, mustExist = false)

    /** 권하려고 받아 둔 사본을 복원 화면이 이어 씀. 고른 백업의 것인지는 받는 쪽이 확인값으로 보고, 옮기지 못하면 다시 받음 */
    fun takeLooked() {
        if (!fileSystem.exists(looked)) return
        quietly { fileSystem.atomicMove(looked, incoming) }
        clearLooked()
    }
}

/** 복원 화면이 지금 보이는 백업과 그 사본. [restoring]이면 복원이 끝까지 써서 건드리지 않음 */
internal class OpenedBackup(private val copies: RestoreCopies, private val bundles: HeldBundles, private val restoring: () -> Boolean) {
    @Volatile
    var backup: PreparedBackup? = null
        private set

    fun open(received: PreparedBackup): RestorePreparation.Ready {
        backup = received
        return received.shown
    }

    /** 다 들인 백업을 놓음. 파일은 복원이 지움 */
    fun release() {
        backup = null
    }

    fun clear() {
        if (restoring()) return
        backup = null
        copies.clearIncoming()
    }

    /** 새로 받기 전에 자리를 비움. 화면이 쥐지 않은 파일은 앞선 복원에서 남은 것 */
    fun startOver() {
        if (backup == null) keepLeftover()
        clear()
    }

    /** 그사이 다른 백업을 열었으면 그 화면의 것이라 둠 */
    fun close(shown: RestorePreparation.Ready) = when (backup?.shown) {
        shown -> clear()
        null -> copies.clearBesidesPicked()
        else -> Unit
    }

    fun clearAbandoned() {
        if (backup != null || restoring()) return
        copies.clearBesidesPicked()
        keepLeftover()
    }

    /** 옮기지 못하면 던짐. 지우고 새로 받으면 남은 사진을 잃음 */
    private fun keepLeftover() {
        if (copies.hasPicked) bundles.keepLeftover(copies.picked)
    }
}

/**
 * 복원하기 전까지의 일. 드라이브의 백업을 찾고, 고른 것을 받아 확인해 쥠
 * 복원은 [RestoreController]가 함
 */
abstract class RestorePreparationController internal constructor(
    catalog: Lazy<RestoreCatalog>,
    private val planner: Lazy<RestorePlanner>,
    protected val legacy: Lazy<LegacyBackupImporter>,
    exporter: Lazy<BundleExporter>,
    store: BackupStore,
    protected val failures: BackupFailureLog,
    private val errors: ErrorReporter,
    protected val fileSystem: FileSystem,
    workDir: Path,
    freeSpace: FreeSpace,
    protected val clock: Clock,
    scope: CoroutineScope,
    gate: BackupGate,
    protected val events: BackupEvents
) : BackupFilesController(catalog, exporter, store, scope, gate) {
    private val checks = RestoreChecks(freeSpace)
    private val received = ReceivedBackups()
    internal val copies = RestoreCopies(fileSystem, workDir)
    internal val bundles = HeldBundles(store, fileSystem, clock, workDir)

    /** 복원은 고른 파일과 받은 사본을 끝까지 씀. 그사이 다른 백업을 받으면 같은 자리를 덮어써 남은 사진이 모두 깨짐 */
    protected abstract val restoring: Boolean

    @Volatile
    private var candidates = emptyList<RestoreCandidate>()

    /** 복원 화면이 지금 보이는 백업 */
    internal val opened = OpenedBackup(copies, bundles) { restoring }

    override val prepared: RestorePreparation.Ready?
        get() = opened.backup?.shown

    /** 받아 둔 사본을 만들고 지우는 일이 겹치지 않게 함 */
    private val preparing = Mutex()

    // 모르는 실패도 예외 종류 이름을 남겨야 원인을 찾음
    @Suppress("TooGenericExceptionCaught")
    override suspend fun backups(): BackupList {
        val connected = store.current().accountKey
        return try {
            candidates = catalog.value.list()
            // 어느 계정의 목록인지 적어 다른 계정을 연결했을 때 먼저 보이지 않게 함
            store.updateIfConnected(connected) { it.copy(listedAccount = connected) }
            BackupList.Loaded(candidates.map { it.entry })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val kind =
                when (error) {
                    is DriveException -> error.kind
                    is IOException -> BackupFailure.LOCAL_IO
                    else -> BackupFailure.UNKNOWN
                }
            // 백업 화면이 [다시 연결]을 보이도록 백업 실패와 같은 자리에 기록
            if (kind == BackupFailure.AUTH) failures.record(connected, BackupFailure.AUTH)
            // 인터넷 끊김은 고칠 것이 없어 남기지 않음. 메시지는 버리고 종류와 응답 코드만
            if (kind != BackupFailure.OFFLINE) {
                // 드라이브·입출력 예외만 정한 이름. 나머지는 클래스 이름 그대로
                val source =
                    when (error) {
                        is DriveException -> "drive"
                        is IOException -> "io"
                        else -> error::class.simpleName
                    }
                errors.report(
                    ErrorArea.RESTORE_LIST,
                    "$source.${kind.name}",
                    (error as? DriveException)?.status?.toLong() ?: 0
                )
            }
            BackupList.Failed(kind)
        }
    }

    override suspend fun prepare(snapshotName: String): RestorePreparation {
        if (snapshotName == RESTORE_FROM_FILE) {
            // 앱이 꺼졌거나 다른 백업을 열면 고른 파일이 남아 있지 않음
            return prepared?.takeIf { it.entry.snapshotName == RESTORE_FROM_FILE } ?: RestorePreparation.Failed(RestoreFailure.GONE)
        }
        return receiving(opened::startOver, opened::clear) {
            copies.takeLooked()
            val result = checks.run(RestoreFailure.OTHER) { opened.open(received.fromDrive(candidate(snapshotName))) }
            if (result is RestorePreparation.Failed) opened.clear()
            result
        }.also { events.checked(candidates.sourceOf(snapshotName), it) }
    }

    override suspend fun prepareFile(source: Source, byteSize: Long?): RestorePreparation = receiving(opened::startOver, opened::clear) {
        val result = checks.run(RestoreFailure.MISMATCH) { received.fromFile(source, byteSize) }
        if (result is RestorePreparation.Failed) opened.clear()
        result
    }.also { events.checked(RestoreSource.FILE, it) }

    override suspend fun look(snapshotName: String): RestorePreparation = receiving(copies::clearLooked, copies::clearLooked) {
        val result =
            checks.run(RestoreFailure.OTHER) {
                val candidate = candidate(snapshotName)
                RestorePreparation.Ready(candidate.entry, planner.value.prepare(candidate, copies.looked).preview)
            }
        // 더할 것이 없으면 권하지 않으므로 사본을 바로 지움
        if ((result as? RestorePreparation.Ready)?.preview?.bringsSomething() != true) copies.clearLooked()
        result
    }

    override fun discard(shown: RestorePreparation.Ready) {
        scope.launch { preparing.withLock { withContext(Dispatchers.IO) { opened.close(shown) } } }
    }

    /**
     * 앱이 꺼지면 받아 둔 사본을 지울 기회가 없음
     * 쓰는 곳이 없을 때만 지움. 고른 파일에는 아직 꺼내지 못한 사진이 있을 수 있어 옮겨 둠
     */
    protected suspend fun clearAbandonedCopies() {
        // 지금 받는 쪽이 제 자리를 치우고 시작함
        if (!preparing.tryLock()) return
        try {
            copies.clearLooked()
            opened.clearAbandoned()
        } finally {
            preparing.unlock()
        }
    }

    /**
     * 받기는 한 번에 하나만, 메인 스레드 밖에서 실행
     * 지난번 사본을 지우고 시작하고, 멈추면 쓰던 사본을 남기지 않음
     * 앱을 나가도 이어 받게 시간을 받아 둠
     */
    private suspend fun receiving(start: () -> Unit, clear: () -> Unit, block: suspend () -> RestorePreparation): RestorePreparation =
        gate.longWork.holding {
            preparing.withLock {
                try {
                    withContext(Dispatchers.IO) {
                        if (restoring) {
                            RestorePreparation.Failed(RestoreFailure.BUSY)
                        } else {
                            start()
                            block()
                        }
                    }
                } catch (error: CancellationException) {
                    withContext(NonCancellable + Dispatchers.IO) { clear() }
                    throw error
                }
            }
        }

    /** 앱이 꺼졌다 돌아오면 목록이 비어 있어 다시 읽음 */
    private suspend fun candidate(snapshotName: String): RestoreCandidate {
        if (candidates.isEmpty()) backups()
        return candidates.first { it.entry.snapshotName == snapshotName }
    }

    /** 받은 백업을 읽어 확인 */
    private inner class ReceivedBackups {
        suspend fun fromDrive(candidate: RestoreCandidate): PreparedBackup {
            val file = candidate.legacy
            if (file != null) {
                val plan = legacy.value.prepare(file)
                return PreparedBackup(RestorePreparation.Ready(candidate.entry, plan.preview), legacy = plan)
            }
            val backup = planner.value.prepare(candidate)
            return PreparedBackup(RestorePreparation.Ready(candidate.entry, backup.preview), backup)
        }

        /**
         * 머리로 형식부터 보고 백업일 때만 공간을 확인하고 앱 안으로 옮김
         * 백업이 아닌 큰 파일에 공간 부족이라 하지 않고, 옮기다 끊긴 것은 깨진 파일과 따로 알림
         */
        suspend fun fromFile(source: Source, byteSize: Long?): RestorePreparation {
            val picked = source.buffer()
            val head = unreadableOnFailure { picked.peek().let { if (it.request(HEAD)) it.readByteString(HEAD) else ByteString.EMPTY } }
            if (head != ZIP_HEAD && head != SQLITE_HEAD) throw RestoreMismatch()
            checks.lacking(byteSize)?.let { return it }
            copies.makeRoomForPicked()
            unreadableOnFailure { fileSystem.write(copies.picked) { writeAll(picked) } }
            return opened.open(if (head == ZIP_HEAD) readZip(copies.picked) else readLegacy(copies.picked, zipped = false))
        }

        private inline fun <T> unreadableOnFailure(block: () -> T): T = try {
            block()
        } catch (_: IOException) {
            throw RestoreUnreadable()
        }

        private suspend fun readZip(path: Path): PreparedBackup {
            val root = "/".toPath()
            val archive = fileSystem.openZip(path)
            if (!archive.exists(root / BundleExporter.MANIFEST)) {
                if (!archive.exists(root / BundleExporter.LEGACY_DB)) throw RestoreMismatch()
                return readLegacy(path, zipped = true)
            }
            val ready = planner.value.prepareBundle(path)
            return PreparedBackup(RestorePreparation.Ready(fileEntry(ready), ready.preview), ready)
        }

        private suspend fun readLegacy(path: Path, zipped: Boolean): PreparedBackup {
            val plan = legacy.value.prepareFile(path, zipped)
            val now = Instant.fromEpochMilliseconds(fileSystem.metadata(path).lastModifiedAtMillis ?: 0)
            val entry = BackupEntry(RESTORE_FROM_FILE, PLATFORM_LEGACY, "", PLATFORM_LEGACY, now, 0, 0, 0, "", BackupEntryState.Ready)
            return PreparedBackup(RestorePreparation.Ready(entry, plan.preview), legacy = plan)
        }

        private fun fileEntry(ready: PreparedRestore): BackupEntry {
            val manifest = ready.manifest
            return BackupEntry(
                snapshotName = RESTORE_FROM_FILE,
                deviceId = manifest.device.id,
                deviceName = manifest.device.name,
                platform = manifest.app.platform,
                createdAt = Instant.fromEpochMilliseconds(manifest.createdAt),
                entryCount = manifest.counts.entries,
                photoCount = manifest.media.count { it.inBackup },
                photosNotInBackup = manifest.media.count { it.onOriginal },
                appVersion = manifest.app.versionName,
                state = BackupEntryState.Ready
            )
        }
    }

    private companion object {
        const val HEAD = 4L
        val ZIP_HEAD = "504b0304".decodeHex()
        val SQLITE_HEAD = "53514c69".decodeHex()
    }
}

/** 목록을 읽지 못해 어느 백업인지 모르면 드라이브로 봄 */
private fun List<RestoreCandidate>.sourceOf(snapshotName: String): RestoreSource =
    firstOrNull { it.entry.snapshotName == snapshotName }?.let { RestoreSource.of(it.entry) } ?: RestoreSource.DRIVE

/** 받는 일의 실패를 화면에 보일 까닭으로 바꾸고, 파일을 옮길 공간을 확인 */
private class RestoreChecks(private val freeSpace: FreeSpace) {
    /** 모르는 실패는 [unknown] */
    suspend fun run(unknown: RestoreFailure, work: suspend () -> RestorePreparation): RestorePreparation = try {
        work()
    } catch (_: RestoreMismatch) {
        RestorePreparation.Failed(RestoreFailure.MISMATCH)
    } catch (_: RestoreNeedsUpdate) {
        RestorePreparation.Failed(RestoreFailure.NEEDS_UPDATE)
    } catch (_: RestoreUnreadable) {
        full() ?: RestorePreparation.Failed(RestoreFailure.UNREADABLE)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        full() ?: RestorePreparation.Failed(unknown)
    }

    /** 옮기기 전에 확인. 크기를 모르면 그냥 옮겨 봄 */
    fun lacking(byteSize: Long?): RestorePreparation.Failed? {
        val needed = (byteSize ?: return null) + MARGIN
        val free = freeSpace.bytes()
        return if (free < needed) RestorePreparation.Failed(RestoreFailure.NO_SPACE, needed - free) else null
    }

    /**
     * 옮기다 실패했을 때 공간이 없어서인지 확인
     * 공간이 찬 것을 파일이 깨졌다고 말하지 않음
     */
    private fun full(): RestorePreparation.Failed? {
        val free = freeSpace.bytes()
        return if (free < MARGIN) RestorePreparation.Failed(RestoreFailure.NO_SPACE) else null
    }

    private companion object {
        /** 남겨 둘 여유 */
        const val MARGIN = 10L * 1024 * 1024
    }
}
