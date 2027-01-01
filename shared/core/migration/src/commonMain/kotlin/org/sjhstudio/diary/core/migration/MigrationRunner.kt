package org.sjhstudio.diary.core.migration

import androidx.room3.withWriteTransaction
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.data.photo.ThumbnailEncoder
import org.sjhstudio.diary.core.database.Arrival
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.database.asModel
import org.sjhstudio.diary.core.database.nextTurn
import org.sjhstudio.diary.core.database.turnOf
import org.sjhstudio.diary.core.database.withDurableTransaction
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.MigratedSetting
import org.sjhstudio.diary.core.model.MigrationFailure
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.core.model.MigrationState
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.AnalyticsEvents

/**
 * 이전이 읽고 쓰는 자리
 * Android가 `AppFiles`와 `Context`로 채움
 */
data class MigrationPaths(
    val legacy: LegacyFiles,
    val snapshotDir: Path,
    val migrationDir: Path,
    val mediaDir: Path,
    /** 이전이 끝나면 새 DB가 이 이름이 됨(`databases/diary.db`) */
    val databasePath: Path,
    val backupDir: Path = migrationDir
) {
    val newDatabase: Path get() = migrationDir / "diary-new.db"
    val photosJson: Path get() = snapshotDir / "photos.json"
}

/**
 * 진행 화면이 0.25초마다 읽는 값
 * 일기 내용과 사진은 없음
 */
data class MigrationProgress(
    val step: MigrationStep,
    val entriesDone: Int = 0,
    val entriesTotal: Int = 0,
    val photosDone: Int = 0,
    val photosTotal: Int = 0
)

sealed interface MigrationResult {
    /**
     * 원본이 없음(새로 설치)
     * 상태 파일을 쓰지 않음
     */
    data object NoLegacy : MigrationResult

    /** 이미 `Done`·`Partial` */
    data class AlreadyFinished(val state: MigrationState) : MigrationResult

    /** [showResult]가 false면 옮길 일기가 0편이라 결과 화면 없이 지나감 */
    data class Finished(
        val report: MigrationReport,
        val showResult: Boolean,
        /** 이번에 새로 더한 일기. 앞선 시도가 넣어 이미 보이던 일기는 빠짐 */
        val added: Int = report.entriesMigrated
    ) : MigrationResult

    data class Failed(
        val step: MigrationStep,
        val kind: MigrationFailureKind,
        /** 공간이 부족할 때 더 있어야 하는 바이트(필요한 양 - 남은 양) */
        val neededBytes: Long? = null
    ) : MigrationResult
}

/**
 * 사용 통계로 보낼 이전 사건(contracts/migration-flow.md "보내도 되는 값")
 * 내용은 구간과 열거형뿐
 */
interface MigrationEvents {
    fun started(entries: Int, photos: Int, attempt: Int) = Unit

    /** 단계(Snapshotting, Copying, Verifying, Committing)에 들어서 `state.json`에 적은 직후 */
    fun stepStarted(step: MigrationStep) = Unit

    fun finished(report: MigrationReport, durationMillis: Long) = Unit

    fun failed(step: MigrationStep, kind: MigrationFailureKind, attempt: Int) = Unit
}

/**
 * 1.7.x 기록을 새 DB로 옮김(contracts/migration-flow.md)
 *
 * 원본은 고치거나 지우지 않음
 * 사본을 만들고, 사본을 읽어 임시 DB에 쓰고, 줄마다 지문으로 검증한 뒤에야
 * 임시 DB를 `diary.db`로 이름만 바꿈
 * 어느 단계에서 끊겨도 다음 시작에 처음부터 다시 함
 *
 * 일기 몇 편이 문제여도 멈추지 않음
 * 그 일기만 빼고 나머지를 옮겨 앱을 쓰게 하고, 뺀 일기는 결과에 알린 뒤
 * 앱이 업데이트되면 다시 읽음
 * 사진 파일이 깨졌으면 일기는 두고 그 사진만 찾을 수 없는 사진으로 둠
 * 한 편도 옮기지 못할 때만 실패
 * 실패하면 임시 DB만 지우고 사본과 옮긴 사진은 남김(헌법 I)
 */
