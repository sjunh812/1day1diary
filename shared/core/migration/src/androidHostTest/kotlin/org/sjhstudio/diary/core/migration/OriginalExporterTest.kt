package org.sjhstudio.diary.core.migration

import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Source
import org.sjhstudio.diary.core.platform.SaveTarget

abstract class OriginalExportFixture {
    protected var opened = false

    protected var complete = false

    protected fun export(dir: TempDir, files: FileSystem = dir.fs): Map<String, String> {
        val out = Buffer()
        val target = SaveTarget({ out.also { opened = true } }, { true }, {})
        complete = runBlocking { OriginalExporter(files, paths(dir)).write(target, "readme") }
        val entries = LinkedHashMap<String, String>()
        ZipInputStream(out.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entries[it.name] = zip.readBytes().decodeToString() }
        }
        return entries
    }
}

class OriginalPhotoExportTest : OriginalExportFixture() {
    @Test
    fun aPhotoDeletedAfterTheMoveIsNotReportedAsUnreadable() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            PhotoRecordFile(dir.fs, paths(dir)).write(listOf(PhotoRecord("/old/a.jpg", sha256 = "a", size = 1)))
            assertEquals("사본", export(dir)["legacy-snapshot/note.db"])
            assertTrue(complete)
        }
    }

    @Test
    fun anEmptyPhotoIsReportedAndLeftOut() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("files/media/a.jpg", "")
            PhotoRecordFile(dir.fs, paths(dir)).write(listOf(PhotoRecord("/old/a.jpg", sha256 = "a", size = 1)))
            assertFalse("media/a.jpg" in export(dir))
            assertFalse(complete)
        }
    }

    @Test
    fun onlyMovedPhotosArePacked() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("files/media/a.jpg", "옮긴 사진")
            dir.write("files/media/b.jpg", "새로 붙인 사진")
            PhotoRecordFile(dir.fs, paths(dir)).write(listOf(PhotoRecord("/old/a.jpg", sha256 = "a", size = 1)))

            val entries = export(dir)

            assertEquals("옮긴 사진", entries["media/a.jpg"])
            assertFalse("media/b.jpg" in entries)
            assertTrue(complete)
        }
    }

    /** 어느 것이 옮긴 사진인지 모르면 모두 담음. 목록 때문에 일기까지 못 꺼내면 안 됨 */
    @Test
    fun aBrokenPhotoListPacksEveryPhoto() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("files/media/a.jpg", "사진")
            dir.write("files/legacy-snapshot/photos.json", "{")

            val entries = export(dir)

            assertEquals("사본", entries["legacy-snapshot/note.db"])
            assertEquals("사진", entries["media/a.jpg"])
            assertTrue(complete)
        }
    }

    @Test
    fun anUnreadablePhotoIsLeftOutAndTold() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("files/media/a.jpg", "사진")
            dir.write("files/media/b.jpg", "읽을 수 없는 사진")
            dir.write("files/legacy-snapshot/photos.json", "{")

            val entries = export(dir, dir.without("media/b.jpg"))

            assertEquals("사본", entries["legacy-snapshot/note.db"])
            assertEquals("사진", entries["media/a.jpg"])
            assertFalse("media/b.jpg" in entries)
            assertFalse(complete)
        }
    }
}

// 원본 내보내기. 사본이 없어도 빈 묶음을 내보냈다고 하면 안 됨
class OriginalExporterTest : OriginalExportFixture() {
    private val pref = "<map>\n    <string name=\"password\">1234</string>\n    <int name=\"font_key\" value=\"1\" />\n</map>\n"

