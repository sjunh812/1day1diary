package org.sjhstudio.diary.core.backup

import androidx.room3.withWriteTransaction
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.datetime.TimeZone
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.openZip
import okio.use
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.LegacyEntryRow
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.MergeMarkEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.listAll
import org.sjhstudio.diary.core.migration.LegacyDbReader
import org.sjhstudio.diary.core.migration.LegacyEntryMapper
import org.sjhstudio.diary.core.migration.LegacyMatches
import org.sjhstudio.diary.core.migration.LegacyNote
import org.sjhstudio.diary.core.migration.LegacyPhotoMerge
import org.sjhstudio.diary.core.migration.PhotoPaths
import org.sjhstudio.diary.core.migration.legacyRow
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.currentDate

/**
 * 레거시 경로의 사진을 `media/`로 옮김
 * 찾지 못하면 null
 * iOS에서는 늘 null
 */
fun interface LegacyPhotoCopier {
    fun copy(entryId: String, sortOrder: Int, fragment: String): MediaEntity?
}

/**
 * 더할 일기 하나
 * [sameTimeAs]는 같은 날 같은 시각에 글이 다른 기기 일기
 */
data class LegacyItem(val entry: EntryEntity, val photos: List<String>, val sameTimeAs: String?)

/** [unreadable]은 파일이 깨져 읽지 못한 줄 수(추정) */
data class LegacyPlan(
    val items: List<LegacyItem>,
    val unchanged: Int,
    val unreadable: Int = 0,
    val matches: List<LegacyItem> = emptyList()
) {
    val preview: RestorePreview
        get() = RestorePreview(
            entriesAdded = items.size,
            entriesUpdated = 0,
            entriesKeptBoth = items.count { it.sameTimeAs != null },
            entriesUnchanged = unchanged,
            photosToDownload = 0,
            bytesToDownload = 0,
            photosNotInBackup = items.sumOf { it.photos.size } + matches.sumOf { it.photos.size },
            settingsChange = false,
            deviceBytesFree = Long.MAX_VALUE,
            entriesUnreadable = unreadable
        )
}

/**
 * 1.7.x가 드라이브에 올린 `note.db`를 찾아 합침(contracts/merge-rules.md "이전 버전 백업")
 * 다른 기기의 파일이면 같은 번호가 다른 일기라 `legacy_id`로는 견주지 않음
 */
