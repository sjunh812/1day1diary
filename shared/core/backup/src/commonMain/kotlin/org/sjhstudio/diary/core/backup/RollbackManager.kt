package org.sjhstudio.diary.core.backup

import androidx.room3.useReaderConnection
import androidx.room3.withWriteTransaction
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.Arrival
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.ENTRIES_FINGERPRINT
import org.sjhstudio.diary.core.database.MergeMarkEntity
import org.sjhstudio.diary.core.database.SyncBaseEntity
import org.sjhstudio.diary.core.database.nextTurn
import org.sjhstudio.diary.core.database.turnOf
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.FreeSpace

/**
 * 되돌릴 사본을 둘 자리가 없음
 * 바꾸기를 시작하지 않아 기기의 기록은 그대로
 */
class NoRoomForRollback : Exception("no room for the rollback copy")

/**
 * 바꾸기와 7일 되돌리기(contracts/merge-rules.md)
 * 바꾸기는 기기 일기를 비우는 유일한 길이라
 * 사본을 뜨고 열어서 확인한 뒤에만 비움
 * 7일이 지나기 전에는 사진 정리도 멈춤
 */
class RollbackManager(
    private val db: DiaryDatabase,
    private val applier: MergeApplier,
    private val store: BackupStore,
    private val freeSpace: FreeSpace,
    private val fileSystem: FileSystem,
    rootDir: Path,
    private val currentSettings: suspend () -> ManifestSettings,
    private val applySettings: suspend (ManifestSettings) -> Unit,
    /** 파일이나 폴더를 디스크까지 씀 */
    sync: (String) -> Unit,
    private val clock: Clock = Clock.System,
    /** 돌아온 지난 일기를 넣는 구간. 복원과 같은 입구라 배지를 조건 채운 날로 조용히 셈 */
    private val arriving: suspend (suspend () -> Unit) -> Unit = { it() }
) {
    private val dir = rootDir / "rollback"
    private val json = Json { ignoreUnknownKeys = true }

    // 바꾸기·되돌리기·정리는 같은 사본 폴더를 씀. 앱을 열 때의 정리가 만드는 중인 사본을 지우지 않게 하나씩
    private val copies = Mutex()

    private val layout = RollbackLayout(dir, sync)

    /** 다른 백업 설정이 바뀌어도 사본을 다시 열지 않게 되돌릴 시각만 봄 */
    val info: Flow<RollbackInfo?> =
        store.prefs.map { it.rollbackUntil }.distinctUntilChanged().map { until -> until?.takeIf { it > clock.now() }?.let { info(it) } }

    private suspend fun info(until: Instant): RollbackInfo? {
        val copy = layout.copyIn(layout.slot(until))
        if (!fileSystem.exists(copy)) return null
        return try {
            val versions = insertedVersions(layout.slot(until))
            val replacedAt = (until - KEEP_FOR).toEpochMilliseconds()
            RollbackInfo(
                until = until,
                entriesBefore = RollbackReader.countIn(copy, "SELECT COUNT(*) FROM entry WHERE deleted_at IS NULL"),
                entriesAfter = db.backupDao().visibleVersions().count {
                    if (versions == null) it.updatedAt > replacedAt else versions[it.id] != it.updatedAt
                }
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 사본이 깨졌으면 되돌릴 수 없으니 안내를 숨김
            // 화면 흐름을 죽이지 않음
            null
        }
    }

    /**
     * 사본을 새 자리에 만들고 확인한 뒤 한 트랜잭션으로 백업 내용으로 바꿈
     * 끝났든 도중에 실패했든 [settle]이 실제 일기에 맞는 사본만 남김
     */
    suspend fun replace(backup: List<MergeEntry>, source: String) = copies.withLock {
        val needed = db.bytes() * 2
        if (freeSpace.bytes() < needed) throw NoRoomForRollback()
        val until = clock.now() + KEEP_FOR
        val slot = layout.slot(until)
        val copy = layout.copyIn(slot)
        val start = ReplaceStart(earlier = settle()?.toEpochMilliseconds(), turn = db.turnOf(Arrival.REPLACE))
        try {
            fileSystem.createDirectories(slot)
            SnapshotWriter(db, fileSystem).copyInto(copy)
            check(RollbackReader.integrityOk(copy)) { "rollback copy is damaged" }
            val copied = RollbackReader.textIn(copy, ENTRIES_FINGERPRINT)
            fileSystem.write(layout.settingsIn(slot)) { writeUtf8(json.encodeToString(ManifestSettings.serializer(), currentSettings())) }
            val versions = backup.associate { it.entry.id to it.entry.updatedAt }
            fileSystem.write(layout.versionsIn(slot)) { writeUtf8(json.encodeToString(VERSIONS, versions)) }
            layout.writeStart(fileSystem, slot, start)
            layout.syncAll(fileSystem, slot)
            db.withWriteTransaction {
                // 사본을 뜬 뒤에 저장한 일기는 사본에 없음. 비우기 직전에 다시 견줘 다르면 멈춤
                check(db.backupDao().entriesFingerprint() == copied) { "rollback copy does not match" }
                val following = db.draftDao().followingTrash()
                clearAll()
                applier.apply(applier.plan(backup), source)
                db.draftDao().markAllEntriesChanged()
                db.draftDao().keepFollowing(following)
                db.nextTurn(Arrival.REPLACE)
                store.update { it.copy(rollbackUntil = until) }
            }
        } finally {
            withContext(NonCancellable) { quietly { settle() } }
        }
    }

    /** 곁일. 지우지 못한 사본은 앱을 열거나 다음에 바꿀 때 다시 지움 */
    private fun clearCopiesExcept(until: Instant?) {
        val keep = until?.let(layout::slot)
        quietly { fileSystem.listOrNull(dir).orEmpty().filter { it != keep }.forEach { fileSystem.deleteRecursively(it) } }
    }

    /**
     * 바꾸기 전으로 되돌림
     * 바꾼 뒤에 쓰거나 고친 일기도 함께 남김
     */
    suspend fun rollBack(): Boolean = copies.withLock {
        val until = settle() ?: return false
        val copy = layout.copyIn(layout.slot(until))
        if (!fileSystem.exists(copy)) return false
        check(RollbackReader.integrityOk(copy)) { "rollback copy is damaged" }
        val before = SnapshotReader.read(copy)
        val bases = RollbackReader.readBases(copy)
        val marks = RollbackReader.readMarks(copy)
        // 파일 내용을 견주는 일이라 쓰기 전에 마침
        val photos = before.flatMap { it.media }.map(applier::received)
        val dao = db.backupDao()
        val used = before.mapNotNullTo(HashSet()) { it.entry.legacyId }
        // 바꾼 뒤에 합쳐 온 일기는 시각도 기준값도 바꾸기가 넣은 일기와 같아 보임. 적어 둔 ID로 구분
        val versions = insertedVersions(layout.slot(until)).orEmpty()
        // 2.8.1까지의 사본에도 적어, 되돌린 뒤 안내를 거두지 못해도 다시 되돌리지 않음
        if (layout.startOf(fileSystem, layout.slot(until)) == null) {
            layout.writeStart(fileSystem, layout.slot(until), ReplaceStart(Arrival.REPLACE.before(db.turnOf(Arrival.REPLACE))))
        }
        layout.syncAll(fileSystem, layout.slot(until))
        arriving {
            // 남길 일기 고르기부터 같은 쓰기 안에서(사이에 들어온 일기 유실 방지)
            db.withWriteTransaction {
                val media = dao.allMedia().groupBy { it.entryId }
                // 자동 백업이 기준값을 갱신해도 바꿀 때 적은 수정 시각은 그대로
                val newer =
                    dao.allEntries().filter {
                        versions[it.id] != it.updatedAt
                    }.map { entry ->
                        val legacyId = entry.legacyId?.takeUnless { it in used }
                        MergeEntry(entry.copy(legacyId = legacyId), media[entry.id].orEmpty())
                    }
                val currentMarks = dao.allMarks()
                val following = db.draftDao().followingTrash()
                clearAll()
                db.entryDao().insertAll(before.map { it.entry })
                db.mediaDao().insertAll(photos)
                dao.setBase(bases)
                dao.mark(marks)
                // 되돌리기에서는 어느 쪽 시계가 앞서든 바꾸기 전 글과 뒤에 고친 글을 모두 보존
                val originals = before.associateBy { it.entry.id }
                val actions = newer.map { item ->
                    val original = originals[item.entry.id]
                    item to when {
                        original == null -> MergeAction.ADD
                        MergeRules.sameContent(original, item) -> MergeAction.KEEP
                        else -> MergeAction.KEEP_BOTH
                    }
                }
                applier.apply(MergePlan(actions, originals), SOURCE_ROLLBACK)
                dao.mark(marksToKeep(currentMarks, actions, originals.keys))
                db.draftDao().markAllEntriesChanged()
                db.draftDao().keepFollowing(following)
                db.nextTurn(Arrival.REPLACE)
            }
            // 일기는 이미 돌아옴. 설정 쓰기와 사본 정리는 곁일이라 실패해도 되돌리기는 성공
            quietly {
                val saved = fileSystem.read(layout.settingsIn(layout.slot(until))) { readUtf8() }
                applySettings(json.decodeFromString(ManifestSettings.serializer(), saved))
            }
        }
        quietly { finish() }
        return true
    }

    /**
     * 바꾼 뒤에 합치며 생긴 "둘 다 남김" 표시. 그 일기와 함께 남김
     * 되돌리면서 둘로 나눈 일기는 방금 붙인 새 표시를 둠
     */
    private fun marksToKeep(
        marks: List<MergeMarkEntity>,
        actions: List<Pair<MergeEntry, MergeAction>>,
        before: Set<String>
    ): List<MergeMarkEntity> {
        val newer = actions.mapTo(HashSet()) { (item, _) -> item.entry.id }
        val split = actions.filter { (_, action) -> action == MergeAction.KEEP_BOTH }.mapTo(HashSet()) { (item, _) -> item.entry.id }
        return marks.filter {
            it.entryId !in split && (it.entryId in newer || (it.pairEntryId in newer && it.entryId in before))
        }
    }

    /**
     * 앱을 열 때 호출
     * 7일이 지났으면 사본 삭제. 되돌리기가 끝났는데 지우지 못한 사본도 이때 지움
     * 이번에 기한이 지났으면 true. 어느 사본이 맞는지 알 수 없으면 다음에 앱을 열 때 다시 봄
     */
    suspend fun expire(): Boolean = copies.withLock {
        val until = orElseOnFailure(null) { settle() }
        val expired = until != null && clock.now() >= until
        if (expired) finish()
        expired
    }

    /**
     * 되돌릴 시각을 실제 일기에 맞춤. 시각은 설정에 있어, 도중에 앱이 꺼지거나 적지 못하면 일기와 어긋남
     * 돌려주는 것은 지금 되돌릴 수 있는 시각
     */
    private suspend fun settle(): Instant? {
        val until = store.readOrThrow().rollbackUntil
        val pointed = until?.let { usable(it) }
        if (pointed != until) store.update { it.copy(rollbackUntil = pointed) }
        clearCopiesExcept(pointed)
        return pointed
    }

    /**
     * 차례는 바꾸기와 되돌리기가 일기와 한 트랜잭션으로 하나씩 올림
     * 2.8.1까지의 사본에는 [ReplaceStart]가 없어 끝난 바꾸기로 봄. 내용이 깨진 것도 같음
     * 읽지 못하면 던져 어느 사본도 지우지 않음
     */
    private suspend fun usable(until: Instant): Instant? {
        val start = layout.startOf(fileSystem, layout.slot(until)) ?: return until
        return when (db.turnOf(Arrival.REPLACE)) {
            // 바꾸지 못하고 끊김. 앞선 바꾸기를 되돌릴 수 있음
            start.turn -> start.earlier?.let(Instant::fromEpochMilliseconds)

            Arrival.REPLACE.after(start.turn) -> until

            // 이미 되돌림
            else -> null
        }
    }

    /** 되돌리기 안내부터 거두고, 사본 지우기는 곁일. 남은 사본은 앱을 열 때 [expire]가 지움 */
    private suspend fun finish() {
        store.update { it.copy(rollbackUntil = null) }
        quietly { fileSystem.deleteRecursively(dir) }
    }

    private suspend fun clearAll() {
        val dao = db.backupDao()
        dao.clearMedia()
        dao.clearEntries()
        dao.clearBases()
        dao.clearMarks()
    }

    /** 수정 시각을 남기지 않은 이전 사본은 수정 여부를 가릴 수 없어 모두 보존 */
    private fun insertedVersions(slot: Path): Map<String, Long>? {
        val versions = layout.versionsIn(slot)
        if (!fileSystem.exists(versions)) return null
        // 손상된 목록으로 바꾸기 이후의 일기를 지우지 않도록 모두 보존
        return orElseOnFailure(emptyMap()) { json.decodeFromString(VERSIONS, fileSystem.read(versions) { readUtf8() }) }
    }

    private companion object {
        val KEEP_FOR = 7.days
        const val SOURCE_ROLLBACK = "rollback"
        val VERSIONS = MapSerializer(String.serializer(), Long.serializer())
    }
}

/** 바꾸기를 시작할 때의 [turn]과, 그때 되돌릴 수 있던 앞선 바꾸기의 시각 */
@Serializable
private data class ReplaceStart(val turn: Int, val earlier: Long? = null)

/** 사본을 뜨는 데 드는 크기 */
private suspend fun DiaryDatabase.bytes(): Long = useReaderConnection { transactor ->
    val pages = transactor.usePrepared("PRAGMA page_count") { statement ->
        statement.step()
        statement.getLong(0)
    }
    val size = transactor.usePrepared("PRAGMA page_size") { statement ->
        statement.step()
        statement.getLong(0)
    }
    pages * size
}

private class RollbackLayout(private val dir: Path, private val sync: (String) -> Unit) {
    /**
     * 사본은 `rollback/<되돌릴 수 있는 마지막 시각>/`에 둠
     * 저장해 둔 그 시각이 지금 쓸 사본을 가리킴
     */
    fun slot(until: Instant) = dir / until.toEpochMilliseconds().toString()

    fun copyIn(slot: Path) = slot / "diary.db"

    fun settingsIn(slot: Path) = slot / "settings.json"

    fun versionsIn(slot: Path) = slot / "versions.json"

    /** 2.8.1까지의 사본에 없거나 내용이 깨졌으면 null. 읽지 못하면 던짐 */
    fun startOf(fileSystem: FileSystem, slot: Path): ReplaceStart? {
        val saved = slot / START
        return if (fileSystem.exists(saved)) decoded(fileSystem.read(saved) { readUtf8() }) else null
    }

    fun writeStart(fileSystem: FileSystem, slot: Path, start: ReplaceStart) {
        fileSystem.write(slot / START) { writeUtf8(Json.encodeToString(ReplaceStart.serializer(), start)) }
    }

    /**
     * 일기를 비우기 전에 부름. 비우고 나면 하나뿐인 사본
     * 쓰고 닫기만 하면 기기가 갑자기 꺼졌을 때 빈 파일로 남을 수 있어 폴더까지 디스크에 씀
     */
    fun syncAll(fileSystem: FileSystem, slot: Path) {
        (fileSystem.list(slot) + slot + dir).forEach { sync(it.toString()) }
    }

    private fun decoded(text: String): ReplaceStart? = try {
        Json.decodeFromString(ReplaceStart.serializer(), text)
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        const val START = "start.json"
    }
}

private object RollbackReader {
    private const val SOURCE = 3
    private const val CREATED_AT = 4
    private const val READ_ONLY = 0x00000001
    fun textIn(copy: Path, sql: String): String = connection(copy) {
        it.prepare(sql).use { statement ->
            statement.step()
            statement.getText(0)
        }
    }

    fun countIn(copy: Path, sql: String): Int = connection(copy) {
        it.prepare(sql).use { statement ->
            statement.step()
            statement.getInt(0)
        }
    }

    fun integrityOk(copy: Path): Boolean = connection(copy) {
        it.prepare("PRAGMA integrity_check").use { statement -> statement.step() && statement.getText(0) == "ok" }
    }

    fun readBases(copy: Path): List<SyncBaseEntity> = connection(copy) {
        it.prepare("SELECT entry_id, base_updated_at FROM sync_base").use { statement ->
            buildList { while (statement.step()) add(SyncBaseEntity(statement.getText(0), statement.getLong(1))) }
        }
    }

    fun readMarks(copy: Path): List<MergeMarkEntity> = connection(copy) {
        it.prepare("SELECT entry_id, kind, pair_entry_id, source, created_at FROM merge_mark").use { statement ->
            buildList {
                while (statement.step()) {
                    val pair = if (statement.isNull(2)) null else statement.getText(2)
                    add(
                        MergeMarkEntity(
                            statement.getText(0),
                            statement.getText(1),
                            pair,
                            statement.getText(SOURCE),
                            statement.getLong(CREATED_AT)
                        )
                    )
                }
            }
        }
    }

    private fun <T> connection(copy: Path, block: (SQLiteConnection) -> T): T {
        val connection = BundledSQLiteDriver().open(copy.toString(), READ_ONLY)
        return try {
            block(connection)
        } finally {
            connection.close()
        }
    }
}
