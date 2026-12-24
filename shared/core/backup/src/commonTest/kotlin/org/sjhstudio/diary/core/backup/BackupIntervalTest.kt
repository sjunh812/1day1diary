package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import org.sjhstudio.diary.core.testing.DriveFault
import org.sjhstudio.diary.core.testing.FakeBackupNotifier
import org.sjhstudio.diary.core.testing.FakeDrive

/** 앱으로 돌아올 때마다 부르는 자동 백업이 너무 잦지도, 멈춘 채 남지도 않는지 */
class BackupIntervalTest {
    private val fs = FileSystem.SYSTEM
    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "interval-${Random.nextLong()}"
    private val phone = TestPhone(root.also(fs::createDirectories), FakeDrive(fs), connected = true)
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

    private fun withAutoBackup(check: suspend TestScope.() -> Unit) = runTest {
        phone.store.update { it.copy(autoEnabled = true) }
        check()
    }

    private suspend fun callsWhileReturning(): Int {
        val before = phone.drive.calls
        controller.runIfDue()
        return phone.drive.calls - before
    }

    /** 드라이브가 차면 스냅샷까지 만든 뒤 실패함. 돌아올 때마다 되풀이하면 배터리와 데이터를 씀 */
    @Test
    fun a_failed_backup_rests_before_the_next_try() = withAutoBackup {
        phone.write("e1")
        phone.drive.faults += DriveFault.NO_SPACE
        assertFalse(controller.runIfDue())

        phone.clock.advance(10.minutes)
        assertEquals(0, callsWhileReturning())

        phone.clock.advance(50.minutes)
        assertTrue(callsWhileReturning() > 0)
        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
    }

    /** 며칠 쓰지 않은 사람도 돌아올 때마다 드라이브를 보지 않음 */
    @Test
    fun an_unchanged_check_rests_too() = withAutoBackup {
        phone.write("e1")
        assertTrue(controller.runIfDue())
        phone.clock.advance(3.days)
        assertTrue(callsWhileReturning() > 0)

        phone.clock.advance(10.minutes)
        assertEquals(0, callsWhileReturning())

        phone.write("e2")
        phone.clock.advance(1.hours)
        controller.runIfDue()
        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
    }

    /** 복원과 겹쳐 시작도 못 한 백업은 해 본 것이 아님 */
    @Test
    fun a_backup_that_could_not_start_does_not_rest() = withAutoBackup {
        phone.write("e1")
        assertTrue(phone.gate.tryEnter())
        assertFalse(controller.runIfDue(), "iOS가 끝난 작업으로 보지 않게")
        phone.gate.leave()

        phone.clock.advance(1.minutes)
        controller.runIfDue()

        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
    }

    /** iOS는 뒤로 간 앱의 시간이 다 되면 백업을 멈춤. "다시 열면 이어서 올려요"라고 했으니 쉬지 않고 이음 */
    @Test
    fun a_backup_stopped_midway_continues_at_the_next_open() = withAutoBackup {
        phone.write("e1")
        val uploading = CompletableDeferred<Unit>()
        phone.drive.onUpload = {
            uploading.complete(Unit)
            awaitCancellation()
        }
        val stopped = launch { controller.runIfDue() }
        uploading.await()
        stopped.cancelAndJoin()
        phone.drive.onUpload = null

        phone.clock.advance(1.minutes)
        controller.runIfDue()

        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
    }

    /** 앞당겼던 기기 시각을 되돌리면 지난 기록이 앞날이 됨. 그날까지 자동 백업이 멈추면 안 됨 */
    @Test
    fun a_clock_set_back_does_not_stop_backups() = withAutoBackup {
        phone.write("e1")
        val today = phone.clock.now()
        phone.clock.setWallClock(today + 300.days)
        assertTrue(controller.runIfDue())
        phone.clock.setWallClock(today)
        phone.write("e2")

        controller.runIfDue()

        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
    }
}
