package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.testing.DriveFault
import org.sjhstudio.diary.core.testing.FakeBackupNotifier
import org.sjhstudio.diary.core.testing.FakeDrive

/** "사진은 Wi-Fi에 연결되면 올려요"라고 말한 사진이 정말 저절로 올라가는지 */
class WifiPhotosTest {
    private val fs = FileSystem.SYSTEM
    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "wifi-${Random.nextLong()}"
    private val phone = TestPhone(root.also(fs::createDirectories), FakeDrive(fs), connected = true)
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val controller =
        BackupController(
            phone.store,
            lazy { phone.db },
            lazy { phone.runner() },
            phone.auth,
            phone.scheduler,
            FakeBackupNotifier(),
            scope,
            phone.clock
        )

    @AfterTest
    fun close() {
        phone.close()
        fs.deleteRecursively(root)
    }

    /** 모바일 데이터만 되는 기기에 사진 한 장이 든 일기 */
    private suspend fun onMobileData(auto: Boolean = true) {
        phone.store.update { it.copy(autoEnabled = auto) }
        phone.network.isUnmetered = false
        phone.write("e1")
        phone.photo("e1", 0, "사진")
    }

    /** 기록을 남긴 뒤 Wi-Fi를 부탁하는 일까지 끝나야 다음 줄과 섞이지 않음 */
    private suspend fun backUpNow() {
        controller.backUpNow()
        scope.coroutineContext.job.children.forEach { it.join() }
    }

    private suspend fun waiting() = phone.store.current().run { photosWaitingForWifi && photosNotBackedUp == 1 }

    @Test
    fun an_automatic_backup_asks_for_wifi() = runTest {
        onMobileData()

        assertIs<BackupOutcome.Done>(controller.runAutomatic())

        assertEquals(1, phone.scheduler.wifiPhotos)
    }

    @Test
    fun a_backup_the_user_started_asks_for_wifi_too() = runTest {
        onMobileData()

        backUpNow()

        assertEquals(1, phone.scheduler.wifiPhotos)
    }

    /** 바뀐 것이 없어 올리지 않은 날에도 기다리는 사진은 남아 있음 */
    @Test
    fun an_unchanged_day_keeps_asking_for_wifi() = runTest {
        onMobileData()
        controller.runAutomatic()

        assertEquals(BackupOutcome.Unchanged, controller.runAutomatic())

        assertEquals(2, phone.scheduler.wifiPhotos)
    }

    /** 시스템 예약이 없는 iOS는 앱을 열 때 이음 */
    @Test
    fun opening_the_app_on_wifi_sends_the_waiting_photos() = runTest {
        onMobileData()
        controller.runAutomatic()
        phone.clock.advance(1.hours)
        phone.network.isUnmetered = true

        controller.backUpIfDue()

        until { phone.store.current().photosNotBackedUp == 0 }
    }

    @Test
    fun opening_the_app_on_mobile_data_waits_for_the_day() = runTest {
        onMobileData()
        controller.runAutomatic()
        val last = phone.store.current().lastAttemptAt
        phone.clock.advance(1.hours)

        controller.runIfDue()

        assertEquals(last, phone.store.current().lastAttemptAt)
    }

    /** 올릴 수 없다고 이미 판단한 사진은 Wi-Fi에 연결돼도 올라가지 않음 */
    @Test
    fun a_damaged_photo_alone_does_not_ask_for_wifi() = runTest {
        onMobileData()
        phone.network.isUnmetered = true
        fs.list(phone.media).forEach { fs.write(it) { writeUtf8("깨진 내용") } }
        assertIs<BackupOutcome.Done>(controller.runAutomatic())
        assertEquals(1, phone.store.current().unusablePhotos.size)
        phone.network.isUnmetered = false
        phone.write("e2")

        assertIs<BackupOutcome.Done>(controller.runAutomatic())

        assertFalse(phone.store.current().photosWaitingForWifi)
        assertEquals(0, phone.scheduler.wifiPhotos)
    }

    /** Wi-Fi에서도 실패한 사진을 Wi-Fi 기다림으로 두면 돌아올 때마다 처음부터 다시 올림 */
    @Test
    fun photos_that_failed_on_wifi_wait_for_the_next_try() = runTest {
        onMobileData()
        controller.runAutomatic()
        phone.clock.advance(5.minutes)
        phone.network.isUnmetered = true
        phone.drive.faults += DriveFault.NO_SPACE
        assertFalse(controller.runIfDue(), "Wi-Fi에 처음 연결된 때는 바로 올려 봄")
        val calls = phone.drive.calls

        controller.runIfDue()
        assertEquals(calls, phone.drive.calls)

        phone.clock.advance(1.hours)
        controller.runIfDue()
        assertEquals(0, phone.store.current().photosNotBackedUp)
    }

