package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.testing.FakeDrive

/** 복원할 백업 목록. 받아 둔 목록 파일을 다시 쓰는지 봄 */
class RestoreCatalogTest {
    private val fs = FileSystem.SYSTEM
    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "catalog-${Random.nextLong()}"
    private lateinit var drive: FakeDrive
    private lateinit var counting: CountingDrive
    private lateinit var old: TestPhone
    private lateinit var new: TestPhone

    @BeforeTest
    fun setUp() {
        drive = FakeDrive(fs)
        counting = CountingDrive(drive)
        old = TestPhone(root / "a", drive)
        new = TestPhone(root / "b", drive)
    }

    @AfterTest
    fun tearDown() {
        old.close()
        new.close()
        fs.deleteRecursively(root)
    }

    private suspend fun backUp() {
        old.write("one")
        old.write("two")
        assertIs<BackupOutcome.Done>(old.runner().run())
    }

    /** 앱을 다시 열어도 받아 둔 목록 파일은 다시 받지 않음. 백업이 늘어도 목록이 느려지지 않음 */
    @Test
    fun the_list_is_not_downloaded_again_after_reopening() = runTest {
        backUp()

        val first = new.catalog(counting).list()
        val afterFirst = counting.downloads
        val second = new.catalog(counting).list()

        assertEquals(1, afterFirst)
        assertEquals(afterFirst, counting.downloads)
        assertEquals(first.map { it.entry }, second.map { it.entry })
    }

    /** 드라이브에 묻지 않고 지난번 목록을 냄. 끊긴 상태에서도 나옴 */
    @Test
    fun the_saved_list_needs_no_drive() = runTest {
        backUp()
        val first = new.catalog(counting).list()
        val requests = counting.requests

        val saved = new.catalog(counting).saved()

        assertEquals(first.map { it.entry.snapshotName }, saved.map { it.snapshotName })
        assertEquals(first.map { it.entry.entryCount }, saved.map { it.entryCount })
        assertEquals(requests, counting.requests)
    }

    /** 백업 찾기와 복원 목록이 겹쳐도 같은 파일을 두 번 받지 않고 둘 다 목록을 얻음 */
    @Test
    fun two_lists_at_once_download_each_file_once() = runTest {
        backUp()
        val slow = object : DriveApi by counting {
            override suspend fun download(fileId: String, to: Path): Long {
                delay(20)
                return counting.download(fileId, to)
            }
        }
        val catalog = new.catalog(slow)

        val lists = List(2) { async { catalog.list() } }.awaitAll()

        assertEquals(listOf(1, 1), lists.map { it.size })
        assertEquals(1, counting.downloads)
    }

    /** 복원 목록이 받던 파일을 그사이 끝난 백업이 옮기거나 지우지 않음 */
    @Test
    fun a_backup_and_the_list_can_receive_the_same_file_at_once() = runTest {
        backUp()
        new.write("three")
        // 드라이브에 사진이 있어야 백업의 사진 정리가 목록 파일을 읽음
        new.photo("three", 0, "사진")
        val listReceived = CompletableDeferred<Unit>()
        val backupDone = CompletableDeferred<Unit>()
        var backupReceived = false
        val forList = object : DriveApi by counting {
            override suspend fun download(fileId: String, to: Path): Long = counting.download(fileId, to).also {
                listReceived.complete(Unit)
                backupDone.await()
            }
        }
        val forBackup = object : DriveApi by counting {
            override suspend fun download(fileId: String, to: Path): Long {
                listReceived.await()
                backupReceived = true
                return counting.download(fileId, to)
            }
        }

        val list = async { new.catalog(forList).list() }
        listReceived.await()
        assertIs<BackupOutcome.Done>(new.runner(forBackup).run())
        backupDone.complete(Unit)

        assertEquals(listOf(2), list.await().map { it.entry.entryCount })
        assertTrue(backupReceived)
    }

    @Test
    fun a_damaged_saved_list_is_downloaded_again() = runTest {
        backUp()
        val list = new.catalog(counting).list()
        val kept = fs.list(new.work / "manifests").single()
        fs.write(kept) { writeUtf8("깨진 파일") }

        val again = new.catalog(counting).list()

        assertEquals(2, counting.downloads)
        assertEquals(list.map { it.entry }, again.map { it.entry })
    }
}
