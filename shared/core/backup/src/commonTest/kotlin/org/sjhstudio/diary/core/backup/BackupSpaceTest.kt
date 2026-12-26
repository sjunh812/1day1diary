package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.testing.FakeBackupNotifier
import org.sjhstudio.diary.core.testing.FakeDrive

/** 드라이브 공간이 부족할 때 백업 화면이 지금 남은 글과 사진에 맞는 양을 말하는지 */
class BackupSpaceTest {
    private val fs = FileSystem.SYSTEM
    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "space-${Random.nextLong()}"
    private val drive = FakeDrive(fs)
    private val phone = TestPhone(root.also(fs::createDirectories), drive, connected = true)
    private val controller =
        BackupController(
            phone.store,
            lazy { phone.db },
            lazy { phone.runner() },
            phone.auth,
            phone.scheduler,
            FakeBackupNotifier(),
            CoroutineScope(Dispatchers.Unconfined),
            phone.clock
        )

    @AfterTest
    fun close() {
        phone.close()
        fs.deleteRecursively(root)
    }

    /** 최근 일기 "new"와 옛 일기 "old"에 사진이 한 장씩 */
    private suspend fun twoPhotos(new: String, old: String) {
        phone.write("new", date = "2026-11-02")
        phone.write("old", date = "2026-11-01")
        phone.photo("new", 0, new)
        phone.photo("old", 0, old)
    }

    private suspend fun status() = controller.status.first()

    @Test
    fun deleting_the_photos_that_did_not_fit_ends_the_shortage() = runTest {
        twoPhotos("큰 사진".repeat(300_000), "더 큰 사진".repeat(300_000))
        drive.limit = 2L * 1024 * 1024
        phone.runner().run()
        val before = status()
        assertEquals(BackupFailure.NO_SPACE, before.lastFailure)
        assertEquals(2, before.photosNotBackedUp)

        phone.db.mediaDao().deleteForEntry("new")
        val one = status()
        assertEquals(1, one.photosNotBackedUp)
        assertTrue(one.bytesShort in 1..<before.bytesShort, "삭제한 사진의 용량은 뺌")

        phone.db.mediaDao().deleteForEntry("old")
        val none = status()
        assertNull(none.lastFailure)
        assertEquals(0, none.bytesShort)
    }

    /** 2.8.0까지는 남은 공간을 적지 않음. 업데이트했다고 다음에 올린다고 말하지 않음 */
    @Test
    fun a_shortage_recorded_by_the_previous_app_is_kept() = runTest {
        phone.write("diary")
        phone.photo("diary", 0, "사진")
        phone.store.update { it.copy(lastFailure = BackupFailure.NO_SPACE, bytesShort = 500, photosNotBackedUp = 1) }

        val status = status()

        assertEquals(BackupFailure.NO_SPACE, status.lastFailure)
        assertTrue(status.bytesShort > 0)
    }

    /** 가득 찬 드라이브를 처음 연결하면 폴더 안내 파일부터 들어가지 않음 */
    @Test
    fun a_full_drive_says_how_much_the_text_needs_from_the_first_backup() = runTest {
        phone.write("diary")
        drive.limit = 0

        assertEquals(BackupOutcome.Failed(BackupFailure.NO_SPACE), phone.runner().run())

        assertTrue(status().bytesShort > BackupRunner.MANIFEST_RESERVE)
    }

    @Test
    fun a_drive_filled_before_the_text_goes_up_says_how_much_it_needs() = runTest {
        phone.write("diary")
        drive.onUpload = { file: NewFile ->
            if (file.props[DriveLayout.KEY_KIND] == DriveLayout.KIND_SNAPSHOT) drive.limit = drive.usage()
        }

        assertEquals(BackupOutcome.Failed(BackupFailure.NO_SPACE), phone.runner().run())

        assertTrue(status().bytesShort > BackupRunner.MANIFEST_RESERVE)
    }