    /**
     * 드라이브에 들어가는 사진이 있으면 Wi-Fi를 기다림
     * 남은 사진이 모두 안 들어가면 Wi-Fi에 연결돼도 못 올라감. 모바일 데이터로 새 글만 백업해도 공간 부족으로 알림
     */
    @Test
    fun only_photos_the_drive_can_hold_wait_for_wifi() = runTest {
        onMobileData()
        phone.photo("e1", 1, "큰 사진".repeat(1_000_000))
        phone.drive.limit = 3L * 1024 * 1024

        val done = assertIs<BackupOutcome.Done>(controller.runAutomatic())
        assertTrue(phone.store.current().photosWaitingForWifi, "작은 사진은 들어감")
        assertNull(phone.store.current().lastFailure)
        assertEquals(1, done.photosWithoutRoom, "큰 사진은 Wi-Fi에서도 못 올라감")

        phone.network.isUnmetered = true
        assertEquals(0, assertIs<BackupOutcome.Done>(controller.runAutomatic()).photosWithoutRoom, "공간 부족으로 알림")
        assertEquals(1, phone.store.current().photosNotBackedUp)
        phone.network.isUnmetered = false
        assertEquals(BackupOutcome.Unchanged, controller.runAutomatic())
        assertDriveFull("바뀐 것이 없는 날")

        phone.write("e2")
        assertIs<BackupOutcome.Done>(controller.runAutomatic())
        assertDriveFull("새 글을 올린 날")
    }

    /** 마지막 백업 뒤에 사진을 삭제하거나 넣어도 안내는 지금 남은 사진으로 말함 */
    @Test
    fun the_status_follows_photos_deleted_after_the_backup() = runTest {
        onMobileData()
        phone.photo("e1", 1, "큰 사진".repeat(1_000_000))
        phone.drive.limit = 3L * 1024 * 1024
        controller.runAutomatic()
        controller.status.first().run {
            assertTrue(photosHeldForWifi)
            assertEquals(2 to 1, photosNotBackedUp to photosWithoutRoom)
        }

        phone.write("e2")
        phone.photo("e2", 0, "새 사진")
        deletePhoto("e1", order = 1)
        controller.status.first().run {
            assertTrue(photosHeldForWifi, "남은 두 장은 Wi-Fi에 연결되면 올라감")
            assertEquals(2 to 0, photosNotBackedUp to photosWithoutRoom)
        }
    }

    /** 들어갈 사진을 모두 삭제하면 남은 사진은 다음 백업에서도 올라가지 않음 */
    @Test
    fun photos_that_cannot_fit_are_told_as_no_space() = runTest {
        onMobileData()
        phone.photo("e1", 1, "큰 사진".repeat(1_000_000))
        phone.drive.limit = 3L * 1024 * 1024
        controller.runAutomatic()

        deletePhoto("e1", order = 0)

        controller.status.first().run {
            assertFalse(photosHeldForWifi)
            assertEquals(BackupFailure.NO_SPACE, lastFailure)
            assertTrue(bytesShort > 0)
        }
    }

    /** 모바일 데이터를 허용해도 드라이브에 들어가지 않는 사진은 다음 백업이 올리지 못함 */
    @Test
    fun allowing_mobile_data_does_not_promise_photos_without_room() = runTest {
        onMobileData()
        phone.photo("e1", 1, "큰 사진".repeat(1_000_000))
        phone.drive.limit = 3L * 1024 * 1024
        controller.runAutomatic()

        controller.setPhotosOnCellular(true)

        controller.status.first().run {
            assertFalse(photosHeldForWifi)
            assertEquals(2 to 1, photosNotBackedUp to photosWithoutRoom)
        }
    }

    /** 깨진 사진을 삭제하면 더는 말하지 않고, 남은 사진 수에서도 빼지 않음 */
    @Test
    fun a_deleted_unusable_photo_is_forgotten() = runTest {
        onMobileData()
        phone.network.isUnmetered = true
        fs.list(phone.media).forEach { fs.write(it) { writeUtf8("깨진 내용") } }
        controller.runAutomatic()
        assertEquals(1, controller.status.first().photosUnusable)

        deletePhoto("e1", order = 0)
        phone.write("e2")
        phone.photo("e2", 0, "새 사진")

        controller.status.first().run { assertEquals(1 to 0, photosNotBackedUp to photosUnusable) }
    }

    private suspend fun deletePhoto(entryId: String, order: Int) {
        val left = phone.db.mediaDao().forEntry(entryId).filter { it.sortOrder != order }
        phone.db.mediaDao().deleteForEntry(entryId)
        phone.db.mediaDao().insertAll(left)
    }

    private suspend fun assertDriveFull(day: String) = phone.store.current().run {
        assertFalse(photosWaitingForWifi, day)
        assertEquals(BackupFailure.NO_SPACE, lastFailure, day)
        assertTrue(bytesShort > 0, day)
    }

    /** 자동 백업을 끈 사람의 사진은 저절로 올리지 않음 */
    @Test
    fun photos_do_not_go_up_by_themselves_when_auto_is_off() = runTest {
        onMobileData(auto = false)
        backUpNow()
        assertTrue(waiting())
        phone.network.isUnmetered = true

        controller.runIfDue()

        assertEquals(0, phone.scheduler.wifiPhotos)
        assertEquals(1, phone.store.current().photosNotBackedUp)
    }

    @Test
    fun turning_auto_back_on_asks_for_wifi_again() = runTest {
        onMobileData(auto = false)
        backUpNow()
        assertTrue(waiting())

        controller.setAuto(true)

        assertEquals(1, phone.scheduler.wifiPhotos)
    }
}
