package org.sjhstudio.diary.core.backup

import androidx.room3.useReaderConnection
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.DeviceName
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.platform.isIntact

/** 드라이브 폴더와 같은 내용을 zip 하나로 내보냄(contracts/backup-format.md "묶음 파일") */
class BundleExporter(
    private val db: DiaryDatabase,
    private val store: BackupStore,
    private val deviceName: DeviceName,
    private val fileSystem: FileSystem,
    private val mediaDir: Path,
    private val workDir: Path,
    private val app: BackupAppInfo,
    private val freeSpace: FreeSpace,
    private val readme: suspend () -> String,
    private val settings: suspend () -> ManifestSettings,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() }
) {
    private val dir = workDir / OUTGOING

    /** 앱 안에 먼저 만드는 자리. 사용자가 고른 곳에 둔 뒤 [placed]와 [clear]를 부름 */
    fun stagedTarget(name: String): SaveTarget {
        val file = dir / name
        return SaveTarget(
            open = { fileSystem.sink(file) },
            isEmpty = { true },
            delete = { fileSystem.delete(file, mustExist = false) },
            room = { freeSpace.bytes() },
            stagedPath = file.toString()
        )
    }

    /** 저장 창([pick])이 뜬 채 앱이 꺼지면 저장했는지 알 수 없다고, 고르지 않고 닫힌 뒤 꺼지면 저장하지 못했다고 다음에 알림 */
    suspend fun place(pick: suspend () -> String?): String? {
        var name: String? = null
        try {
            quietly { move(BundleStep.PREPARING, BundleStep.PLACING) }
            name = pick()
        } finally {
            // 저장했다고 보이기 전에 적음. 보인 뒤 앱이 꺼지면 다음에 저장했는지 되물음
            withContext(NonCancellable) { quietly { move(BundleStep.PLACING, BundleStep.PREPARING.takeIf { name == null }) } }
        }
        return name
    }

    /** 저장 창이 닫히는 사이 화면을 떠나 파일을 버렸으면([BackupFilesController.dropStaged]) 지운 표시를 되살리지 않음 */
    private suspend fun move(from: BundleStep, to: BundleStep?) =
        store.update { prefs -> if (prefs.bundleStep == from) prefs.copy(bundleStep = to) else prefs }

    /** 작업 파일을 지움 */
    suspend fun clear() = withContext(Dispatchers.IO) { fileSystem.deleteRecursively(dir) }

    /**
     * 파일로만 주고받아도 다음 합치기가 한쪽만 고쳤는지 알 수 있게 드라이브 백업처럼 적어 둠
     * 저장한 뒤에만. 저장하지 못한 파일을 내보냈다고 적으면 합치기가 이 기기 수정을 덮을 수 있음
     */
    suspend fun placed() = withContext(Dispatchers.IO) {
        store.update { it.copy(bundleStep = null) }
        db.rememberBases(dir / SNAPSHOT)
    }

    /** 파일에 실제로 담길 만큼만 계산. 줄만 있고 파일이 없거나 읽지 못하는 사진은 담기지 않음 */
    suspend fun estimate(): BundleEstimate = withContext(Dispatchers.IO) {
        val dao = db.backupDao()
        val photos = intactPhotos(dao.localPhotoFiles().onePerPhoto(fileSystem, mediaDir))
        BundleEstimate(
            entries = dao.entrySizes().visibleEntries,
            photos = photos.size,
            bytes = photos.sumOf { it.byteSize ?: 0 } + databaseBytes()
        )
    }

    /** 내용까지 맞는 사진만 담음. 사진이 많아 멈추라고 하면 다음 장을 보지 않음 */
    private suspend fun intactPhotos(rows: List<LocalPhotoRow>): List<LocalPhotoRow> = rows.filter { row ->
        currentCoroutineContext().ensureActive()
        val name = row.fileName ?: return@filter false
        fileSystem.isIntact(mediaDir / name, row.sha256)
    }

    /** 스냅샷은 빈 쪽 없이 만들어져 빈 쪽을 뺀 크기가 파일 안의 DB 크기와 비슷함 */
    private suspend fun databaseBytes(): Long = db.useReaderConnection { connection ->
        suspend fun pragma(name: String): Long = connection.usePrepared("PRAGMA $name") { statement ->
            statement.step()
            statement.getLong(0)
        }
        (pragma("page_count") - pragma("freelist_count")) * pragma("page_size")
    }

    /**
     * 글을 먼저 담고 사진을 이음
     * 쓰다 멈추면 저장한 곳의 파일은 쓸 수 없고 기기의 기록은 그대로
     */
    suspend fun write(target: SaveTarget, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) = withContext(Dispatchers.IO) {
        // 앞서 남은 파일이 차지한 공간까지 비운 뒤에 잼
        fileSystem.deleteRecursively(dir)
        // 예전 백업이 이 기기에 없는 일기를 담은 하나뿐인 사본일 수 있음
        target.requireEmpty()
        // 글만 담기에도 모자라면 준비하지 않음
        target.requireRoom(databaseBytes())
        // 만드는 중에 앱이 꺼지면 지울 기회가 없어 다음에 알림
        store.update { it.copy(bundleStep = BundleStep.PREPARING) }
        fileSystem.createDirectories(dir)
        try {
            val snapshot = SnapshotWriter(db, fileSystem).write(dir / SNAPSHOT)
            // 파일이 없는 사진도 목록에는 "백업에 없음"으로 적음. 빼 버리면 복원한 기기가 없는 사진을 계속 기다림
            val known = snapshot.photos.onePerPhoto(fileSystem, mediaDir).filter { it.fileName != null }
            val local = intactPhotos(known)
            val inBundle = local.mapTo(HashSet()) { it.sha256 }
            val manifest =
                manifestOf(
                    formatVersion = Manifest.bundleFormat(snapshot.newMoods),
                    uploaded = OutgoingSnapshot(SNAPSHOT, snapshot.hashes, encoding = null),
                    now = clock.now(),
                    timeZone = timeZone(),
                    app = app,
                    deviceId = store.deviceId(),
                    deviceName = deviceName.current(),
                    snapshot = snapshot,
                    local = known,
                    elsewhere = snapshot.pendingFiles,
                    inBackup = inBundle,
                    settings = settings()
                )
            fileSystem.write(dir / README) { writeUtf8(readme()) }
            fileSystem.write(dir / MANIFEST) { writeUtf8(ManifestCodec.encode(manifest)) }
            val items =
                listOf(BundleItem(README, dir / README), BundleItem(MANIFEST, dir / MANIFEST), BundleItem(SNAPSHOT, snapshot.path)) +
                    local.map { row -> row.fileName!!.let { BundleItem("$MEDIA/$it", mediaDir / it) } }
            val writer = BundleWriter(fileSystem)
            target.requireRoom(writer.size(items))
            // 열기 전에 적음. 적지 못한 채 열면 쓰다 만 파일이 남아도 알리지 못함
            if (!target.staged) store.update { it.copy(bundleStep = BundleStep.WRITING) }
            target.write { sink ->
                writer.write(sink, items) { done ->
                    // 멈추라고 하면 다음 항목을 쓰지 않음
                    ensureActive()
                    onProgress(done, items.size)
                }
            }
            if (!target.staged) placed()
        } finally {
            if (!target.waiting) fileSystem.deleteRecursively(dir)
        }
    }

    companion object {
        const val README = "README.txt"
        const val MANIFEST = "manifest.json"
        const val SNAPSHOT = "snapshot.db"
        const val MEDIA = "media"
        const val LEGACY_DB = "legacy-snapshot/note.db"
        private const val OUTGOING = "bundle"
    }
}