    /** 글까지 못 올린 뒤 바뀐 것이 없어 건너뛰어도, 그 앞 백업 때의 넉넉한 공간으로 되돌아가지 않음 */
    @Test
    fun a_drive_that_filled_up_later_stays_full_after_a_skipped_backup() = runTest {
        phone.network.isUnmetered = false
        phone.write("diary")
        phone.photo("diary", 0, "사진")
        drive.limit = 100L * 1024 * 1024
        phone.runner().run()
        assertNull(status().lastFailure)

        drive.limit = drive.usage()
        phone.network.isUnmetered = true
        assertEquals(BackupOutcome.Failed(BackupFailure.NO_SPACE), phone.runner().runIfChanged())
        phone.network.isUnmetered = false
        assertEquals(BackupOutcome.Unchanged, phone.runner().runIfChanged())

        val status = status()
        assertEquals(BackupFailure.NO_SPACE, status.lastFailure)
        assertEquals(1, status.photosNotBackedUp)
        assertTrue(status.bytesShort > 0)
    }

    /** 끊은 계정의 늦은 실패가 다음에 연결한 계정의 공간 부족으로 보이지 않음 */
    @Test
    fun a_shortage_arriving_after_disconnecting_is_not_recorded() = runTest {
        phone.write("diary")
        phone.photo("diary", 0, "사진")
        drive.onUpload = {
            controller.disconnect()
            drive.limit = drive.usage()
        }

        assertEquals(BackupOutcome.Failed(BackupFailure.NO_SPACE), phone.runner().run())

        phone.store.current().run {
            assertNull(accountKey)
            assertNull(lastFailure)
            assertNull(failingSince)
            assertNull(photoRoom)
        }
    }

    /** 바뀐 것이 없는지 드라이브에 묻는 사이 연결을 끊으면, 지운 기록을 다시 적지 않음 */
    @Test
    fun nothing_is_recorded_when_disconnected_after_finding_no_room_for_photos() = disconnectWhileChecking(wifi = true)

    @Test
    fun nothing_is_recorded_when_disconnected_while_photos_cannot_go_up() = disconnectWhileChecking(wifi = false)

    private fun disconnectWhileChecking(wifi: Boolean) = runTest {
        twoPhotos("작은 사진".repeat(1_000), "큰 사진".repeat(300_000))
        phone.network.isUnmetered = wifi
        if (wifi) drive.limit = 2L * 1024 * 1024
        assertTrue(assertIs<BackupOutcome.Done>(phone.runner().run()).photosLeft > 0)
        phone.clock.advance(1.days)
        // 마지막 백업이 드라이브에 있는지 이름으로 찾는 때
        drive.onList = { query -> if (query.name?.endsWith(".json") == true) controller.disconnect() }

        assertEquals(BackupOutcome.Unchanged, phone.runner().runIfChanged())

        phone.store.current().run {
            assertNull(accountKey)
            assertNull(lastFailure)
            assertNull(photoRoom)
            assertNull(lastAttemptAt)
            assertFalse(photosWaitingForWifi)
            assertEquals(0 to 0L, photosNotBackedUp to bytesShort)
        }
    }

    /** 드라이브를 기다리는 사이 계정을 바꿨으면 앞 계정의 실패를 새 계정에 적지 않음 */
    @Test
    fun a_failure_is_not_recorded_on_the_account_connected_meanwhile() = runTest {
        phone.write("a", date = "2026-11-02")
        drive.onList = {
            phone.store.update { it.copy(accountKey = "sub-2") }
            throw DriveException(BackupFailure.DRIVE_ERROR)
        }

        assertEquals(BackupOutcome.Failed(BackupFailure.DRIVE_ERROR), phone.runner().run())

        phone.store.current().run {
            assertEquals("sub-2", accountKey)
            assertNull(lastFailure)
            assertNull(alertAt)
        }
    }

    /** 깨진 사진이 최근 일기에 있어도 들어갈 수 있는 사진은 다음 백업에 올라감 */
    @Test
    fun a_broken_photo_does_not_hold_the_space_of_a_good_one() = runTest {
        twoPhotos("깨질 사진".repeat(100_000), "좋은 사진".repeat(100_000))
        val broken = TestPhone.hashOf("깨질 사진".repeat(100_000))
        fs.write(phone.media / "$broken.jpg") { writeUtf8("다른 내용") }
        drive.limit = 3L * 1024 * 1024
        assertEquals(1, assertIs<BackupOutcome.Done>(phone.runner().run()).photosLeft)
        status().run {
            assertNull(lastFailure)
            assertEquals(1 to 0, photosNotBackedUp to photosWithoutRoom)
        }
        phone.clock.advance(1.days)

        assertEquals(1, assertIs<BackupOutcome.Done>(phone.runner().runIfChanged()).photosUploaded)
    }
}
