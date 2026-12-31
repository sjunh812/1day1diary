package org.sjhstudio.diary.core.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.Room
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.plusAssign
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.TimeZone
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.Sink
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.configured
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DrivePage
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.platform.BackupScheduler
import org.sjhstudio.diary.core.platform.DeviceName
import org.sjhstudio.diary.core.platform.DriveAuthorizer
import org.sjhstudio.diary.core.platform.ErrorReporter
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.FakeBackupScheduler
import org.sjhstudio.diary.core.testing.FakeDrive
import org.sjhstudio.diary.core.testing.FakeDriveAuthorizer
import org.sjhstudio.diary.core.testing.FakeNetworkState
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.RecordingTelemetrySink
import org.sjhstudio.diary.core.testing.TestClock
import org.sjhstudio.diary.core.testing.connectedBackupStore

/**
 * 시험용 기기 하나
 * DB, 사진 폴더, 설정, 시계를 따로 갖고 드라이브만 다른 기기와 같이 씀
 */
internal class TestPhone(
    val root: Path,
    val drive: FakeDrive,
    start: Instant = Instant.parse("2026-11-05T01:00:00Z"),
    private val name: String = "Galaxy S24",
    connected: Boolean = false
) {
    val fs: FileSystem = FileSystem.SYSTEM
    val media = root / "media"
    val thumbs = root / "thumbs"
    val work = root / "backup"
    val clock = TestClock(start)

    /** 참이면 백업 상태를 적을 공간이 없음 */
    var storeFull = false
    private val preferences = object : DataStore<Preferences> {
        private val saved = InMemoryDataStore(emptyPreferences())
        override val data = saved.data
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            if (storeFull) throw IOException("ENOSPC") else saved.updateData(transform)
    }
    val store = if (connected) connectedBackupStore() else BackupStore(preferences)
    val auth = FakeDriveAuthorizer()
    val network = FakeNetworkState()
    val gate = BackupGate()
    val scheduler = FakeBackupScheduler()

    /** 보낸 사용 통계. 고정 표에 없는 값을 보내면 그 시험이 실패함 */
    val sent = RecordingTelemetrySink()
    val events = BackupTelemetry(Telemetry(sent, strict = true))
    var zone: TimeZone = TimeZone.UTC
    var freeBytes = 1_000_000_000L

    /** 복원한 설정 */
    val appliedSettings = mutableListOf<ManifestSettings>()

    /** 참이면 설정 적용이 실패함(저장 공간 같은 이유) */
    var settingsFail = false

    /** 설정을 쓰다 실패하게 할 때 값을 넣음 */
    var settingsFailure: Exception? = null

    val db: DiaryDatabase

    init {
        fs.createDirectories(media)
        db = Room.databaseBuilder<DiaryDatabase>((root / "diary.db").toString()).configured().build()
    }

    fun close() = db.close()

    fun runner(
        api: DriveApi = drive,
        deviceName: String = name,
        alerts: BackupAlerts? = null,
        authorizer: DriveAuthorizer = auth,
        files: FileSystem = fs
    ) = BackupRunner(
        db, api, authorizer, store, network, DeviceName { deviceName }, files, media, work,
        BackupAppInfo("2.0.0", 37, "android"), { "README" }, { ManifestSettings(font = "pretendard") }, clock, { zone }, alerts, gate,
        events = events,
        io = EmptyCoroutineContext
    )

    fun applier(files: FileSystem = fs) = MergeApplier(db, files, media, clock)

    fun planner(api: DriveApi = drive, files: FileSystem = fs) = RestorePlanner(api, applier(files), FreeSpace { freeBytes }, files, work)

    fun catalog(api: DriveApi = drive) = RestoreCatalog(api, fs, work)

    fun fetcher(api: DriveApi = drive, files: FileSystem = fs) = PhotoFetcher(
        db,
        api,
        files,
        media,
        work,
        thumbnailsBeside(files, media),
        FreeSpace {
            freeBytes
        },
        io = EmptyCoroutineContext
    )

    fun manager(files: FileSystem = fs, applier: MergeApplier = applier(), sync: (String) -> Unit = {}) = RollbackManager(
        db, applier, store, FreeSpace { freeBytes }, files, work, { ManifestSettings(font = "before") }, {
            if (settingsFail) throw IOException("설정을 쓰지 못함")
            appliedSettings += it
        }, sync, clock
    )

    fun exporter(files: FileSystem = fs) = BundleExporter(
        db, store,
        DeviceName {
            name
        },
        files, media, work, BackupAppInfo("2.0.0", 37, "android"),
        FreeSpace {
            freeBytes
        },
        { "README" }, { ManifestSettings() }, clock, { zone }
    )

    fun controller(
        scope: CoroutineScope,
        photos: DriveApi = drive,
        files: FileSystem = fs,
        api: DriveApi = drive,
        rollback: RollbackManager = manager(files),
        errors: ErrorReporter = ErrorReporter.None,
        record: BackupStore = store,
        scheduler: BackupScheduler = this.scheduler
    ): RestoreController {
        val applier = lazy { applier(files) }
        return RestoreController(
            lazy { catalog(api) }, lazy { planner(api, files) }, applier, lazy { fetcher(photos, files) },
            lazy { LegacyBackupImporter(db, api, { _, _, _ -> null }, fs, work, clock, { zone }) },
            lazy { rollback },
            lazy { exporter(files) },
            lazy { db },
            record, network, files, work,
            { settings ->
                settingsFailure?.let { throw it }
                appliedSettings += settings
            },
            scope, gate, scheduler, FreeSpace { freeBytes }, clock,
            errors = errors,
            events = events
        )
    }

    /**
     * 일기 하나를 넣음
     * 시각은 시계가 아니라 [updated]
     */
    suspend fun write(
        id: String,
        updated: Long = 10,
        date: String = "2026-10-31",
        body: String = id,
        deletedAt: Long? = null,
        legacyId: Int? = null
    ) {
        db.entryDao().insertAll(listOf(entry(id, updated, date, body, deletedAt, legacyId)))
    }

    /** 사진 파일과 줄을 넣고 내용 확인값 반환 */
    suspend fun photo(entryId: String, order: Int, content: String): String {
        val row = photoRow(entryId, order, content)
        fs.write(media / requireNotNull(row.fileName)) { writeUtf8(content) }
        db.mediaDao().insertAll(listOf(row))
        return requireNotNull(row.sha256)
    }

    suspend fun entries() = db.backupDao().allEntries().sortedBy { it.id }

    suspend fun ids() = db.backupDao().allEntries().map { it.id }.toSet()

    /** 사진을 다 꺼낼 때까지 둔 백업 파일 */
    fun heldFiles() = fs.listOrNull(work / "unpacking").orEmpty()

    suspend fun photoStates() = db.backupDao().allMedia().associate { it.id to it.status }

    /** 받는 중 쓰던 임시 파일이 남았는지 확인 */
    fun partsLeft() = fs.listOrNull(work).orEmpty().filter { it.name.endsWith(".part") }

    /**
     * 드라이브에 파일 하나를 만들어 올림
     * 깨지거나 남이 만든 백업을 흉내 냄
     */
    suspend fun plant(name: String, bytes: ByteArray, props: Map<String, String>, parent: String? = null): DriveFile {
        fs.createDirectories(work)
        val path = work / "planted.tmp"
        fs.write(path) { write(bytes) }
        return drive.uploadSmall(NewFile(name, parent, "application/octet-stream", props), path).also { fs.delete(path) }
    }

    fun driveFiles(kind: String) = drive.visible.filter { it.props[DriveLayout.KEY_KIND] == kind }

    suspend fun exportTo(zip: Path) = exporter().write(fs.target(zip))

    companion object {
        fun entry(
            id: String,
            updated: Long = 10,
            date: String = "2026-10-31",
            body: String = id,
            deletedAt: Long? = null,
            legacyId: Int? = null
        ) = EntryEntity(id, date, "21:40", "<p>$body</p>", body, "good", "sunny", "망원동", false, 1, updated, deletedAt, legacyId, null, null)

        fun hashOf(content: String) = content.encodeToByteArray().toByteString().sha256().hex()

        fun photoRow(entryId: String, order: Int, content: String): MediaEntity {
            val hash = hashOf(content)
            val size = content.encodeToByteArray().size.toLong()
            return MediaEntity("$entryId-$order", entryId, order, "normal", "$hash.jpg", hash, 1, 1, size, null, 1)
        }
    }
}