class MigrationRunner(
    private val fileSystem: FileSystem,
    private val paths: MigrationPaths,
    private val clock: Clock,
    private val timeZone: TimeZone,
    private val newId: () -> String,
    /** 그 폴더가 있는 저장소의 남은 바이트 */
    private val freeBytes: (Path) -> Long,
    /** 이 경로에 Room DB 열기(임시 DB는 TRUNCATE 저널) */
    private val openDatabase: (String) -> DiaryDatabase,
    imageSize: ImageSizeReader,
    private val events: MigrationEvents = object : MigrationEvents {},
    /**
     * 지금 앱의 versionCode.
     * 처음 옮긴 버전을 적어 두고, 일부만 옮겨진 기기는 이보다 높은 버전에서만 다시 읽음
     */
    private val versionCode: Int = 0,
    /**
     * 옮긴 사진의 썸네일 생성
     * 실패해도 이전은 계속하고 수만 계산
     * 앱은 `ThumbnailRepository.ensure`를 넘김
     */
    private val makeThumbnail: (suspend (Path) -> Boolean)? = null,
    /** 큰 사진을 줄이는 인코더. 앱은 새로 붙인 사진과 같은 것을 넘김 */
    shrink: ThumbnailEncoder? = null,
    /**
     * 이미 쓰는 일기 DB에 지난 일기·사진을 넣는 짧은 순간을 감쌈
     * 앱은 배지가 받은 날을 실제 날로 세게 `BadgeRepository.restoring`을 넘김
     */
    private val arriving: suspend (suspend () -> Unit) -> Unit = { it() },
    private val io: CoroutineDispatcher = Dispatchers.IO
) : LegacyMigration,
    MigrationQueries by LegacyQueries(fileSystem, paths, io) {
    private val store = MigrationStateStore(fileSystem, paths.migrationDir)
    private val moved = MovedNumbers(fileSystem, paths.migrationDir)
    private val arrivals = MovedEntries(moved, PhotoAliases(fileSystem, paths.backupDir))
    private val photoRecords = PhotoRecordFile(fileSystem, paths)
    private val snapshotter = LegacySnapshotter(fileSystem, clock)
    private val recovery = SnapshotRecovery(fileSystem, snapshotter, paths.legacy, paths.snapshotDir)
    private val importer = MediaImporter(fileSystem, paths.mediaDir, imageSize, clock, newId, shrink)
    private val transfer = EntryTransfer()
    private val journal = MigrationJournal()
    private val files = MigrationFiles()
    private val photoRecheck = MissingPhotoRecheck(store, importer, photoRecords, clock, paths.mediaDir, transfer::makeThumbnails)
    private val _progress = MutableStateFlow(MigrationProgress(MigrationStep.NOT_STARTED))
    override val progress: StateFlow<MigrationProgress> = _progress.asStateFlow()

    /**
     * 어떤 실패도 앱을 끄지 않게 결과로 바꿈
     * 공간이 꽉 찬 기기는 상태 파일 쓰기부터 실패함
     * 꺼지면 다시 켜도 같은 자리에서 또 꺼짐
     */
    override suspend fun run(): MigrationResult = withContext(io) {
        val previous = store.readState()
        migrationAttempt {
            InitialMigration().resume(previous)
        }.getOrElse {
            // DB를 바꾸다 멈췄으면 그 단계로 적어 다음 시도에서 바뀐 DB부터 다시 확인
            val step = if (previous.stoppedAtCommit) MigrationStep.COMMITTING else MigrationStep.SNAPSHOTTING
            journal.failOrNoSpace(step, MigrationFailureKind.UNKNOWN, previous.attempt + 1)
        }
    }

    /**
     * `Partial`인 기기에서 앱 업데이트 뒤 처음 한 번만 못 읽은 일기를 다시 읽음
     * 새 DB를 버리지 않고, 아직 `entry`에 없는 레거시 줄만 더함
     * 그 사이 쓴 일기는 그대로
     * 사진을 옮길 공간이 모자라면 아무것도 더하지 않고 상태를 그대로 둠(docs/migration.md 원칙 6)
     * 다시 읽을 때가 아니면 null.
     */
    override suspend fun retryPartial(db: DiaryDatabase): PartialRetry? = withContext(io) {
        val state = store.readState()
        if (state.step != MigrationStep.PARTIAL || versionCode <= state.retriedVersionCode) return@withContext null
        // 사본을 읽으면 바뀔 수 있어, 읽기 오류로 그만둘 일은 먼저 끝냄
        val old = store.readReportUnlessBroken()
        val whole = migrationAttempt { recovery.restore(copiedBefore = true) }.getOrElse {
            val shortage = files.snapshotShortage()
            return@withContext if (shortage > 0) PartialRetry.NoSpace(shortage) else PartialRetry.Added(0)
        }
        val (notes, summary) = files.readSnapshot() ?: return@withContext PartialRetry.Added(0)
        val (known, missing) = transfer.split(db, notes, arrivals.inPartial(db, notes, old, files.copiedAt(), whole), whole)
        val shortage = if (missing.isEmpty()) 0 else files.spaceShortage(missing.photos())
        if (shortage > 0) {
            // 이번에 더하지 못해도 번호는 남김. 그사이 삭제한 일기를 되살리지 않음
            quietly { moved.record(known, db.turnOf(Arrival.MIGRATION)) }
            return@withContext PartialRetry.NoSpace(shortage)
        }
        moved.record(known, db.turnOf(Arrival.MIGRATION))
        val counts = Counts()
        val arrived = if (missing.isEmpty()) known else transfer.addVerified(db, notes.size, missing, known, whole, counts)
        val leftOut = notes.leftOutOf(arrived)
        val added = missing.size - leftOut - counts.matched
        // 지난 결과에 더하지 않고 사본에서 다시 셈. 지난 편수는 적게 적혔거나, 결과를 적기 전에 끊겼을 수 있음
        val report = if (whole || old == null) {
            val here = arrivals.arrived(db, notes, arrived)
            val total = countMoved(db, here)
            total.thumbnailsFailed = (old?.thumbnailsFailed ?: 0) + counts.thumbnailsFailed
            total.report(here.size, summary.unreadable + leftOut, sure = whole && notes.allConfirmed(arrived, leftOut))
        } else {
            // 온전하지 않은 사본에서 세면 편수가 줄 수 있음
            counts.addTo(old, added)
        }
        store.writeReport(report)
        // 끝까지 돈 뒤에 적음. 도중에 꺼지면 다음에 켤 때 다시 읽음
        val step = if (report.outcome == MigrationOutcome.DONE) MigrationStep.DONE else MigrationStep.PARTIAL
        store.writeState(store.readState().copy(step = step, retriedVersionCode = versionCode, updatedAt = clock.now()))
        PartialRetry.Added(added)
    }

    override suspend fun defer() = withContext(io) {
        val state = store.readState()
        if (state.step != MigrationStep.FAILED) return@withContext
        store.writeState(state.copy(step = MigrationStep.DEFERRED, retriedVersionCode = versionCode, updatedAt = clock.now()))
    }

    /**
     * 미뤄 둔 이전을 지금 일기 DB에 더함
     * 그 사이 쓴 일기가 있어 임시 DB로 바꾸지 않고 없는 줄만 넣음
     * 실패하면 상태를 그대로 둠
     * 앱은 이미 쓰는 중이라 실패 화면으로 돌아가지 않음
     * 도중에 꺼져도 앱을 열 때마다 되풀이하지 않게 버전을 먼저 적고, 공간이 부족했으면 비운 뒤 다시 하게 거둠
     */
    override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult = withContext(io) {
        val state = store.readState()
        if (state.step != MigrationStep.DEFERRED || (onlyAfterUpdate && versionCode <= state.retriedVersionCode)) {
            return@withContext MigrationResult.AlreadyFinished(state)
        }
        val attempted = state.copy(attempt = state.attempt + 1, updatedAt = clock.now())
        migrationAttempt { store.writeState(attempted.copy(retriedVersionCode = versionCode)) }
            .getOrElse { return@withContext files.failure(MigrationStep.SNAPSHOTTING, MigrationFailureKind.SNAPSHOT_IO) }
        val result = DeferredMigration(db, attempted.attempt).run()
        if (result is MigrationResult.Failed && result.kind == MigrationFailureKind.NO_SPACE) {
            migrationAttempt { store.writeState(attempted) }
        }
        result
    }

    override suspend fun recheckMissingPhotos(db: DiaryDatabase): Int? = withContext(io) { photoRecheck.run(db) }

    override suspend fun cleanUpSupportFiles(): Boolean = withContext(io) {
        SupportFiles(fileSystem, paths.migrationDir, clock).deleteExpired()
    }

    override suspend fun supportSummary(): SupportSummary = withContext(io) {
        val state = store.readState()
        val report = store.readReport()
        val entries =
            report?.entriesTotal
                ?: runCatching {
                    val snapshot = paths.snapshotDir / paths.legacy.noteDb.name
                    // 뜨다 만 사본은 열지 않음. WAL이 합쳐져 원본과 같은지 확인하지 못함
                    files.copiedAt()?.let { LegacyDbReader.open(snapshot.toString()).use { it.count()?.toInt() } }
                }.getOrNull()
                ?: 0
        val photos = report?.let { it.photosFound + it.photosMissing } ?: runCatching { photoRecords.read().size }.getOrDefault(0)
        SupportSummary(
            failure = state.failure,
            attempt = state.attempt,
            entriesBucket = AnalyticsEvents.countBucket(entries),
            photosBucket = AnalyticsEvents.countBucket(photos),
            unreadableBucket = AnalyticsEvents.countBucket(report?.entriesUnreadable ?: 0)
        )
    }

    /** [sure]는 빠진 일기가 없는지 확인했는지. 온전한 사본에서 읽었고 확인하지 못한 번호가 없어야 함 */
    private fun Counts.report(migrated: Int, unreadable: Int, sure: Boolean = true) =
        toReport(migrated, unreadable, sure, journal.migratedSettings(), clock.now())

    /**
     * 이미 [db]에 들어 있는 [notes]의 사진과 날짜를 다시 셈. 백업에서 합쳐 온 같은 일기도 옮긴 일기
     * 2.8.0까지는 나중에 다시 찾은 사진을 사진 목록에 적지 않아 그 일기에 보이는 사진도 함께 봄
     */
    private suspend fun countMoved(db: DiaryDatabase, notes: List<LegacyNote>): Counts {
        val copied = photoRecords.readUnlessBroken().filter { it.sha256 != null }.mapTo(HashSet()) { it.path }
        // 사본이 다 있으면 일기를 읽지 않음
        val shown =
            if (copied.containsAll(notes.photos())) emptyMap() else db.mediaDao().foundLegacyPaths().groupBy({ it.entryId }, { it.path })
        val rows = if (shown.isEmpty()) emptyList() else db.entryDao().legacyRows().filter { it.id in shown }
        val numbered = rows.associateBy { it.legacyId to it.legacyCreateDate }
        val written = rows.associateBy { it.legacyCreateDate to it.plainText }
        val mapper = LegacyEntryMapper(currentDate(clock, timeZone), timeZone) { "" }
        val counts = Counts()
        for (note in notes) {
            val row = numbered[note.id.toInt() to note.createDate] ?: written[note.createDate to note.contents.orEmpty()]
            val own = row?.let { shown[it.id] }.orEmpty()
            for (path in PhotoPaths.fragments(note.picture)) {
                if (path in copied ||
                    path in own
                ) {
                    counts.photosFound++
                } else {
                    counts.photosMissing++
                }
            }
            val at = mapper.writtenAt(note)
            if (at.differs) counts.dateDiffers++
            if (at.unparsed) counts.dateUnparsed++
        }
        return counts
    }

    private class MismatchException : Exception()

    /** 이미 옮긴 번호와 아직 옮기지 않은 일기 */
    private data class SplitNotes(val moved: MovedList, val missing: List<LegacyNote>)

    /** 미뤄 둔 이전. 이미 쓰는 [db]에 없는 일기만 더함 */
    private inner class DeferredMigration(private val db: DiaryDatabase, private val attempt: Int) {
        private val startedAt = clock.now()

        private val copiedAt by lazy { files.copiedAt() }

        suspend fun run(): MigrationResult = migrationAttempt {
            val shortage = files.snapshotShortage()
            if (shortage > 0) noSpace(maxOf(shortage, knownPhotoShortage())) else copyAndAdd()
        }.getOrElse { files.failure(MigrationStep.SNAPSHOTTING, MigrationFailureKind.READ_ERROR) }

        /** 앞서 뜬 사본이 있으면 사진까지 셈함. 원본만 셈하면 비운 뒤에 또 모자란다고 알림 */
        private suspend fun knownPhotoShortage(): Long {
            val (notes, _) = files.copiedAt()?.let { files.readSnapshot() } ?: return 0
            return files.spaceShortage(
                transfer.split(db, notes, arrivals.inDeferred(db, notes, copiedAt, whole = true), whole = true).missing.photos()
            )
        }

        private fun noSpace(shortage: Long) = MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, shortage)

        private suspend fun copyAndAdd(): MigrationResult {
            val whole = migrationAttempt { recovery.restore(journal.tookSnapshot()) }
                .getOrElse { return files.failure(MigrationStep.SNAPSHOTTING, MigrationFailureKind.SNAPSHOT_IO) }
            return files.readSnapshot()?.let { (notes, summary) -> addMissing(notes, summary.unreadable, whole) }
                ?: MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.READ_ERROR)
        }

        private suspend fun addMissing(notes: List<LegacyNote>, unreadable: Int, whole: Boolean): MigrationResult {
            val (known, missing) = transfer.split(db, notes, arrivals.inDeferred(db, notes, copiedAt, whole), whole)
            val shortage = files.spaceShortage(missing.photos())
            if (shortage > 0) {
                quietly { moved.record(known, db.turnOf(Arrival.MIGRATION)) }
                return noSpace(shortage)
            }
            return migrationAttempt {
                moved.record(known, db.turnOf(Arrival.MIGRATION))
                val counts = Counts()
                val arrived = if (missing.isEmpty()) known else transfer.addVerified(db, notes.size, missing, known, whole, counts)
                val leftOut = notes.leftOutOf(arrived)
                // 이미 들어 있는 일기가 있으면 남은 일기가 모두 빠져도 일부만 옮긴 이전
                if (leftOut > 0 && leftOut == notes.size) {
                    MigrationResult.Failed(MigrationStep.VERIFYING, MigrationFailureKind.MISMATCH)
                } else {
                    val added = missing.size - leftOut - counts.matched
                    // 더한 것만 세면 합쳐 온 일기가 빠져, 다음에 모자란 사본을 알아보지 못함
                    val here = arrivals.arrived(db, notes, arrived)
                    val total = countMoved(db, here)
                    total.thumbnailsFailed = counts.thumbnailsFailed
                    finish(total.report(here.size, unreadable + leftOut, whole && notes.allConfirmed(arrived, leftOut)), added)
                }
            }.getOrElse { files.failure(MigrationStep.COPYING, MigrationFailureKind.WRITE_ERROR) }
        }

        private fun finish(report: MigrationReport, added: Int): MigrationResult {
            store.writeReport(report)
            val step = if (report.outcome == MigrationOutcome.PARTIAL) MigrationStep.PARTIAL else MigrationStep.DONE
            journal.writeFinal(step, attempt, startedAt)
            events.finished(report, (clock.now() - startedAt).inWholeMilliseconds)
            return MigrationResult.Finished(report, showResult = false, added)
        }
    }

    private inner class InitialMigration {
        private val startedAt by lazy { clock.now() }

        suspend fun resume(previous: MigrationState): MigrationResult = when {
            previous.step == MigrationStep.DONE || previous.step == MigrationStep.PARTIAL || previous.step == MigrationStep.DEFERRED ->
                MigrationResult.AlreadyFinished(previous)

            else -> afterCommit(previous) ?: when {
                !paths.legacy.exist(fileSystem) -> MigrationResult.NoLegacy
                hasEntriesOrDrafts() -> deferRetry(previous)
                else -> migrate(attempt = previous.attempt + 1)
            }
        }

        /**
         * 공간이 차 미뤘다고 적지 못해도 앱은 열림
         * 그사이 쓴 일기나 임시 저장본이 있으면 새 DB로 덮지 않고 미룬 이전으로 돌림
         * 미룬 이전은 없는 일기만 더함
         */
        private fun deferRetry(previous: MigrationState): MigrationResult {
            val deferred = previous.copy(step = MigrationStep.DEFERRED, retriedVersionCode = versionCode, updatedAt = clock.now())
            store.writeState(deferred)
            return MigrationResult.AlreadyFinished(deferred)
        }

        private suspend fun hasEntriesOrDrafts(): Boolean {
            if (!fileSystem.exists(paths.databasePath)) return false
            val db = openDatabase(paths.databasePath.toString())
            return try {
                db.entryDao().countAll() > 0 || db.draftDao().hasDrafts()
            } finally {
                db.close()
            }
        }

        /**
         * 이름을 바꾼 뒤 끊겼으면 지문만 다시 보고 맞으면 끝냄
         * 맞지 않아도 일기가 있으면 지우지 않고 미룬 이전으로 돌림
         * 그 사이 사용자가 쓰거나 고쳤을 수 있음(헌법 I)
         */
        private suspend fun afterCommit(previous: MigrationState): MigrationResult? {
            if (!previous.stoppedAtCommit || !fileSystem.exists(paths.databasePath)) return null
            val committed = moved.reliable
            // 잠깐 읽지 못한 결과를 없는 것으로 보고 다시 세면 그사이 지운 일기가 못 옮긴 일기로 바뀜
            val saved = store.readReportUnlessBroken()
            // 결과는 DB 교체가 끝난 뒤에만 씀. 이후 지운 글이 있어도 옛 사본으로 덮지 않음
            val report = if (saved != null) {
                val db = openDatabase(paths.databasePath.toString())
                try {
                    db.entryDao().countAll()
                    saved
                } finally {
                    db.close()
                }
            } else {
                orElseOnFailure(null) { recoverReport() }
            }
            return when {
                report != null -> {
                    val step = if (report.outcome == MigrationOutcome.PARTIAL) MigrationStep.PARTIAL else MigrationStep.DONE
                    journal.writeFinal(step, previous.attempt, previous.startedAt ?: clock.now())
                    MigrationResult.Finished(report, showResult = true)
                }

                hasEntriesOrDrafts() || committed -> deferRetry(previous)

                else -> {
                    files.deleteDatabase(paths.databasePath)
                    null
                }
            }
        }

        private suspend fun migrate(attempt: Int): MigrationResult {
            val start = startedAt
            var step = MigrationStep.SNAPSHOTTING
            return migrationAttempt {
                fun enter(next: MigrationStep) {
                    step = next
                    journal.writeStep(step, attempt, start)
                }
                prepare(attempt, ::enter)
            }.getOrElse { error ->
                when {
                    error is MismatchException -> journal.fail(step, MigrationFailureKind.MISMATCH, attempt)
                    step == MigrationStep.COPYING -> journal.failOrNoSpace(step, MigrationFailureKind.WRITE_ERROR, attempt)
                    else -> journal.failOrNoSpace(step, MigrationFailureKind.UNKNOWN, attempt)
                }
            }
        }

        private suspend fun prepare(attempt: Int, enter: (MigrationStep) -> Unit): MigrationResult {
            val step = MigrationStep.SNAPSHOTTING
            val copiedBefore = journal.tookSnapshot()
            moved.forget()
            files.deleteDatabase(paths.newDatabase)
            // 상태 파일조차 못 쓰는 기기에서도 얼마나 더 필요한지 알림
            // 앞서 뜬 사본이 있으면 사진까지 셈함
            val shortage = files.snapshotShortage()
            if (shortage > 0) {
                // 목록을 적기 전의 사본은 열지 않음. 읽으면 WAL이 합쳐져 원본과 같은지 확인할 수 없음
                val known = files.copiedAt()?.let { files.readSnapshot() }?.let { (notes, _) -> copyShortage(notes.photos()) } ?: 0
                return journal.fail(step, MigrationFailureKind.NO_SPACE, attempt, maxOf(shortage, known))
            }
            enter(step)
            return migrationAttempt { recovery.restore(copiedBefore) }.fold(
                onSuccess = { whole ->
                    files.readSnapshot()?.let { (notes, summary) -> checkSpace(notes, summary, whole, attempt, enter) }
                        ?: journal.fail(step, MigrationFailureKind.READ_ERROR, attempt)
                },
                onFailure = { journal.failOrNoSpace(step, MigrationFailureKind.SNAPSHOT_IO, attempt) }
            )
        }

        private suspend fun checkSpace(
            notes: List<LegacyNote>,
            summary: LegacyReadSummary,
            whole: Boolean,
            attempt: Int,
            enter: (MigrationStep) -> Unit
        ): MigrationResult {
            if (notes.isEmpty() && summary.unreadable == 0 && whole) {
                val report = emptyReport(clock.now())
                store.writeReport(report)
                journal.writeFinal(MigrationStep.DONE, attempt, startedAt)
                return MigrationResult.Finished(report, showResult = false)
            }

            val fragments = notes.photos()
            val shortage = copyShortage(fragments)
            return if (shortage > 0) {
                journal.fail(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, attempt, shortage)
            } else {
                commit(notes, summary, whole, attempt, enter)
            }
        }

        /** 새 DB와 사진, 썸네일까지 옮기기에 모자란 바이트 */
        private fun copyShortage(fragments: List<String>): Long =
            files.spaceShortage(fragments) + files.legacyDbBytes() + fragments.size * THUMBNAIL_BYTES

        private suspend fun commit(
            notes: List<LegacyNote>,
            summary: LegacyReadSummary,
            whole: Boolean,
            attempt: Int,
            enter: (MigrationStep) -> Unit
        ): MigrationResult {
            enter(MigrationStep.COPYING)
            val photoCount = notes.photos().size
            events.started(notes.size, photoCount, attempt)
            val counts = Counts()
            var leftOut = 0
            fileSystem.createDirectories(paths.migrationDir)
            val db = openDatabase(paths.newDatabase.toString())
            try {
                transfer.copy(db, notes, photoCount, counts)
                // 한 편도 쓰지 못했으면 새 DB 자체가 문제
                check(counts.written > 0) { "한 편도 쓰지 못함" }
                enter(MigrationStep.VERIFYING)
                leftOut = Verification(db, counts).verify(notes.size)
                if (leftOut == notes.size) throw MismatchException()
                val arrived = db.entryDao().legacyRows().mapNotNullTo(HashSet()) { it.legacyId }
                moved.stage(MovedList(emptySet()).with(arrived, whole), turn = null)
            } finally {
                db.close()
            }

            enter(MigrationStep.COMMITTING)
            // 옮기는 것은 DB 파일 하나. 닫은 뒤 남는 빈 저널·잠금 파일 정리
            files.deleteSidecars(paths.newDatabase)
            // 빈 채 열렸던 옛 DB의 WAL이 새 DB에 다시 적용되지 않게
            files.deleteSidecars(paths.databasePath)
            paths.databasePath.parent?.let(fileSystem::createDirectories)
            fileSystem.atomicMove(paths.newDatabase, paths.databasePath)
            moved.settle()
            val report = counts.report(notes.size - leftOut, summary.unreadable + leftOut, whole)
            store.writeReport(report)
            val finalStep = if (report.outcome == MigrationOutcome.PARTIAL) MigrationStep.PARTIAL else MigrationStep.DONE
            journal.writeFinal(finalStep, attempt, startedAt)
            events.finished(report, (clock.now() - startedAt).inWholeMilliseconds)
            return MigrationResult.Finished(report, showResult = true)
        }

        /** 빈 DB에 옮긴 번호라 합쳐 온 일기의 번호가 섞이지 않음 */
        private fun recordedAtCommit(turn: Int): MovedList = moved.read(turn).let { MovedList(it.numbers, it.doubtful) }

        /** `Committing`에서 끊긴 뒤: 이미 이름을 바꾼 `diary.db`를 지문으로 다시 봄 */
        private suspend fun recoverReport(): MigrationReport {
            val whole = recovery.restore(copiedBefore = true)
            val (notes, summary) = files.readSnapshot() ?: error("사본을 읽지 못함")
            val db = openDatabase(paths.databasePath.toString())
            val report =
                try {
                    moved.forgetUnsure()
                    val numbers = arrivals.same(db, notes, files.copiedAt())
                    // 적지 못해도 앱은 쓰게 함. 번호는 다음에 일기 DB에서 되찾음
                    val turn = db.turnOf(Arrival.MIGRATION)
                    if (numbers.isNotEmpty()) quietly { moved.record(recordedAtCommit(turn).with(numbers, whole), turn) }
                    // 앱이 이미 열렸던 길이라 다른 일기는 사용자가 고친 글일 수 있음
                    val leftOut = Verification(db, keep = true).verify(notes.size)
                    // DB 교체 뒤에 기록한 번호는 이후에 모두 삭제했어도 옮긴 일기
                    val committed = recordedAtCommit(turn).confirmed
                    val arrived = notes.filter { it.id.toInt() in numbers || it.id.toInt() in committed }
                    if (leftOut == notes.size && arrived.isEmpty()) throw MismatchException()
                    countMoved(db, arrived).report(arrived.size, summary.unreadable + notes.size - arrived.size, whole)
                } finally {
                    db.close()
                }
            store.writeReport(report)
            return report
        }
    }

    private inner class EntryTransfer {
        suspend fun copy(db: DiaryDatabase, notes: List<LegacyNote>, photosTotal: Int, counts: Counts) {
            val mapper = LegacyEntryMapper(currentDate(clock, timeZone), timeZone, newId)
            // 앞선 시도의 목록을 이음. 원본이 사라진 사진은 이 목록으로 사본을 찾고, 다시 읽기가 앞선 사진을 지우지 않음
            val records = photoRecords.readUnlessBroken().associateByTo(LinkedHashMap()) { it.path }
            var done = 0
            var photosDone = 0
            _progress.value = MigrationProgress(MigrationStep.COPYING, 0, notes.size, 0, photosTotal)
            for (chunk in notes.chunked(CHUNK)) {
                val rows = ArrayList<CopiedRow>(chunk.size)
                val copied = ArrayList<Path>()
                for (note in chunk) {
                    // 바꾸지 못하는 일기 한 편은 검증에서 빠진 일기로 처리
                    val mapped = orElseOnFailure(null) { mapper.map(note) } ?: continue
                    val photos = importer.import(mapped.entry.id, PhotoPaths.fragments(note.picture), records)
                    for (photo in photos) {
                        records[photo.record.path] = photo.record
                        photo.media.fileName?.takeIf { photo.found }?.let { copied += paths.mediaDir / it }
                        photosDone++
                    }
                    rows += CopiedRow(mapped, photos)
                }
                counts.thumbnailsFailed += makeThumbnails(copied)
                write(db, rows).forEach(counts::add)
                // 묶음마다 적음. 복사 중에 앱이 죽어도 어느 사진을 옮겼는지 남음
                photoRecords.write(records.values.toList())
                done += chunk.size
                _progress.value = MigrationProgress(MigrationStep.COPYING, done, notes.size, photosDone, photosTotal)
            }
        }

        /**
         * 묶음째 쓰고, 실패하면 한 편씩 써서 문제없는 일기는 살림
         * 쓴 줄을 돌려줌
         */
        private suspend fun write(db: DiaryDatabase, rows: List<CopiedRow>): List<CopiedRow> =
            if (tryInsert(db, rows)) rows else rows.filter { tryInsert(db, listOf(it)) }

        private suspend fun tryInsert(db: DiaryDatabase, rows: List<CopiedRow>) = orElseOnFailure(false) {
            db.withWriteTransaction { insert(db, rows) }
            true
        }

        /** 임시 DB에 넣음. 일기 DB에는 [addVerified]가 검증한 줄만 옮김 */
        private suspend fun insert(db: DiaryDatabase, rows: List<CopiedRow>) {
            db.entryDao().insertAll(rows.map { it.mapped.entry.asEntity() })
            db.mediaDao().insertAll(rows.flatMap { row -> row.photos.map { it.media.asEntity() } })
        }

        /**
         * 썸네일을 최대 3개씩 나란히 만듦(contracts/migration-flow.md `Copying`)
         * 못 만든 수를 돌려줌
         */
        suspend fun makeThumbnails(files: List<Path>): Int {
            val make = makeThumbnail ?: return 0
            val permits = Semaphore(THUMBNAIL_PARALLEL)
            return coroutineScope {
                files.distinct()
                    .map { file -> async { permits.withPermit { orElseOnFailure(false) { make(file) } } } }
                    .awaitAll()
                    .count { !it }
            }
        }

        /**
         * 지금 일기 DB에 [missing]을 더함
         * 임시 DB에 옮겨 검증하고, 맞는 줄만 한 트랜잭션으로 넣음
         * 도중에 끊겨도 검증하지 않은 줄이 일기 DB에 남지 않음
         * 사용자가 쓰고 고친 일기는 건드리지 않게 방금 옮긴 줄만 검증
         * [known]에 이번에 넣은 번호까지 더해 돌려줌. [whole]은 [missing]을 읽은 사본이 온전한지
         */
        suspend fun addVerified(
            db: DiaryDatabase,
            expectedRows: Int,
            missing: List<LegacyNote>,
            known: MovedList,
            whole: Boolean,
            counts: Counts
        ): MovedList {
            files.deleteDatabase(paths.newDatabase)
            fileSystem.createDirectories(paths.migrationDir)
            val staging = openDatabase(paths.newDatabase.toString())
            try {
                copy(staging, missing, missing.photos().size, counts)
                val added = counts.added(missing)
                Verification(staging, counts).verify(expectedRows, only = added)
                val entries = added.values.mapNotNull { id -> id?.let { staging.entryDao().get(it) } }
                val media = entries.associate { it.id to staging.mediaDao().forEntry(it.id) }
                // 다른 기기에서 합친 일기의 옛 번호는 제외
                val arrived = known.with(entries.mapNotNullTo(HashSet()) { it.legacyId }, whole)
                moved.stage(arrived, turn = Arrival.MIGRATION.after(db.turnOf(Arrival.MIGRATION)))
                arriving {
                    // 전원이 갑자기 끊겨 방금 넣은 일기가 되돌아가면, 번호만 남아 다시 옮기지 않음
                    db.withDurableTransaction {
                        // 옮길 일기의 번호를 쥔 일기는 번호만 비움(`docs/migration.md` "미룬 이전과 합친 일기")
                        // 그사이 합치기가 같은 번호를 넣어도 막히지 않게 같은 트랜잭션에서 비움
                        val written = LegacyMatches(db.entryDao().legacyRows())
                        val (matching, incoming) = entries.partition { written.match(it) != null }
                        written.saveOriginals(db.entryDao())
                        val merger = LegacyPhotoMerge(db, clock.now().toEpochMilliseconds(), fileSystem, paths.backupDir)
                        counts.matched = matching.size
                        for (entry in matching) {
                            val match = requireNotNull(written.find(entry)).id
                            val photos = media.getValue(entry.id)
                            val merged = merger.merge(match, photos)
                            counts.remove(photos.filterNot { it in merged }.map { it.asModel() })
                        }
                        incoming.mapNotNull { it.legacyId }.chunked(SQL_ARGS).forEach { db.entryDao().clearLegacyIds(it) }
                        db.entryDao().insertAll(incoming)
                        db.mediaDao().insertAll(incoming.flatMap { media.getValue(it.id) })
                        db.nextTurn(Arrival.MIGRATION)
                    }
                    moved.settle()
                }
                return arrived
            } finally {
                staging.close()
                files.deleteDatabase(paths.newDatabase)
            }
        }

        /**
         * 아직 옮기지 않은 옛 일기를 고름
         * 옛 번호는 기기 안에서만 유일해서 다른 기기에서 합쳐 온 일기와 겹침
         * 번호만 보면 그 일기를 옮긴 것으로 치고 건너뛰어 이 기기의 옛 일기가 영영 안 옮겨짐
         * 옛 작성 시각은 초 단위까지 기기 안에서 유일하니 이 값과 글로 같은 일기를 찾음
         * 옮긴 번호([known])의 일기는 그 뒤에 고치거나 완전히 삭제했어도 다시 고르지 않음
         * 합쳐 온 같은 일기도 이 기기의 원본 번호로 옮긴 번호에 더함
         */
        suspend fun split(db: DiaryDatabase, notes: List<LegacyNote>, known: MovedList, whole: Boolean): SplitNotes {
            val written = db.entryDao().legacyRows().written()
            val (matched, remaining) = notes.filterNot { it.id.toInt() in known.settled }.partition { note ->
                // 같은 글이어도 이 기기에만 있는 사진은 사본에서 검증한 뒤 합침
                note.isIn(written) && PhotoPaths.fragments(note.picture).isEmpty()
            }
            return SplitNotes(known.with(matched.mapTo(HashSet()) { it.id.toInt() }, whole), remaining)
        }
    }

    private inner class Verification(val db: DiaryDatabase, val counts: Counts? = null, val keep: Boolean = false) {
        private val photoHashes = photoRecords.read().associate { it.path to it.sha256 }
        private val goodFiles = HashSet<String>()
        private val brokenFiles = HashSet<String>()
        private val brokenPaths = HashSet<String>()

        /**
         * 사본을 다시 읽어 줄마다 원본 지문과 새 DB 지문을 견줌
         * 지문이 다른 일기는 새 DB에서 뺌
         * 사본은 그대로라 앱이 업데이트되면 다시 읽음
         * 사진 파일이 없거나 해시가 이름과 다르면 일기는 두고 그 사진만 찾을 수 없는 사진으로 바꿈
         * 빠진 일기 수를 돌려줌
         * [only]가 있으면 그 레거시 번호만, 이번에 넣은 일기 ID로 찾아 봄(새로 쓴 일기가 있는 다시 읽기)
         * 번호로 찾으면 그사이 합쳐 온 다른 기기 일기를 틀린 일기로 보아 지움
         */
        suspend fun verify(expectedRows: Int, only: Map<Int, String?>? = null): Int {
            val (notes, _) = files.readSnapshot() ?: throw MismatchException()
            if (notes.size != expectedRows) throw MismatchException()
            val mapper = LegacyEntryMapper(currentDate(clock, timeZone), timeZone) { "" }
            var leftOut = 0
            _progress.value = _progress.value.copy(step = MigrationStep.VERIFYING)
            for (note in notes) {
                val number = note.id.toInt()
                if (only != null && number !in only) continue
                val entity = if (only == null) db.entryDao().getByLegacyId(number) else only[number]?.let { db.entryDao().get(it) }
                if (entity == null || !verifyEntry(note, entity.asModel(), mapper)) leftOut++
            }
            // 끊겨서 다시 검증할 때 지문이 맞도록 고친 사진을 목록에도 적음
            if (brokenPaths.isNotEmpty()) {
                photoRecords.write(photoRecords.read().map { if (it.path in brokenPaths) it.rejected() else it })
            }
            return leftOut
        }

        private suspend fun verifyEntry(note: LegacyNote, entry: Entry, mapper: LegacyEntryMapper): Boolean {
            val media = db.mediaDao().forEntry(entry.id).map { it.asModel() }
            val photos = PhotoPaths.fragments(note.picture).map { Fingerprint.LegacyPhoto(it, photoHashes[it]) }
            // 매핑이 이전한 날 같은 대체 값을 다시 만들어, 날짜·시각은 새 DB 값을 원본 규칙으로 다시 견줌
            val same =
                runCatching {
                    val mapped = mapper.map(note).let { it.copy(entry = it.entry.copy(date = entry.date, time = entry.time)) }
                    Fingerprint.legacyCanonical(note, mapped, photos) == Fingerprint.restoredCanonical(entry, media) &&
                        sameDateRule(note, entry)
                }.getOrDefault(false)
            if (same) {
                media.forEach { verifyPhoto(it) }
            } else {
                counts?.remove(media)
                if (!keep) db.entryDao().deletePermanently(entry.id)
            }
            return same
        }

        private suspend fun verifyPhoto(m: Media) {
            val name = m.fileName ?: return
            if (m.status != MediaStatus.NORMAL || name in goodFiles) return
            if (name !in brokenFiles && importer.verify(name)) {
                goodFiles += name
            } else {
                brokenFiles += name
                m.legacyPath?.let(brokenPaths::add)
                db.mediaDao().update(
                    m.copy(
                        status = MediaStatus.MISSING,
                        fileName = null,
                        sha256 = null,
                        width = null,
                        height = null,
                        byteSize = null
                    ).asEntity()
                )
                counts?.photoBroke()
            }
        }

        /** 원본 날짜·시각을 읽을 수 있었던 줄은 새 DB 값이 그 규칙과 같아야 함 */
        private fun sameDateRule(note: LegacyNote, entry: Entry): Boolean {
            val created = note.createDate ?: return true
            val date = LegacyEntryMapper.parseDate(created)
            val time = LegacyEntryMapper.parseTime(created)
            return (date == null || date == entry.date) && (time == null || time == entry.time)
        }
    }

    private inner class MigrationJournal {
        /** 앞서 사본을 다 떴던 기기인지. 사본은 사진 목록, 번호, 결과보다 먼저 뜸 */
        fun tookSnapshot(): Boolean = moved.reliable || fileSystem.exists(paths.photosJson) || store.readReport() != null

        /**
         * 사본에 있는 옛 설정 파일(비밀번호를 뺀 것)에서 옮긴 설정 수 계산
         * 읽지 못하면 비워 둠
         * 이 목록은 결과에 남길 뿐이라 이전을 막지 않음
         */
        fun migratedSettings(): List<MigratedSetting> = runCatching {
            fun read(name: String): Map<String, Any> {
                val path = paths.snapshotDir / name
                return if (fileSystem.exists(path)) LegacyPrefs.parse(fileSystem.read(path) { readUtf8() }) else emptyMap()
            }
            LegacySettingsMapper.migrated(read(paths.legacy.prefXml.name), read(paths.legacy.pref2Xml.name))
        }.getOrDefault(emptyList())

        fun writeStep(step: MigrationStep, attempt: Int, startedAt: Instant) {
            store.writeState(MigrationState(step = step, attempt = attempt, startedAt = startedAt, updatedAt = clock.now()))
            _progress.value = _progress.value.copy(step = step)
            // 상태를 적은 뒤에 알림
            // 개발 빌드의 강제 종료 훅이 여기서 끊어 다시 시작을 시험함
            events.stepStarted(step)
        }

        fun writeFinal(step: MigrationStep, attempt: Int, startedAt: Instant) {
            // 같은 버전에서는 같은 파일을 같은 방법으로 읽어 결과가 같으므로, 옮긴 버전을 다시 읽은 버전으로 적음
            store.writeState(
                MigrationState(
                    step = step,
                    attempt = attempt,
                    startedAt = startedAt,
                    updatedAt = clock.now(),
                    retriedVersionCode = versionCode
                )
            )
            _progress.value = _progress.value.copy(step = step)
        }

        fun fail(step: MigrationStep, kind: MigrationFailureKind, attempt: Int, neededBytes: Long? = null): MigrationResult.Failed {
            // 임시 DB만 지움
            // 사본(legacy-snapshot)과 옮긴 사진(media)은 남김
            quietly { files.deleteDatabase(paths.newDatabase) }
            // 공간이 꽉 차면 실패 기록도 못 씀
            // 기록이 없어도 실패는 화면까지 감
            quietly {
                store.writeState(
                    MigrationState(
                        step = MigrationStep.FAILED,
                        attempt = attempt,
                        updatedAt = clock.now(),
                        failure = MigrationFailure(step, kind)
                    )
                )
            }
            _progress.value = MigrationProgress(MigrationStep.FAILED)
            events.failed(step, kind, attempt)
            return MigrationResult.Failed(step, kind, neededBytes)
        }

        /** 까닭이 공간 부족인지 보고 실패로 적음 */
        fun failOrNoSpace(step: MigrationStep, kind: MigrationFailureKind, attempt: Int): MigrationResult.Failed {
            val failure = files.failure(step, kind)
            return fail(failure.step, failure.kind, attempt, failure.neededBytes)
        }
    }

    private inner class MigrationFiles {
        /** 원본을 사본으로 뜬 때. 옮긴 일기는 모두 그 뒤에 고침. 다시 시도하거나 업데이트해도 바뀌지 않음 */
        fun copiedAt(): Long? = snapshotter.readManifest(paths.snapshotDir / LegacySnapshotter.MANIFEST)?.createdAtMillis

        /**
         * 사본을 `_id` 순으로 모두 읽음
         * 열지 못하면 null.
         */
        fun readSnapshot(): Pair<List<LegacyNote>, LegacyReadSummary>? {
            val path = paths.snapshotDir / paths.legacy.noteDb.name
            if (!fileSystem.exists(path)) return emptyList<LegacyNote>() to LegacyReadSummary(0, 0)
            return runCatching {
                LegacyDbReader.open(path.toString()).use { reader ->
                    val notes = mutableListOf<LegacyNote>()
                    val summary = reader.readAll { notes += it }
                    notes to summary
                }
            }.getOrNull()
        }

        /** 최소 여유에서 모자란 바이트. 여유가 있거나 잴 수 없으면 0 */
        fun marginShortage(): Long {
            val free = runCatching { freeBytes(paths.migrationDir.parent ?: paths.migrationDir) }.getOrDefault(Long.MAX_VALUE)
            return (MARGIN_BYTES - free).coerceAtLeast(0)
        }

        /**
         * 쓰다가 실패했는데 여유가 바닥났으면 [kind]보다 공간 부족이 까닭
         * 그래야 사용자가 무엇을 하면 되는지 알 수 있음
         */
        fun failure(step: MigrationStep, kind: MigrationFailureKind): MigrationResult.Failed {
            val shortage = marginShortage()
            if (shortage > 0) return MigrationResult.Failed(step, MigrationFailureKind.NO_SPACE, shortage)
            return MigrationResult.Failed(step, kind)
        }

        fun legacyDbBytes(): Long = with(paths.legacy) { listOf(noteDb, noteDbWal, noteDbShm).sumOf(::sizeOf) }

        /** 원본을 복사하기에 모자란 바이트. 무엇을 쓰기 전에 봄 */
        fun snapshotShortage(): Long {
            val need = legacyDbBytes() + sizeOf(paths.legacy.prefXml) + sizeOf(paths.legacy.pref2Xml) + MARGIN_BYTES
            return need - freeBytes(paths.migrationDir.parent ?: paths.migrationDir)
        }

        fun spaceShortage(fragments: List<String>): Long {
            val bytes = fragments.distinct().sumOf { path ->
                PhotoPaths.candidates(path).map { sizeOf(it.toPath()) }.firstOrNull { it > 0 } ?: 0
            }
            val free = freeBytes(paths.mediaDir.parent ?: paths.mediaDir)
            return bytes + MARGIN_BYTES + cacheGuard(bytes) - free
        }

        fun deleteDatabase(path: Path) {
            fileSystem.delete(path, mustExist = false)
            deleteSidecars(path)
        }

        fun deleteSidecars(path: Path) {
            for (suffix in listOf("-journal", "-wal", "-shm", ".lck")) fileSystem.delete("$path$suffix".toPath(), mustExist = false)
        }

        fun sizeOf(path: Path): Long = fileSystem.metadataOrNull(path)?.size ?: 0

        /**
         * 옛 사진은 캐시에 있음
         * 공간이 빠듯해지면 OS가 복사 도중에도 캐시를 지움(docs/migration.md)
         * 복사한 뒤에도 그 선 위에 남을 때만 시작하고, 아니면 사용자가 공간을 비우고 다시 하게 멈춤
         */
        fun cacheGuard(photoBytes: Long): Long = if (photoBytes > 0) CACHE_GUARD_BYTES else 0
    }

    private companion object {
        const val CACHE_GUARD_BYTES = 1024L * 1024 * 1024

        /** 한 트랜잭션에 쓰는 줄 수(contracts/migration-flow.md Copying) */
        const val CHUNK = 200

        /** SQLite에 한 번에 넘기는 값 수 */
        const val SQL_ARGS = 500

        /**
         * 썸네일을 나란히 만드는 수
         * 큰 사진을 한꺼번에 풀어 메모리가 부족하지 않게 3으로 둠
         */
        const val THUMBNAIL_PARALLEL = 3

        /** 사진 한 장의 썸네일 자리 */
        const val THUMBNAIL_BYTES = 40L * 1024

        /** 여유 50MB */
        const val MARGIN_BYTES = 50L * 1024 * 1024
    }
}

