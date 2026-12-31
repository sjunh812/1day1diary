package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.ConnectFrom
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY
import org.sjhstudio.diary.core.model.RESTORE_FROM_FILE
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.platform.ConnectResult
import org.sjhstudio.diary.core.testing.DriveFault
import org.sjhstudio.diary.core.testing.FakeBackupNotifier
import org.sjhstudio.diary.core.testing.FakeDrive

/** 백업과 복원이 끝날 때 한 번씩, 고정 표의 값으로만 보내는지. [TestPhone]은 표 밖 값에 바로 실패함 */
class BackupTelemetryTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var drive: FakeDrive
    private lateinit var old: TestPhone
    private lateinit var new: TestPhone
    private lateinit var scope: CoroutineScope

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "backup-telemetry-${Random.nextLong()}"
        drive = FakeDrive(fs)
        old = TestPhone(dir / "old", drive, connected = true)
        new = TestPhone(dir / "new", drive, connected = true)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @AfterTest
    fun tearDown() {
        scope.cancel()
        old.close()
        new.close()
        fs.deleteRecursively(dir)
    }

    private fun TestPhone.sentOnly(event: String): List<Map<String, String>> = sent.events.filter { it.first == event }.map { it.second }

    private fun TestPhone.backup() = BackupController(
        store,
        lazy { db },
        lazy { runner() },
        auth,
        scheduler,
        FakeBackupNotifier(),
        CoroutineScope(Dispatchers.Unconfined),
        clock,
        gate = gate,
        events = events
    )

    /** 앞 기기의 백업을 새 기기에서 확인 화면까지 엶 */
    private suspend fun previewed(): RestoreController {
        old.write("one")
        old.photo("one", 0, "사진")
        old.runner().run()
        return new.controller(scope).also {
            val listed = requireNotNull(it.backups().entriesOrNull).single()
            assertIs<RestorePreparation.Ready>(it.prepare(listed.snapshotName))
        }
    }

    @Test
    fun a_finished_backup_sends_only_ranges() = runTest {
        old.write("one")
        old.photo("one", 0, "사진")

        old.runner().run()

        val expected = mapOf("trigger" to "manual", "result" to "ok", "photos_uploaded" to "1-9", "duration_bucket" to "<10s")
        assertEquals(listOf("backup_run" to expected), old.sent.events)
    }

    @Test
    fun photos_held_for_wifi_make_a_partial_backup() = runTest {
        old.network.isUnmetered = false
        old.write("one")
        old.photo("one", 0, "사진")

        old.runner().run()

        val run = old.sentOnly("backup_run").single()
        assertEquals("partial_photos", run["result"])
        assertEquals("0", run["photos_uploaded"])
    }

    /** 파일이 없어진 사진은 화면에서도 백업에서 빠졌다고 알림 */
    @Test
    fun a_lost_photo_makes_a_partial_backup() = runTest {
        old.write("one")
        val hash = old.photo("one", 0, "사진")
        old.fs.delete(old.media / "$hash.jpg")

        old.runner().run()

        assertEquals("partial_photos", old.sentOnly("backup_run").single()["result"])
    }

    @Test
    fun a_failed_backup_sends_the_kind() = runTest {
        old.write("one")
        drive.faults += DriveFault.NO_SPACE

        old.runner().run()

        val run = old.sentOnly("backup_run").single()
        assertEquals("failed", run["result"])
        assertEquals("NO_SPACE", run["failure"])
    }

    /** 바뀐 것이 없거나 일기가 없거나 복원과 겹친 것은 백업한 횟수가 아님 */
    @Test
    fun a_run_that_uploads_nothing_is_not_sent() = runTest {
        assertEquals(BackupOutcome.Empty, old.runner().run())
        old.write("one")
        old.gate.enter()
        assertEquals(BackupOutcome.Busy, old.runner().run())
        old.gate.leave()
        old.runner().run()
        old.sent.events.clear()

        assertEquals(BackupOutcome.Unchanged, old.runner().runIfChanged())

        assertTrue(old.sent.events.isEmpty())
    }

    @Test
    fun the_trigger_tells_the_system_from_opening_the_app() = runTest {
        old.store.update { it.copy(autoEnabled = true) }
        old.write("one")
        old.backup().runIfDue()

        old.write("two")
        old.clock.advance(2.days)
        old.backup().backUpIfDue()
        until { old.sentOnly("backup_run").size == 2 }

        assertEquals(listOf("auto", "app_open"), old.sentOnly("backup_run").map { it["trigger"] })
    }

    @Test
    fun connecting_sends_the_place_and_the_end() = runTest {
        old.auth.connectResult = ConnectResult.Cancelled
        old.backup().connect(from = ConnectFrom.NUDGE)
        old.auth.connectResult = ConnectResult.Failed(BackupFailure.OFFLINE)
        old.backup().connect()
        old.auth.connectResult = null
        old.backup().changeAccount()

        assertEquals(
            listOf(
                mapOf("result" to "cancel", "from" to "nudge"),
                mapOf("result" to "error", "from" to "settings"),
                mapOf("result" to "ok", "from" to "settings")
            ),
            old.sentOnly("backup_connect")
        )
    }

    @Test
    fun a_merged_backup_is_sent_after_its_photos() = runTest {
        val controller = previewed()

        controller.merge()
        assertIs<RestoreState.Done>(controller.finished())
        until { new.sent.events.isNotEmpty() }

        val expected =
            mapOf(
                "restore_source" to "drive",
                "mode" to "merge",
                "result" to "ok",
                "entries" to "1-9",
                "kept_both" to "0",
                "photos_missing" to "0"
            )
        assertEquals(listOf("restore_run" to expected), new.sent.events)
    }

    /** 실패한 뒤 닫는 것은 실패로 이미 보냄. 취소로 한 번 더 세지 않음 */
    @Test
    fun a_failed_replace_is_sent_once() = runTest {
        val controller = previewed()
        new.freeBytes = 0

        controller.replace()
        assertIs<RestoreState.Failed>(controller.finished())
        new.dismiss(controller)

        val expected = mapOf("restore_source" to "drive", "mode" to "replace", "result" to "failed", "failure" to "NO_SPACE")
        assertEquals(listOf("restore_run" to expected), new.sent.events)
    }

    @Test
    fun leaving_the_preview_is_a_cancel() = runTest {
        previewed().discard()

        assertEquals(listOf("restore_run" to mapOf("restore_source" to "drive", "result" to "cancel")), new.sent.events)
    }

    @Test
    fun a_wrong_file_fails_before_a_mode_is_picked() = runTest {
        new.controller(scope).prepareFile(Buffer().writeUtf8("그림 파일"))

        val expected = mapOf("restore_source" to "file", "result" to "failed", "failure" to "MISMATCH")
        assertEquals(listOf("restore_run" to expected), new.sent.events)
    }

    @Test
    fun rolling_back_sends_the_end() = runTest {
        new.write("here")
        val controller = previewed()
        controller.replace()
        assertIs<RestoreState.Done>(controller.finished())

        assertTrue(controller.rollBack())
        assertFalse(controller.rollBack())

        assertEquals(listOf(mapOf("result" to "ok"), mapOf("result" to "failed")), new.sentOnly("backup_rollback"))
    }

    /** 앱을 열 때마다 보지만 기한이 지난 때 한 번만 보냄 */
    @Test
    fun an_unused_rollback_expires_once() = runTest {
        new.write("here")
        val controller = previewed()
        controller.replace()
        assertIs<RestoreState.Done>(controller.finished())
        until { new.sentOnly("restore_run").isNotEmpty() }

        controller.resumePhotos()
        assertTrue(new.sentOnly("backup_rollback").isEmpty())
        new.clock.advance(8.days)
        controller.resumePhotos()
        controller.resumePhotos()

        assertEquals(listOf(mapOf("result" to "expired")), new.sentOnly("backup_rollback"))
    }

    /** 예전 앱 백업의 아홉 편 가운데 한 편을 둘 다 남김 */
    @Test
    fun an_entry_kept_twice_from_the_old_app_counts_once() {
        val done = RestoreResult(9, 0, 1, 0, 0, 0, fromLegacy = true)
        new.events.restored(RestoreSource.LEGACY_DRIVE, RestoreMode.MERGE, done)

        assertEquals("1-9", new.sentOnly("restore_run").single()["entries"])
    }

    /** 표를 엄격하게 보는 [TestPhone.events]가 모든 종류를 받아들임 */
    @Test
    fun every_kind_is_in_the_table() {
        val done = RestoreResult(1_284, 0, 12, 1_965, 3, 0, photosOnOriginal = 8)
        BackupTrigger.entries.forEach { new.events.ran(it, BackupOutcome.Done(1_965, 0), 95.seconds) }
        BackupFailure.entries.forEach { new.events.ran(BackupTrigger.AUTO, BackupOutcome.Failed(it), 1.seconds) }
        RestoreSource.entries.forEach { source ->
            RestoreMode.entries.forEach { new.events.restored(source, it, done) }
            RestoreFailure.entries.forEach { new.events.restoreFailed(source, null, it) }
        }
        ConnectFrom.entries.forEach { new.events.connected(it, ConnectResult.Cancelled) }

        val restored = new.sentOnly("restore_run").first()
        assertEquals("1000-9999", restored["entries"])
        assertEquals("10-99", restored["kept_both"])
        assertEquals("10-99", restored["photos_missing"])
        assertTrue(new.sentOnly("restore_run").none { it["failure"] == "BUSY" })
    }

    @Test
    fun the_source_comes_from_the_picked_backup() {
        fun entry(name: String, platform: String) =
            BackupEntry(name, "d", "", platform, Instant.fromEpochMilliseconds(0), 0, 0, 0, "", BackupEntryState.Ready)

        assertEquals(RestoreSource.DRIVE, RestoreSource.of(entry("s", "ios")))
        assertEquals(RestoreSource.LEGACY_DRIVE, RestoreSource.of(entry("s", PLATFORM_LEGACY)))
        assertEquals(RestoreSource.FILE, RestoreSource.of(entry(RESTORE_FROM_FILE, PLATFORM_LEGACY)))
    }
}