/**
 * 그리지 않는 썸네일 저장소. 사진 폴더 옆 `thumbs/`
 * 받은 사진의 남은 썸네일을 지우는지만 봄
 */
internal fun thumbnailsBeside(fs: FileSystem, media: Path) =
    ThumbnailRepository(fs, media, requireNotNull(media.parent) / "thumbs", { _, _, _, _ -> false })

/** 복원이 끝나거나 실패할 때까지 기다림 */
internal suspend fun RestoreController.finished(): RestoreState = withContext(Dispatchers.Default) {
    withTimeout(10_000) { state.first { it is RestoreState.Done || it is RestoreState.Failed } }
}

/** 확인 화면에서 [합치기]를 누름 */
internal fun RestoreController.merge() = merge(requireNotNull(prepared))

/** 확인 화면에서 [바꾸기]를 누름 */
internal fun RestoreController.replace() = replace(requireNotNull(prepared))

/** 복원하지 않고 확인 화면을 닫음 */
internal fun RestoreController.discard() = discard(requireNotNull(prepared))

/** 결과 화면을 닫음. 사본 정리는 뒤에서 돌아, 같은 폴더를 쓰는 다음 컨트롤러와 엇갈리지 않게 끝날 때까지 기다림 */
internal suspend fun TestPhone.dismiss(controller: RestoreController) {
    controller.dismiss()
    until { !fs.exists(work / "incoming") }
}