private fun emptyReport(finishedAt: Instant) = MigrationReport(
    entriesTotal = 0,
    entriesMigrated = 0,
    entriesUnreadable = 0,
    photosFound = 0,
    photosMissing = 0,
    dateDiffers = 0,
    dateUnparsed = 0,
    thumbnailsFailed = 0,
    settingsMigrated = emptyList(),
    finishedAt = finishedAt,
    outcome = MigrationOutcome.DONE
)

private class CopiedRow(val mapped: MappedEntry, val photos: List<ImportedPhoto>)

private class Counts(
    var matched: Int = 0,
    var photosFound: Int = 0,
    var photosMissing: Int = 0,
    var dateDiffers: Int = 0,
    var dateUnparsed: Int = 0,
    var thumbnailsFailed: Int = 0,
    var written: Int = 0
) {
    /** 이번에 넣은 일기: 옛 번호 → 새 ID */
    private val entryIds = HashMap<Int, String>()

    /** [notes]의 옛 번호마다 이번에 넣은 일기 ID. 넣지 못했으면 null */
    fun added(notes: List<LegacyNote>): Map<Int, String?> = notes.associate { it.id.toInt() to entryIds[it.id.toInt()] }

    /** 새 DB에 들어간 일기만 계산 */
    fun add(row: CopiedRow) {
        written++
        row.mapped.entry.legacyId?.let { entryIds[it] = row.mapped.entry.id }
        if (row.mapped.dateUnparsed) dateUnparsed++
        if (row.mapped.dateDiffers) dateDiffers++
        for (photo in row.photos) if (photo.found) photosFound++ else photosMissing++
    }

    /** 검증에서 뺀 일기의 사진을 뺌 */
    fun remove(media: List<Media>) {
        for (m in media) if (m.status == MediaStatus.NORMAL) photosFound-- else photosMissing--
    }

    fun photoBroke() {
        photosFound--
        photosMissing++
    }

    /** 지난 결과에 이번에 더한 일기를 셈함. 온전하지 않은 사본이라 못 옮긴 일기가 더 있는지는 모름 */
    fun addTo(old: MigrationReport, added: Int) = old.copy(
        entriesMigrated = old.entriesMigrated + added,
        entriesUnreadable = (old.entriesUnreadable - added).coerceAtLeast(0),
        entriesTotal = maxOf(old.entriesTotal, old.entriesMigrated + added),
        photosFound = old.photosFound + photosFound,
        photosMissing = old.photosMissing + photosMissing,
        dateDiffers = old.dateDiffers + dateDiffers,
        dateUnparsed = old.dateUnparsed + dateUnparsed,
        thumbnailsFailed = old.thumbnailsFailed + thumbnailsFailed,
        outcome = MigrationOutcome.PARTIAL,
        unsure = true
    )

    fun toReport(migrated: Int, unreadable: Int, sure: Boolean, settings: List<MigratedSetting>, finishedAt: Instant) = MigrationReport(
        entriesTotal = migrated + unreadable,
        entriesMigrated = migrated,
        entriesUnreadable = unreadable,
        photosFound = photosFound,
        photosMissing = photosMissing,
        dateDiffers = dateDiffers,
        dateUnparsed = dateUnparsed,
        thumbnailsFailed = thumbnailsFailed,
        settingsMigrated = settings,
        finishedAt = finishedAt,
        outcome = if (unreadable > 0 || !sure) MigrationOutcome.PARTIAL else MigrationOutcome.DONE,
        unsure = !sure
    )
}

