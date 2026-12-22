package org.sjhstudio.diary.core.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.backup.TestPhone.Companion.photoRow
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.testing.DriveFault

internal class BackupPhotoCopyTest : RestoreFixture() {
    private fun photos() = a.driveFiles(DriveLayout.KIND_PHOTO)

    private suspend fun done() = assertIs<BackupOutcome.Done>(a.runner().run())

    @Test
    fun a_restore_takes_the_good_copy_when_a_damaged_one_shares_its_name() = checkRestoreCopy(omitSha = false)

    @Test
    fun a_restore_prefers_a_verified_copy_to_one_without_sha256() = checkRestoreCopy(omitSha = true)

    private fun checkRestoreCopy(omitSha: Boolean) = runTest {
        a.write("diary")
        val hash = a.photo("diary", 0, "사진")
        done()
        // 멀쩡한 사본 뒤에 같은 이름의 깨진 사본. 이름만 보면 뒤의 것을 고름
        val good = photos().single()
        drive.omitSha256 = omitSha
        val wrong = dir / "wrong.jpg"
        fs.write(wrong) { writeUtf8("깨진 내용") }
        drive.uploadSmall(NewFile(good.name, good.parents.single(), "image/jpeg", good.props), wrong)
        val prepared = b.planner().prepare(b.catalog().list().single())
        b.applier().apply(prepared.plan, "drive")

        assertEquals(PhotoTally(fetched = 1, broken = 0), b.fetcher().fetch())
        assertEquals(hash, fs.hashes(b.media / "$hash.jpg").sha256)
    }

    @Test
    fun a_photo_deleted_after_listing_does_not_hide_a_second_copy() = runTest {
        a.write("diary")
        val hash = a.photo("diary", 0, "사진")
        done()
        val photo = photos().single()
        a.plant(photo.name, drive.bytes(photo.id), photo.props)
        val prepared = b.planner().prepare(b.catalog().list().single())
        b.applier().apply(prepared.plan, "drive")
        val fetcher = b.fetcher()
        val found = fetcher.look()
        drive.deleteByUser(photo.id)

        assertEquals(PhotoTally(fetched = 1, broken = 0), fetcher.fetch(found, PhotoTally(), emptyList()) { _, _ -> })
        assertEquals(hash, fs.hashes(b.media / "$hash.jpg").sha256)
    }

    @Test
    fun a_missing_alias_does_not_hide_an_intact_local_photo() = runTest {
        a.write("diary")
        val hash = a.photo("diary", 0, "사진")
        a.db.mediaDao().insertAll(listOf(photoRow("diary", 1, "사진").copy(fileName = "$hash.jpeg")))

        assertEquals(1, done().photosUploaded)
        assertEquals(hash, photos().single().sha256)
        assertEquals("jpg", assertNotNull(a.catalog().list().single().manifest).media.single().ext)
    }

    @Test
    fun a_revoked_permission_is_reported_even_without_new_entries() = runTest {
        a.write("diary")
        a.store.update { it.copy(accountKey = "sub-1") }
        done()
        drive.faults.addLast(DriveFault.UNAUTHORIZED)

        assertEquals(BackupOutcome.Failed(BackupFailure.AUTH), a.runner().runIfChanged())
        assertEquals(BackupFailure.AUTH, a.store.current().lastFailure)
    }

    @Test
    fun an_existing_drive_copy_without_sha256_must_match_the_local_photo() = runTest {
        a.write("diary")
        val hash = a.photo("diary", 0, "사진")
        done()
        val good = photos().single()
        drive.deleteByUser(good.id)
        drive.omitSha256 = true
        val wrong = dir / "wrong.jpg"
        fs.write(wrong) { writeUtf8("다름") }
        drive.uploadSmall(NewFile(good.name, good.parents.single(), "image/jpeg", good.props), wrong)
        a.clock.advance(1.days)

        assertEquals(1, done().photosUploaded)
        assertEquals(fs.hashes(a.media / "$hash.jpg").md5, photos().single().md5)
        a.clock.advance(1.days)
        assertEquals(0, done().photosUploaded)
    }
}
