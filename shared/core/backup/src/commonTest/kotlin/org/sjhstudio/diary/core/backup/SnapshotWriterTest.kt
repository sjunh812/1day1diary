package org.sjhstudio.diary.core.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.database.BackupMediaEntity
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.SyncBaseEntity
import org.sjhstudio.diary.core.database.configured

class SnapshotWriterTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var db: DiaryDatabase

    @BeforeTest
    fun open() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "snapshot-${Random.nextLong()}"
        fs.createDirectories(dir)
        db = Room.databaseBuilder<DiaryDatabase>((dir / "diary.db").toString()).configured().build()
    }

    @AfterTest
    fun close() {
        db.close()
        fs.deleteRecursively(dir)
    }

    private fun entry(id: String, deletedAt: Long? = null, mood: String? = null) = EntryEntity(
        id = id,
        date = "2026-10-31",
        time = "21:40",
        bodyHtml = "<p>$id</p>",
        plainText = id,
        mood = mood,
        weather = null,
        placeName = null,
        isFavorite = false,
        createdAt = 1,
        updatedAt = 1,
        deletedAt = deletedAt,
        legacyId = null,
        legacyCreateDate = null,
        legacyLocation = null
    )

    private fun media(id: String, entry: String, order: Int, status: String) = MediaEntity(
        id, entry, order, status,
        if (status ==
            "missing"
        ) {
            null
        } else {
            "$id.jpg"
        },
        if (status == "missing") null else id, null, null, null, null, 1
    )

    private suspend fun seed() {
        db.entryDao().insertAll(listOf(entry("a"), entry("b"), entry("c", deletedAt = 5)))
        db.mediaDao().insertAll(listOf(media("m1", "a", 0, "normal"), media("m2", "a", 1, "missing"), media("m3", "b", 0, "pending")))
        db.backupDao().confirm(listOf(BackupMediaEntity("acc", "m1", "f", 1, 1)))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 1)))
    }

    private fun count(path: Path, table: String): Int {
        val connection = BundledSQLiteDriver().open(path.toString())
        try {
            return connection.prepare("SELECT COUNT(*) FROM $table").use {
                it.step()
                it.getInt(0)
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun device_tables_are_empty_and_rows_stay() = runTest {
        seed()

        val snapshot = SnapshotWriter(db, fs).write(dir / "outgoing" / "a.db")

        for (table in SnapshotWriter.DEVICE_TABLES) assertEquals(0, count(snapshot.path, table), table)
        assertEquals(3, count(snapshot.path, "entry"))
        assertEquals(3, count(snapshot.path, "media"))
        assertEquals(2, snapshot.entries)
        assertEquals(1, snapshot.entriesInTrash)
        assertEquals(1, snapshot.mediaMissing)
        assertEquals(1, snapshot.mediaPending)
    }

    @Test
    fun hashes_match_the_file_and_original_is_untouched() = runTest {
        seed()

        val snapshot = SnapshotWriter(db, fs).write(dir / "b.db")

        assertEquals(fs.hashes(snapshot.path), snapshot.hashes)
        assertEquals(1, db.backupDao().confirmed("acc").size)
    }

    @Test
    fun later_writes_are_not_in_the_snapshot() = runTest {
        seed()

        val snapshot = SnapshotWriter(db, fs).write(dir / "c.db")
        db.entryDao().insertAll(listOf(entry("d")))

        assertEquals(3, count(snapshot.path, "entry"))
    }

    /** 옛 앱이 새 기분을 "기분 없음"으로 지우지 않게 형식 번호를 고르는 값 */
    @Test
    fun counts_entries_with_new_moods_in_the_copy() = runTest {
        db.entryDao().insertAll(listOf(entry("a", mood = "good"), entry("b"), entry("c", mood = "sad")))
        assertEquals(0, SnapshotWriter(db, fs).write(dir / "old.db").newMoods)

        db.entryDao().insertAll(listOf(entry("d", mood = "excited"), entry("e", deletedAt = 5, mood = "annoyed")))
        assertEquals(2, SnapshotWriter(db, fs).write(dir / "new.db").newMoods)
    }

    private suspend fun baseAfterWriting(meanwhile: suspend () -> Unit): Long? {
        db.entryDao().insertAll(listOf(entry("a").copy(updatedAt = 100)))
        val snapshot = SnapshotWriter(db, fs).write(dir / "snapshot.db")
        meanwhile()
        db.rememberBases(snapshot.path)
        return db.backupDao().bases().singleOrNull()?.baseUpdatedAt
    }

    /** 파일을 만드는 사이 더 앞선 백업으로 바꿈. 새 글을 본 것으로 적으면 그 파일을 합칠 때 빠짐 */
    @Test
    fun an_entry_replaced_with_an_older_one_keeps_the_restored_base() = runTest {
        val base = baseAfterWriting {
            db.backupDao().updateEntry(entry("a").copy(updatedAt = 50))
            db.backupDao().setBase(listOf(SyncBaseEntity("a", 50)))
        }

        assertEquals(50, base)
    }

    /** 파일을 만드는 사이 새 글을 합침. 기준값이 뒤로 가면 같은 글이 다음 합치기에서 둘로 남음 */
    @Test
    fun an_entry_merged_meanwhile_keeps_the_newer_base() = runTest {
        val base = baseAfterWriting {
            db.backupDao().updateEntry(entry("a").copy(updatedAt = 150))
            db.backupDao().setBase(listOf(SyncBaseEntity("a", 150)))
        }

        assertEquals(150, base)
    }

    @Test
    fun an_entry_edited_meanwhile_remembers_what_was_written() = runTest {
        val base = baseAfterWriting { db.backupDao().updateEntry(entry("a").copy(updatedAt = 150)) }

        assertEquals(100, base)
    }

    /** 시계를 뒤로 돌린 기기는 앞선 기준값이 지금 글보다 늦음 */
    @Test
    fun a_base_later_than_the_entry_is_corrected() = runTest {
        db.entryDao().insertAll(listOf(entry("a").copy(updatedAt = 80)))
        db.backupDao().setBase(listOf(SyncBaseEntity("a", 100)))

        db.rememberBases(SnapshotWriter(db, fs).write(dir / "snapshot.db").path)

        assertEquals(80, db.backupDao().bases().single().baseUpdatedAt)
    }
}
