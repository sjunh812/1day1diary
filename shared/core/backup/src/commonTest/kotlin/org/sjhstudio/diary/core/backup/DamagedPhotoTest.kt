package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.Source
import okio.openZip
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.testing.FakeDrive

/**
 * 이 기기의 사진 파일이 손상되거나 읽히지 않을 때
 * 확인된 사본이 올 때만 파일을 바꾸고, 원래 보이던 사진을 대기·찾을 수 없음으로 바꾸지 않음
 */
class DamagedPhotoTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var drive: FakeDrive
    private lateinit var a: TestPhone
    private lateinit var b: TestPhone

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "damaged-photo-${Random.nextLong()}"
        drive = FakeDrive(fs)
        a = TestPhone(dir / "a", drive, name = "A", connected = true)
        b = TestPhone(dir / "b", drive, name = "B")
    }

    @AfterTest
    fun tearDown() {
        a.close()
        b.close()
        fs.deleteRecursively(dir)
    }

    /** A가 일기 둘과 사진 둘을 드라이브에 올리고 B가 한 번 받아 둠 */
    private suspend fun restoredOnB(scope: CoroutineScope): List<String> {
        a.write("one")
        a.write("two")
        val hashes = listOf(a.photo("one", 0, "첫째 사진"), a.photo("two", 0, "둘째 사진"))
        a.clock.advance(1.days)
        assertIs<BackupOutcome.Done>(a.runner().run())
        val first = b.controller(scope)
        assertEquals(2, first.restoreLatest().photosRestored)
        b.dismiss(first)
        return hashes
    }

    private suspend fun RestoreController.restoreLatest(): RestoreResult {
        assertIs<RestorePreparation.Ready>(prepare(backups().entriesOrNull!!.first().snapshotName))
        merge()
        return assertIs<RestoreState.Done>(finished()).result
    }

    private fun photoPath(hash: String) = b.media / "$hash.jpg"

    private fun damage(hash: String) = fs.write(photoPath(hash)) { writeUtf8("손상된 사진") }

    private fun text(hash: String) = fs.read(photoPath(hash)) { readUtf8() }

    private fun driveCopy(hash: String) = drive.visible.first { it.name == "$hash.jpg" }

    @Test
    fun a_damaged_photo_without_a_drive_copy_stays_as_it_was() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        damage(first)
        drive.deleteByUser(driveCopy(first).id)

        val result = b.controller(backgroundScope).restoreLatest()

        assertEquals(setOf(MediaStatus.NORMAL.id), b.photoStates().values.toSet())
        assertEquals("손상된 사진", text(first))
        assertEquals(0, result.photosPending)
        assertEquals(0, result.photosMissing)
        assertEquals(0, result.photosOnOriginal)
        assertEquals(0, result.photosRestored)
        assertEquals(1, result.photosUnrepaired)
        assertEquals(emptyList(), b.db.backupDao().pendingFiles())
    }

    /** 확인값을 주지 않는 드라이브에는 견줄 원본이 없어도 있다고 적어, 받은 기기가 내용으로 확인하게 함 */
    @Test
    fun a_photo_one_phone_lost_comes_from_a_drive_without_checksums() = runTest {
        drive.omitSha256 = true
        a.write("one")
        val hash = a.photo("one", 0, "잃을 사진")
        assertIs<BackupOutcome.Done>(a.runner().run())
        val row = a.db.mediaDao().forEntry("one").single()
        a.db.mediaDao().update(row.copy(status = MediaStatus.MISSING.id))
        fs.delete(a.media / "$hash.jpg")
        a.clock.advance(1.days)
        assertIs<BackupOutcome.Done>(a.runner().run())
        // 내용을 확인하지 못해 올린 사진으로 세지는 않음
        assertEquals(emptyList(), a.db.backupDao().confirmed(requireNotNull(a.store.current().accountKey)))

        val result = b.controller(backgroundScope).restoreLatest()

        assertEquals(1, result.photosRestored)
        assertEquals("잃을 사진", text(hash))
    }

    /** 백업한 기기도 잃은 사진을 그 기기에 남아 있다고 안내하지 않음 */
    @Test
    fun a_photo_lost_everywhere_is_not_said_to_be_on_the_other_phone() = runTest {
        a.write("one")
        a.db.mediaDao().insertAll(listOf(TestPhone.photoRow("one", 0, "잃은 사진").copy(status = MediaStatus.MISSING.id)))
        assertIs<BackupOutcome.Done>(a.runner().run())

        val controller = b.controller(backgroundScope)
        val backup = controller.backups().entriesOrNull!!.single()
        val ready = assertIs<RestorePreparation.Ready>(controller.prepare(backup.snapshotName))

        assertEquals(0, backup.photosNotInBackup)
        assertEquals(0, ready.preview.photosNotInBackup)
    }

    @Test
    fun a_damaged_photo_is_not_replaced_by_a_wrong_drive_copy() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        damage(first)
        drive.deleteByUser(driveCopy(first).id)
        // 확인값을 주지 않는 드라이브에 내용이 다른 사본
        drive.omitSha256 = true
        b.plant("$first.jpg", "다른 사진".encodeToByteArray(), mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_PHOTO))

        val result = b.controller(backgroundScope).restoreLatest()

        assertEquals(setOf(MediaStatus.NORMAL.id), b.photoStates().values.toSet())
        assertEquals("손상된 사진", text(first))
        assertEquals(0, result.photosMissing)
        assertEquals(0, result.photosPending)
        assertEquals(1, result.photosUnrepaired)
        assertEquals(b.partsLeft(), emptyList())
    }

    @Test
    fun a_damaged_photo_is_repaired_from_drive_and_its_thumbnail_is_dropped() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        damage(first)
        val thumb = b.thumbs / "$first.jpg"
        fs.createDirectories(b.thumbs)
        fs.write(thumb) { writeUtf8("깨진 썸네일") }

        val result = b.controller(backgroundScope).restoreLatest()

        assertEquals("첫째 사진", text(first))
        assertEquals(setOf(MediaStatus.NORMAL.id), b.photoStates().values.toSet())
        assertEquals(1, result.photosRestored)
        assertTrue(result.receivedAllPhotos)
        assertFalse(fs.exists(thumb), "손상 사진의 썸네일이 남았다")
    }

    /** 한 장만 고쳤는데 "모두 받았어요"라고 하지 않음. 앱을 나가 있을 때의 알림도 같음 */
    @Test
    fun a_photo_left_damaged_is_not_reported_as_all_received() = runTest {
        val (first, second) = restoredOnB(backgroundScope)
        damage(first)
        damage(second)
        drive.deleteByUser(driveCopy(first).id)

        val controller = b.controller(backgroundScope)
        val result = controller.restoreLatest()

        assertEquals(1, result.photosRestored)
        assertEquals(1, result.photosUnrepaired)
        assertFalse(result.receivedAllPhotos)
        assertFalse(assertNotNull(controller.lastPhotoRun).complete)
    }

    @Test
    fun an_unreadable_photo_does_not_stop_preparing_a_restore() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        val files = Unreadable(fs, setOf(photoPath(first)))
        val controller = b.controller(backgroundScope, files = files)

        val ready = assertIs<RestorePreparation.Ready>(controller.prepare(controller.backups().entriesOrNull!!.first().snapshotName))

        assertEquals(1, ready.preview.photosToDownload)
    }

    @Test
    fun an_unreadable_photo_does_not_skip_reviving_missing_photos() = runTest {
        val (first, second) = restoredOnB(backgroundScope)
        b.db.backupDao().allMedia().filter {
            it.sha256 == second
        }.forEach { b.db.mediaDao().update(it.copy(status = MediaStatus.MISSING.id)) }
        fs.delete(photoPath(second))

        b.applier(Unreadable(fs, setOf(photoPath(first)))).revive(setOf(first, second))

        assertEquals(listOf(second), b.db.backupDao().pendingFiles().map { it.sha256 })
        assertEquals(MediaStatus.NORMAL.id, b.db.backupDao().allMedia().single { it.sha256 == first }.status)
    }

    @Test
    fun an_unreadable_photo_is_left_out_of_a_file_backup() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        val exporter = b.exporter(Unreadable(fs, setOf(photoPath(first))))

        assertEquals(1, exporter.estimate().photos)
        val zip = dir / "out.zip"
        exporter.write(fs.target(zip))
        val manifest = ManifestCodec.decode(fs.openZip(zip).read("/${BundleExporter.MANIFEST}".toPath()) { readUtf8() })!!
        assertEquals(setOf(first), manifest.media.filterNot { it.inBackup }.map { it.sha256 }.toSet())
    }

    /** 이름이 맞는 파일은 읽을 때 입출력 오류 */
    private class Unreadable(base: FileSystem, private val broken: Set<Path>) : ForwardingFileSystem(base) {
        override fun source(file: Path): Source {
            if (file in broken) throw IOException("읽지 못함")
            return super.source(file)
        }
    }

    @Test
    fun drive_skips_only_the_unreadable_photo_and_retries_when_readable() = runTest {
        a.write("one")
        val first = a.photo("one", 0, "첫째")
        a.photo("one", 1, "둘째")
        val files = Unreadable(fs, setOf(a.media / "$first.jpg"))

        assertEquals(1, assertIs<BackupOutcome.Done>(a.runner(files = files).run()).photosUploaded)
        assertEquals(BackupOutcome.Unchanged, a.runner(files = files).runIfChanged())
        a.clock.advance(1.days)
        assertEquals(1, assertIs<BackupOutcome.Done>(a.runner().runIfChanged()).photosUploaded)
    }

    @Test
    fun repairing_a_file_does_not_restore_a_photo_removed_from_an_edit() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        val drafts = b.db.draftDao()
        drafts.openEdit("one", 1, b.db.entryDao(), b.db.mediaDao())
        drafts.removeMedia("one", "$first.jpg", 0, now = 0)
        damage(first)

        assertEquals(1, b.controller(backgroundScope).restoreLatest().photosRestored)

        assertEquals(emptyList(), drafts.media("one"))
    }

    @Test
    fun a_photo_of_the_replacement_does_not_enter_the_original_draft() = runTest {
        val (first, _) = restoredOnB(backgroundScope)
        val drafts = b.db.draftDao()
        drafts.openEdit("one", 1, b.db.entryDao(), b.db.mediaDao())
        drafts.markEntryChanged("one")
        val row = b.db.backupDao().allMedia().single { it.sha256 == first }
        b.db.mediaDao().update(row.copy(status = MediaStatus.PENDING.id))

        b.fetcher().fetch()

        assertEquals(MediaStatus.NORMAL.id, b.db.mediaDao().forEntry("one").single().status)
        assertEquals(1, drafts.media("one").size)
    }

    @Test
    fun repairing_a_photo_does_not_reduce_the_pending_count_if_the_last_query_fails() {
        val waiting = LocalPhotoRow("waiting", "waiting.jpg", 10L)
        val received = LocalPhotoRow("received", "received.jpg", 20L)
        val broken = LocalPhotoRow("broken", "broken.jpg", 30L)
        val tally = PhotoTally()
        tally.fetched(LocalPhotoRow("repaired", "repaired.jpg", 40L))
        tally.fetched(received)
        tally.broken(broken)

        assertEquals(listOf(waiting), tally.remaining(listOf(waiting, received, broken)))
    }

    @Test
    fun a_photo_already_here_does_not_hide_a_pending_photo_in_the_file() = runTest {
        a.write("one")
        a.write("two")
        val first = a.photo("one", 0, "첫째")
        a.photo("two", 0, "둘째")
        b.write("here")
        b.photo("here", 0, "첫째")
        fs.delete(a.media / "$first.jpg")
        val zip = dir / "partial.zip"
        a.exportTo(zip)
        val controller = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(zip)))
        b.freeBytes = 0
        controller.merge()

        val result = assertIs<RestoreState.Done>(controller.finished()).result
        assertEquals(1, result.photosPending)
        assertEquals(0, result.photosOnOriginal)
    }

    @Test
    fun a_large_photo_absent_from_the_bundle_does_not_stop_the_next_photo() = runTest {
        a.write("one")
        a.write("two")
        val first = a.photo("one", 0, "첫째")
        val second = a.photo("two", 0, "둘째")
        val absent = a.db.mediaDao().forEntry("one").single()
        fs.delete(a.media / "$first.jpg")
        a.db.mediaDao().update(absent.copy(byteSize = b.freeBytes + 1))
        val zip = dir / "partial.zip"
        a.exportTo(zip)
        val controller = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(zip)))
        controller.merge()

        val result = assertIs<RestoreState.Done>(controller.finished()).result
        assertEquals(null, result.photosStop)
        assertEquals(1, result.photosOnOriginal)
        assertEquals("둘째", text(second))
    }

    @Test
    fun a_bundle_without_one_of_the_damaged_photos_cannot_repair_them_all() = runTest {
        val (first, second) = restoredOnB(backgroundScope)
        fs.delete(a.media / "$first.jpg")
        val zip = dir / "backup.zip"
        a.exportTo(zip)
        damage(first)
        damage(second)
        // 묶음에 없는 큰 사진을 받을 공간이 없어도, 들어 있는 작은 사진은 복구
        val absent = b.db.mediaDao().forEntry("one").single()
        b.db.mediaDao().update(absent.copy(byteSize = b.freeBytes + 1))

        val controller = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(zip)))
        controller.merge()
        val result = assertIs<RestoreState.Done>(controller.finished()).result

        assertEquals(1, result.photosRestored)
        assertEquals(null, result.photosStop)
        assertEquals(1, result.photosUnrepaired)
        assertFalse(result.receivedAllPhotos)
    }
}