    /** 사본을 만들기 전에 실패한 기기는 원본을 읽기만 해서 담음 */
    @Test
    fun noCopyPacksTheOriginalsReadOnly() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "db")
            dir.write("databases/note.db-wal", "wal")
            dir.write("shared_prefs/pref2.xml", "<map />")
            val prefPath = dir.write("shared_prefs/pref.xml", pref)

            val entries = export(dir)

            assertEquals("db", entries["legacy-snapshot/note.db"])
            assertEquals("wal", entries["legacy-snapshot/note.db-wal"])
            assertEquals("<map />", entries["legacy-snapshot/pref2.xml"])
            // 묶음에는 비밀번호가 없고 원본은 그대로
            assertFalse(checkNotNull(entries["legacy-snapshot/pref.xml"]).contains("1234"))
            assertEquals(pref, dir.fs.read(prefPath) { readUtf8() })
            assertEquals("db", dir.fs.read(dir.root / "databases" / "note.db") { readUtf8() })
        }
    }

    @Test
    fun aCopyWinsOverTheOriginal() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "원본")
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("shared_prefs/pref2.xml", "<map />")

            val entries = export(dir)

            assertEquals("사본", entries["legacy-snapshot/note.db"])
            // 사본에 없는 파일은 원본에서 채움
            assertTrue("legacy-snapshot/pref2.xml" in entries)
        }
    }

    /** 담을 것이 없으면 실패. 안내문 하나만 든 묶음을 내보냈다고 하지 않음 */
    @Test
    fun nothingToPackFails() {
        TempDir().use { dir ->
            assertFailsWith<IllegalStateException> { export(dir) }
            assertFalse(opened)
        }
    }

    @Test
    fun anEmptyCopyCannotReplaceTheOriginal() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "")
            assertFailsWith<IllegalStateException> { export(dir) }
            assertFalse(opened)

            dir.write("databases/note.db", "원본")
            assertEquals("원본", export(dir)["legacy-snapshot/note.db"])
            assertTrue(complete)
        }
    }

    /** 자리를 연 뒤에 실패하면 쓰다 만 묶음이 남으므로 열기 전에 실패해야 함 */
    @Test
    fun theOriginalFillsInForAnUnreadableCopyOrItFailsBeforeOpening() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("shared_prefs/pref2.xml", "<map />")
            val broken = dir.without("legacy-snapshot/note.db")

            assertFailsWith<IllegalStateException> { export(dir, broken) }
            assertFalse(opened)

            dir.write("databases/note.db", "원본")
            assertEquals("원본", export(dir, broken)["legacy-snapshot/note.db"])
            assertTrue(complete)
        }
    }

    /** 하나뿐인 백업 파일을 골랐거나 공간이 모자라면 그 자리를 건드리지 않음 */
    @Test
    fun anOccupiedOrFullPlaceFailsBeforeOpening() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "db")
            val occupied = SaveTarget({ error("열지 않음") }, { false }, {})
            val full = SaveTarget({ error("열지 않음") }, { true }, {}, { 1 })

            for (target in listOf(occupied, full)) {
                assertFailsWith<IOException> { runBlocking { OriginalExporter(dir.fs, paths(dir)).write(target, "readme") } }
                assertFalse(target.opened)
            }

            assertTrue(occupied.occupied)
            assertTrue(full.noRoom)
        }
    }

    @Test
    fun anUnreadablePhotoListIsLeftOutAndEveryPhotoIsPacked() {
        TempDir().use { dir ->
            dir.write("files/legacy-snapshot/note.db", "사본")
            dir.write("files/legacy-snapshot/photos.json", "[]")
            dir.write("files/media/a.jpg", "사진")

            val entries = export(dir, dir.without("photos.json"))

            assertEquals("사본", entries["legacy-snapshot/note.db"])
            assertEquals("사진", entries["media/a.jpg"])
            assertFalse("legacy-snapshot/photos.json" in entries)
            assertFalse(complete)
        }
    }

    @Test
    fun aBrokenPasswordElementInAnOlderSnapshotIsNotExported() {
        TempDir().use { dir ->
            val path = "files/legacy-snapshot/pref.xml"
            val broken = """<map><string name="password">1234</map>"""
            dir.write(path, broken)

            assertEquals("<map />", export(dir)["legacy-snapshot/pref.xml"])
            assertEquals(broken, dir.fs.read(dir.root / path) { readUtf8() })
        }
    }
}

/** [path]만 읽을 수 없는 기기 */
private fun TempDir.without(path: String) = object : ForwardingFileSystem(fs) {
    override fun source(file: Path): Source = if (file.toString().endsWith(path)) throw IOException("읽을 수 없음") else super.source(file)
}

private fun paths(dir: TempDir) = MigrationPaths(
    legacy =
        LegacyFiles(
            noteDb = dir.root / "databases" / "note.db",
            prefXml = dir.root / "shared_prefs" / "pref.xml",
            pref2Xml = dir.root / "shared_prefs" / "pref2.xml"
        ),
    snapshotDir = dir.root / "files" / "legacy-snapshot",
    migrationDir = dir.root / "files" / "migration",
    mediaDir = dir.root / "files" / "media",
    databasePath = dir.root / "databases" / "diary.db"
)