@OptIn(ExperimentalUuidApi::class)
class LegacyBackupImporter(
    private val db: DiaryDatabase,
    private val drive: DriveApi,
    private val copier: LegacyPhotoCopier,
    private val fileSystem: FileSystem,
    private val workDir: Path,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val newId: () -> String = { Uuid.random().toString() }
) {
    /** 옛 설정에 남은 파일을 먼저 보고, 이름으로도 찾아 최근 것을 위로 둠 */
    suspend fun find(knownFileId: String?): List<DriveFile> {
        val known =
            knownFileId?.let {
                try {
                    drive.get(it)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            }
        val named = drive.listAll(DriveQuery(name = FILE_NAME))
        return (listOfNotNull(known) + named).distinctBy { it.id }.sortedByDescending { it.createdAt }
    }

    suspend fun prepare(file: DriveFile): LegacyPlan {
        val path = localPath()
        drive.download(file.id, path)
        return prepared(path)
    }

    /** 고쳐 돌려받은 `note.db`나 그것이 든 zip을 사용자가 고른 경우 */
    suspend fun prepareFile(file: Path, zipped: Boolean): LegacyPlan {
        val path = localPath()
        fileSystem.delete(path, mustExist = false)
        if (zipped) {
            val archive = fileSystem.openZip(file)
            archive.source("/".toPath() / BundleExporter.LEGACY_DB).use { source -> fileSystem.write(path) { writeAll(source) } }
        } else {
            fileSystem.copy(file, path)
        }
        return prepared(path)
    }

    private fun localPath(): Path {
        val incoming = workDir / INCOMING
        fileSystem.createDirectories(incoming)
        return incoming / LOCAL_NAME
    }

    private suspend fun prepared(path: Path): LegacyPlan {
        try {
            val (notes, unreadable) = read(path)
            return plan(notes).copy(unreadable = unreadable)
        } finally {
            for (suffix in listOf("", "-wal", "-shm")) fileSystem.delete(workDir / INCOMING / "$LOCAL_NAME$suffix", mustExist = false)
        }
    }

    /** 읽힌 줄과 읽지 못한 줄 수 */
    private fun read(path: Path): Pair<List<LegacyNote>, Int> = try {
        LegacyDbReader.open(path.toString()).use { reader ->
            // 일부가 깨져도 읽히는 만큼 살림
            // 일기 표가 없으면 다른 파일
            if (!reader.hasNoteTable) throw RestoreMismatch()
            val notes = ArrayList<LegacyNote>()
            notes to reader.readAll { notes += it }.unreadable
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: RestoreMismatch) {
        throw error
    } catch (_: Exception) {
        throw RestoreMismatch()
    }

    private suspend fun plan(notes: List<LegacyNote>): LegacyPlan {
        val local = db.entryDao().legacyRows()
        val zone = timeZone()
        val mapper = LegacyEntryMapper(currentDate(clock, zone), zone, newId)
        val seen = LegacyMatches(local)
        val inFile = LegacyMatches(emptyList())
        val usedLegacyIds = local.mapNotNullTo(HashSet()) { it.legacyId }
        val items = ArrayList<LegacyItem>()
        val matches = ArrayList<LegacyItem>()
        var unchanged = 0
        // 초가 다른 두 편이 시각 없는 한 줄과 먼저 합쳐지지 않도록 원래 시각이 있는 줄부터 대조
        for (note in notes.sortedBy { it.createDate == null }) {
            val mapped = mapper.map(note).entry.asEntity()
            val photos = PhotoPaths.fragments(note.picture)
            val existing = seen.match(mapped)
            if (existing != null || inFile.find(mapped) != null) {
                unchanged++
                if (photos.isNotEmpty() || (existing != null && existing.legacyCreateDate == null)) {
                    matches += LegacyItem(mapped, photos, null)
                }
                continue
            }
            inFile.add(mapped.legacyRow())
            val legacyId = mapped.legacyId?.takeIf { usedLegacyIds.add(it) }
            items += LegacyItem(mapped.copy(legacyId = legacyId), photos, seen.sameTime(mapped))
        }
        return LegacyPlan(items, unchanged, matches = matches)
    }

    /**
     * 사진을 먼저 옮기고 일기 DB에는 한 번에 넣음
     * [arriving]은 DB에 넣는 짧은 순간만 감쌈. 사진 복사가 길어도 배지 세기를 막지 않게
     */
    suspend fun apply(plan: LegacyPlan, arriving: suspend (suspend () -> Unit) -> Unit = { it() }): RestoreResult {
        val now = clock.now().toEpochMilliseconds()
        val rows =
            (plan.items + plan.matches).associate { item ->
                item.entry.id to item.photos.mapIndexed { order, fragment ->
                    copier.copy(item.entry.id, order, fragment)
                        ?: missing(item, order, fragment, now)
                }
            }
        var added = emptyList<LegacyItem>()
        val kept = mutableListOf<MediaEntity>()
        val updated = mutableSetOf<String>()
        arriving {
            added =
                db.withWriteTransaction {
                    // 미리보기 뒤에 같은 일기가 다른 길로 들어왔을 수 있어 넣기 직전에 다시 가름
                    val local = db.entryDao().legacyRows()
                    val seen = LegacyMatches(local)
                    plan.matches.forEach { seen.match(it.entry) }
                    val (matched, incoming) = plan.items.partition { seen.match(it.entry) != null }
                    seen.saveOriginals(db.entryDao())
                    val items = stillNew(incoming, local, seen)
                    val marks =
                        items.flatMap { item ->
                            item.sameTimeAs?.let { other ->
                                listOf(
                                    MergeMarkEntity(item.entry.id, KIND, other, SOURCE, now),
                                    MergeMarkEntity(other, KIND, item.entry.id, SOURCE, now)
                                )
                            }.orEmpty()
                        }
                    db.entryDao().insertAll(items.map { it.entry })
                    kept += items.flatMap { rows.getValue(it.entry.id) }
                    db.mediaDao().insertAll(kept)
                    db.backupDao().mark(marks)
                    val photos = LegacyPhotoMerge(db, now, fileSystem, workDir)
                    val inserted = LegacyMatches(items.map { it.entry.legacyRow() })
                    for (item in matched + plan.matches) {
                        val old = seen.find(item.entry)
                        val id = old?.id ?: inserted.find(item.entry)?.id ?: continue
                        val merged = photos.merge(id, rows.getValue(item.entry.id))
                        if (old != null && merged.isNotEmpty()) updated += id
                        kept += merged
                    }
                    items
                }
        }
        val copied = kept.count { it.status == MediaStatus.NORMAL.id }
        return RestoreResult(
            entriesAdded = added.size,
            entriesUpdated = updated.size,
            entriesKeptBoth = added.count { it.sameTimeAs != null },
            photosRestored = copied,
            photosMissing = kept.size - copied,
            photosPending = 0,
            fromLegacy = true
        )
    }

    /** 지금 기기에 없는 것만 남김. 옛 번호가 그사이 쓰였으면 번호를 비움 */
    private fun stillNew(items: List<LegacyItem>, local: List<LegacyEntryRow>, seen: LegacyMatches): List<LegacyItem> {
        val usedLegacyIds = local.mapNotNullTo(HashSet()) { it.legacyId }
        return items
            .map { item ->
                val legacyId = item.entry.legacyId?.takeIf { usedLegacyIds.add(it) }
                item.copy(entry = item.entry.copy(legacyId = legacyId), sameTimeAs = seen.sameTime(item.entry))
            }
    }

    private fun missing(item: LegacyItem, order: Int, fragment: String, now: Long) =
        MediaEntity(newId(), item.entry.id, order, MediaStatus.MISSING.id, null, null, null, null, null, fragment, now)

    private companion object {
        const val FILE_NAME = "note.db"
        const val INCOMING = "incoming"
        const val LOCAL_NAME = "legacy-note.db"
        const val KIND = "legacy_same_time"
        const val SOURCE = "legacy_drive"
    }
}
