package org.sjhstudio.diary.core.backup

import androidx.room3.useReaderConnection
import androidx.room3.withWriteTransaction
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.ENTRIES_FINGERPRINT
import org.sjhstudio.diary.core.database.MergeMarkEntity
import org.sjhstudio.diary.core.database.SyncBaseEntity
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
    private val clock: Clock = Clock.System,
    /** 돌아온 지난 일기를 넣는 구간. 복원과 같은 입구라 배지를 조건 채운 날로 조용히 셈 */
    private val arriving: suspend (suspend () -> Unit) -> Unit = { it() }
) {
    private val dir = rootDir / "rollback"
    private val json = Json { ignoreUnknownKeys = true }

    // 바꾸기·되돌리기·정리는 같은 사본 폴더를 씀. 앱을 열 때의 정리가 만드는 중인 사본을 지우지 않게 하나씩
    private val copies = Mutex()

    private val layout = RollbackLayout(dir)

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
     * 끝나기 전에는 앞선 사본을 지우지 않음
     * 실패해도 앞선 바꾸기는 되돌릴 수 있고, 일기 사본도 남기지 않음
     */
    suspend fun replace(backup: List<MergeEntry>, source: String) = copies.withLock {
        val needed = databaseBytes() * 2
        if (freeSpace.bytes() < needed) throw NoRoomForRollback()
        val until = clock.now() + KEEP_FOR
        val slot = layout.slot(until)
        val copy = layout.copyIn(slot)
        val before = store.readOrThrow().rollbackUntil
        var replaced = false
        try {
            fileSystem.createDirectories(slot)
            SnapshotWriter(db, fileSystem).copyInto(copy)
            check(RollbackReader.integrityOk(copy)) { "rollback copy is damaged" }
            val copied = RollbackReader.textIn(copy, ENTRIES_FINGERPRINT)
            fileSystem.write(layout.settingsIn(slot)) { writeUtf8(json.encodeToString(ManifestSettings.serializer(), currentSettings())) }
            val versions = backup.associate { it.entry.id to it.entry.updatedAt }
            fileSystem.write(layout.versionsIn(slot)) { writeUtf8(json.encodeToString(VERSIONS, versions)) }
            db.withWriteTransaction {
                // 사본을 뜬 뒤에 저장한 일기는 사본에 없음. 비우기 직전에 다시 견줘 다르면 멈춤
                check(db.backupDao().entriesFingerprint() == copied) { "rollback copy does not match" }
                clearAll()
                applier.apply(applier.plan(backup), source)
                db.draftDao().markAllEntriesChanged()
                store.update { it.copy(rollbackUntil = until) }
            }
            replaced = true
        } finally {
            if (!replaced) {
                // 되돌릴 시각은 트랜잭션 안에서 먼저 적힘. 커밋이 실패했으면 앞선 바꾸기의 시각으로 돌려 그 사본을 계속 가리키게 함
                // 사본 지우기보다 먼저. 지우기가 실패해도 시각은 돌아감
                quietly { store.update { it.copy(rollbackUntil = before) } }
                fileSystem.deleteRecursively(slot)
            }
        }
        clearOlderCopies(slot)
    }

    /**
     * 바꾸기는 이미 끝남
     * 지우지 못한 사본은 7일 뒤에 함께 지워짐
     */
    private fun clearOlderCopies(keep: Path) {
        try {
            fileSystem.list(dir).filter { it != keep }.forEach { fileSystem.deleteRecursively(it) }
        } catch (_: IOException) {
            return
        }
    }

    /**
     * 바꾸기 전으로 되돌림
     * 바꾼 뒤에 쓰거나 고친 일기도 함께 남김
     */
    suspend fun rollBack(): Boolean = copies.withLock {
        val until = store.readOrThrow().rollbackUntil ?: return false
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
     * 이번에 기한이 지났으면 true
     */
    suspend fun expire(): Boolean = copies.withLock {
        val until = store.readOrThrow().rollbackUntil
        val expired = until != null && clock.now() >= until
        if (expired) finish()
        if (until == null) quietly { fileSystem.deleteRecursively(dir) }
        expired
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

    private suspend fun databaseBytes(): Long = db.useReaderConnection { transactor ->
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

private class RollbackLayout(private val dir: Path) {
    /**
     * 사본은 `rollback/<되돌릴 수 있는 마지막 시각>/`에 둠
     * 저장해 둔 그 시각이 지금 쓸 사본을 가리킴
     */
    fun slot(until: Instant) = dir / until.toEpochMilliseconds().toString()

    fun copyIn(slot: Path) = slot / "diary.db"

    fun settingsIn(slot: Path) = slot / "settings.json"

    fun versionsIn(slot: Path) = slot / "versions.json"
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
