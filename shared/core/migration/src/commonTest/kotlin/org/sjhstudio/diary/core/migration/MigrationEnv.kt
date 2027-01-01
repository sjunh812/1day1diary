package org.sjhstudio.diary.core.migration

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.useWriterConnection
import kotlinx.datetime.TimeZone
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DiaryDatabaseConstructor
import org.sjhstudio.diary.core.database.configured
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.testing.TestClock

/** 이전 시험의 기기 하나. 옛 파일 자리와 새 파일 자리를 가짐 */
internal class MigrationEnv(val dir: TempDir) {
    val clock = TestClock()
    var ids = 0
    var free = Long.MAX_VALUE
    val legacy =
        LegacyFiles(
            noteDb = dir.root / "databases" / "note.db",
            prefXml = dir.root / "shared_prefs" / "pref.xml",
            pref2Xml = dir.root / "shared_prefs" / "pref2.xml"
        )
    val paths =
        MigrationPaths(
            legacy = legacy,
            snapshotDir = dir.root / "files" / "legacy-snapshot",
            migrationDir = dir.root / "files" / "migration",
            mediaDir = dir.root / "files" / "media",
            databasePath = dir.root / "databases" / "diary.db"
        )

    fun open(path: String): DiaryDatabase = Room
        .databaseBuilder(path, DiaryDatabaseConstructor::initialize)
        .configured()
        .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
        .build()

    /** [name] 파일을 쓸 공간만 없음 */
    fun fullFor(name: String): FileSystem = object : ForwardingFileSystem(dir.fs) {
        override fun sink(file: Path, mustCreate: Boolean): Sink {
            if (file.name == name) throw IOException("ENOSPC")
            return super.sink(file, mustCreate)
        }
    }

    fun runner(
        versionCode: Int = 37,
        makeThumbnail: (suspend (Path) -> Boolean)? = null,
        openDb: (String) -> DiaryDatabase = ::open,
        events: MigrationEvents = object : MigrationEvents {},
        arriving: suspend (suspend () -> Unit) -> Unit = { it() },
        fileSystem: FileSystem = dir.fs
    ) = MigrationRunner(
        fileSystem = fileSystem,
        paths = paths,
        clock = clock,
        timeZone = TimeZone.of("Asia/Seoul"),
        newId = { "id-${ids++}" },
        freeBytes = { free },
        openDatabase = openDb,
        imageSize = { 100 to 50 },
        versionCode = versionCode,
        makeThumbnail = makeThumbnail,
        events = events,
        arriving = arriving
    )

    /**
     * 검증에 들어설 때 [action] 실행
     * 복사와 검증 사이에 무언가 어긋난 상황을 만듦
     */
    fun onVerifying(action: () -> Unit) = object : MigrationEvents {
        override fun stepStarted(step: MigrationStep) {
            if (step == MigrationStep.VERIFYING) action()
        }
    }

    /** 사진 목록의 해시를 바꿔 그 사진이 든 일기의 지문을 어긋나게 함 */
    fun breakFingerprints() {
        val list = paths.photosJson
        val text = dir.fs.read(list) { readUtf8() }
        dir.fs.write(list) { writeUtf8(text.replace(Regex("\"sha256\":\"[0-9a-f]{64}\""), "\"sha256\":\"${"0".repeat(64)}\"")) }
    }

    /** [photo]의 해시만 목록에서 바꿔 그 사진이 든 일기 하나의 지문을 어긋나게 함 */
    fun breakFingerprintOf(photo: Path) {
        val text = dir.fs.read(paths.photosJson) { readUtf8() }
        dir.fs.write(paths.photosJson) { writeUtf8(text.replace(sha(photo), "0".repeat(64))) }
    }

    fun restoreFingerprintOf(photo: Path) {
        val text = dir.fs.read(paths.photosJson) { readUtf8() }
        dir.fs.write(paths.photosJson) { writeUtf8(text.replace("0".repeat(64), sha(photo))) }
    }

    /** 새 버전이 더 잘 읽는 상황. 손상된 옛 DB가 원본과 사본, 사본 목록까지 처음부터 [healthy]였던 것처럼 바꿈 */
    fun nowReads(healthy: Path) {
        val manifest = paths.snapshotDir / LegacySnapshotter.MANIFEST
        val damaged = sha(legacy.noteDb)
        listOf(legacy.noteDb, paths.snapshotDir / legacy.noteDb.name).forEach { target ->
            dir.fs.delete(target)
            dir.fs.copy(healthy, target)
        }
        val text = dir.fs.read(manifest) { readUtf8() }
        check(damaged in text)
        dir.fs.write(manifest) { writeUtf8(text.replace(damaged, sha(healthy))) }
    }

    fun photo(name: String, bytes: ByteArray): Path = dir.write("cache/$name", bytes)

    fun migrationFiles(): Set<String> = dir.fs.list(paths.migrationDir).map { it.name }.toSet()

    fun sha(path: Path) = LegacySnapshotter(dir.fs, clock).sha256(path)

    /** [blocked]가 있지만 읽으면 실패하는 저장소 */
    fun unreadable(blocked: Path): FileSystem = object : ForwardingFileSystem(dir.fs) {
        override fun source(file: Path): Source = if (file == blocked) throw IOException("EIO") else super.source(file)
    }

    /** 검증 단계에서 끊긴 이전. 사진 사본과 목록은 남고 일기는 아직 안 옮겨짐 */
    fun failAtVerifying() = object : MigrationEvents {
        override fun stepStarted(step: MigrationStep) {
            check(step != MigrationStep.VERIFYING) { "끊김" }
        }
    }
}

/** 사진 목록([list])에서 [sha]를 늘 다르게 읽어, 그 사진이 든 일기가 검증에서 빠지는 저장소 */
internal class WrongPhotoRecord(real: FileSystem, private val list: Path, private val sha: String) : ForwardingFileSystem(real) {
    override fun source(file: Path): Source {
        val source = super.source(file)
        if (file != list) return source
        val text = source.buffer().use { it.readUtf8() }
        return Buffer().writeUtf8(text.replace(sha, "0".repeat(sha.length)))
    }
}

/** 2.8.1까지 만든 DB에는 지난 일기를 들인 차례가 없음 */
internal suspend fun DiaryDatabase.forgetTurns() = useWriterConnection { connection ->
    connection.usePrepared("PRAGMA application_id = 0") { it.step() }
}