private class LegacyQueries(private val fileSystem: FileSystem, private val paths: MigrationPaths, private val io: CoroutineDispatcher) :
    MigrationQueries {
    private val store = MigrationStateStore(fileSystem, paths.migrationDir)
    private val photoRecords = PhotoRecordFile(fileSystem, paths)

    override suspend fun state(): MigrationState = withContext(io) { store.readState() }

    override suspend fun report(): MigrationReport? = withContext(io) { store.readReport() }

    /** 뜨다 만 사본은 보이지 않음. 열면 WAL이 합쳐져 원본과 같은지 확인하지 못함 */
    override suspend fun hasLegacyCopy(): Boolean = withContext(io) {
        fileSystem.exists(paths.snapshotDir / paths.legacy.noteDb.name) &&
            (fileSystem.exists(paths.snapshotDir / LegacySnapshotter.MANIFEST) || fileSystem.exists(paths.photosJson))
    }

    /** 원본이 있고 아직 끝나지 않았는가(관문이 이전 화면을 띄울지 정함) */
    override suspend fun needsMigration(): Boolean = withContext(io) {
        val state = store.readState()
        val step = state.step
        // DB를 바꾼 뒤 끊겼으면 원본이 없어도 마무리해야 결과와 사본이 남음
        step != MigrationStep.DONE && step != MigrationStep.PARTIAL && step != MigrationStep.DEFERRED &&
            (paths.legacy.exist(fileSystem) || (state.stoppedAtCommit && fileSystem.exists(paths.databasePath)))
    }

    /**
     * 시작했지만 다 끝나지 않은 이전은 옮겨 둔 사진 사본을 다시 씀
     * 다 끝났어도 읽지 못해 빠진 사본이 있으면 다시 볼 때까지 남김
     * 상태나 목록을 읽지 못하면 아직 쓸 사본일 수 있어 남김. 내용이 깨진 목록은 기다릴 사본을 알 수 없어 남기지 않음
     */
    override suspend fun keepsPhotoCopies(): Boolean = withContext(io) {
        when (store.readStateOrNull()?.step) {
            MigrationStep.NOT_STARTED -> false
            MigrationStep.DONE -> orElseOnFailure(true) { photoRecords.readUnlessBroken().any { it.rejectedSha256 != null } }
            else -> true
        }
    }
}

/** DB를 바꾸다 끊겼거나, 바꾼 DB를 확인하지 못하고 실패함 */
private val MigrationState.stoppedAtCommit: Boolean
    get() = step == MigrationStep.COMMITTING || (step == MigrationStep.FAILED && failure?.step == MigrationStep.COMMITTING)

private fun List<LegacyNote>.leftOutOf(arrived: MovedList): Int = count { it.id.toInt() !in arrived.settled }

/** 못 옮긴 일기([leftOut])를 빼고 모두 옮긴 것을 확인했는지 */
private fun List<LegacyNote>.allConfirmed(arrived: MovedList, leftOut: Int): Boolean =
    count { it.id.toInt() in arrived.confirmed } == size - leftOut

internal fun List<LegacyNote>.photos(): List<String> = flatMap { PhotoPaths.fragments(it.picture) }

private inline fun <T> migrationAttempt(block: () -> T): Result<T> =
    runCatching(block).onFailure { if (it is CancellationException) throw it }