/** 조건이 참이 될 때까지 기다림 */
internal suspend fun until(check: suspend () -> Boolean) = withContext(Dispatchers.Default) {
    withTimeout(10_000) {
        while (!check()) kotlinx.coroutines.delay(10)
    }
}

/**
 * 드라이브에 보낸 요청 수
 * 사진과 목록 파일은 여러 스레드에서 동시에 받아 원자 값으로 셈
 */
@OptIn(ExperimentalAtomicApi::class)
internal class CountingDrive(private val real: DriveApi) : DriveApi by real {
    private val listCalls = AtomicInt(0)
    private val downloadCalls = AtomicInt(0)

    val lists: Int
        get() = listCalls.load()
    val downloads: Int
        get() = downloadCalls.load()
    val requests: Int
        get() = lists + downloads

    override suspend fun list(query: DriveQuery, pageToken: String?): DrivePage {
        listCalls += 1
        return real.list(query, pageToken)
    }

    override suspend fun get(fileId: String): DriveFile {
        listCalls += 1
        return real.get(fileId)
    }

    override suspend fun download(fileId: String, to: Path): Long {
        downloadCalls += 1
        return real.download(fileId, to)
    }
}

/**
 * 사진을 [after]장 받은 뒤로는 네트워크가 끊긴 드라이브
 * 사진은 동시에 받으니 잠그고 계산
 */
internal class CutDrive(private val real: DriveApi, private val after: Int) : DriveApi by real {
    private val lock = Mutex()
    private var served = 0

    override suspend fun download(fileId: String, to: Path): Long {
        val allowed = lock.withLock { served++ < after }
        if (!allowed) throw DriveException(BackupFailure.OFFLINE)
        return real.download(fileId, to)
    }
}

/**
 * 파일을 쓸 때 실패하는 기기
 * [jam]이 참인 경로에서 저장 공간이 없는 것처럼 굶
 */
internal class JammedFiles(base: FileSystem, var jam: (Path) -> Boolean = { false }) : ForwardingFileSystem(base) {
    override fun sink(file: Path, mustCreate: Boolean): Sink {
        if (jam(file)) throw IOException("저장 공간이 없다")
        return super.sink(file, mustCreate)
    }
}

/** 드라이브에서 찾은 대기 사진을 모두 받음 */
internal suspend fun PhotoFetcher.fetch(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) =
    fetch(look(), PhotoTally(), emptyList(), onProgress)
