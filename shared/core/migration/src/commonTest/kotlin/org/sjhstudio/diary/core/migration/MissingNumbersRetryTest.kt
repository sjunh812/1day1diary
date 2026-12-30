package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import okio.IOException
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.MigrationStep

/** 2.8.0까지는 공간이 차면 옮긴 번호를 적지 못한 채 일부만 옮긴 이전을 끝냄 */
class MissingNumbersRetryTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 9)

    /** 첫째만 옮기고 둘째는 못 옮겼으며, 옮긴 번호 파일이 없는 기기 */
    private fun onPhoneWithoutNumbers(wal: Boolean = false, check: suspend MigrationEnv.(DiaryDatabase) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("b.png", png)
            val rows = listOf(
                LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = photo.toString())
            )
            val legacy = LegacyFixtures.create(env.legacy.noteDb, rows, wal = wal)
            // 닫으면 WAL이 원본에 합쳐짐
            if (!wal) legacy.close()
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(photo) }).run())
            if (wal) legacy.close()
            assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            env.restoreFingerprintOf(photo)
            dir.fs.delete(env.paths.migrationDir / "moved-entries.txt")
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.check(db)
            } finally {
                db.close()
            }
        }
    }

    /** 사본의 WAL은 처음 읽을 때 사본에 합쳐져 파일 해시가 바뀜 */
    @Test
    fun an_unread_entry_is_added_when_the_last_entries_were_only_in_the_wal() = onPhoneWithoutNumbers(wal = true) { db ->
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(2, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
    }

    /** 합친 뒤 고친 둘째는 번호와 작성 시각이 같아도 삭제한 첫째를 대신할 수 없음 */
    @Test
    fun an_edited_merge_does_not_count_as_the_entry_deleted_on_this_phone() = onPhoneWithoutNumbers { db ->
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "다른 기기에서 고친 둘째")

        assertFailsWith<IOException> { runner(versionCode = 38).retryPartial(db) }

        assertEquals(1, db.entryDao().countAll())
        assertEquals("다른 기기에서 고친 둘째", db.entryDao().get("merged")?.plainText)
        assertEquals(MigrationStep.PARTIAL, runner().state().step)
    }

    /** 이전한 뒤 앱에서 고치면 고친 시각도 바뀜 */
    private suspend fun MigrationEnv.edit(db: DiaryDatabase, legacyId: Int, text: String) {
        val moved = assertNotNull(db.entryDao().getByLegacyId(legacyId))
        val later = clock.now().toEpochMilliseconds() + 60_000
        db.backupDao().updateEntry(moved.copy(plainText = text, bodyHtml = "<p>$text</p>", updatedAt = later))
    }

    /** 예전 드라이브 백업에서 합쳐 온 둘째. 번호와 작성 시각이 이 기기의 둘째와 같음 */
    private suspend fun MigrationEnv.mergeSecondFromOldBackup(db: DiaryDatabase, text: String) {
        val note = LegacyNote(2, "2024-01-02 10:00:00", "2024-01-02 10:00:00", text, null, null, null, null, null, null, null)
        val mapper = LegacyEntryMapper(LocalDate(2024, 1, 2), TimeZone.of("Asia/Seoul")) { "merged" }
        db.entryDao().insertAll(listOf(mapper.map(note).entry.asEntity()))
    }

    @Test
    fun an_edited_entry_is_not_added_again() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(2, db.entryDao().countAll())
        assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        val report = assertNotNull(runner().report())
        assertEquals(2, report.entriesMigrated)
        assertEquals(1, report.photosFound)
    }

    /** 공간이 모자라 이번에 더하지 못해도 번호는 되찾아 둠. 그사이 삭제한 일기를 되살리지 않음 */
    @Test
    fun an_entry_deleted_after_the_numbers_are_recovered_does_not_come_back() = onPhoneWithoutNumbers { db ->
        free = 0
        assertIs<PartialRetry.NoSpace>(runner(versionCode = 38).retryPartial(db))
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        free = Long.MAX_VALUE

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertNull(db.entryDao().getByLegacyId(1))
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
    }

    /** 다른 기기에서 합쳐 온 일기는 번호가 같아도 작성 시각이 달라 옮긴 일기로 보지 않음 */
    @Test
    fun a_merged_entry_with_the_same_number_does_not_hide_an_unread_one() = onPhoneWithoutNumbers { db ->
        val other = Entry(
            "other",
            LocalDate(2020, 5, 5),
            LocalTime(8, 0),
            "<p>다른 기기 일기</p>",
            "다른 기기 일기",
            null,
            null,
            null,
            false,
            clock.now(),
            clock.now(),
            legacyId = 2,
            legacyCreateDate = "2020-05-05 08:00:00"
        )
        db.entryDao().insertAll(listOf(other.asEntity()))

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
    }

    /** 백업한 뒤 1.7.x에서 더 고친 글이 이 기기에만 있음 */
    @Test
    fun a_merged_older_text_does_not_hide_the_newer_text_on_this_phone() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "백업할 때의 둘째")
        edit(db, 1, "고친 글")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        assertEquals("백업할 때의 둘째", db.entryDao().get("merged")?.plainText)
        assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
    }

    /** 2.8.0은 번호와 작성 시각만 같으면 합쳐 온 일기도 옮긴 일기로 적음 */
    @Test
    fun a_number_the_previous_app_took_from_a_merged_entry_does_not_hide_the_text_on_this_phone() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "백업할 때의 둘째")
        dir.write("files/migration/moved-numbers.txt", "1,2")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
    }

    /** 상태 파일을 잃고, 고친 뒤 2.8.0이 한 번 더 읽어 결과 파일이 새로 적힌 기기 */
    @Test
    fun an_edited_entry_is_not_added_again_when_the_state_is_broken_too() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")
        val store = MigrationStateStore(dir.fs, paths.migrationDir)
        store.writeReport(assertNotNull(store.readReport()).copy(finishedAt = clock.now() + 1.hours))
        dir.write("files/migration/state.json", "{")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(2, db.entryDao().countAll())
    }

    /** 2.8.0은 합쳐 온 일기의 사진을 찾아도 이전 결과의 사진 수를 늘림 */
    @Test
    fun photos_the_previous_app_found_for_a_merged_entry_do_not_block_an_unread_one() = onPhoneWithoutNumbers { db ->
        mergeFromOtherPhone(db, foundPhoto = true)
        countOnePhotoLikeThePreviousApp()

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        assertEquals(1, assertNotNull(runner().report()).photosFound)
    }

    /** 합쳐 온 사진으로 설명되지 않으면 옮긴 번호를 잘못 고른 것 */
    @Test
    fun a_photo_count_no_merged_entry_explains_still_stops() = onPhoneWithoutNumbers { db ->
        mergeFromOtherPhone(db, foundPhoto = false)
        countOnePhotoLikeThePreviousApp()

        assertFailsWith<IOException> { runner(versionCode = 38).retryPartial(db) }

        assertEquals(2, db.entryDao().countAll())
    }

    private fun MigrationEnv.countOnePhotoLikeThePreviousApp() {
        val store = MigrationStateStore(dir.fs, paths.migrationDir)
        val report = assertNotNull(store.readReport())
        assertEquals(0, report.photosFound + report.photosMissing)
        store.writeReport(report.copy(photosFound = 1))
    }

    private suspend fun MigrationEnv.mergeFromOtherPhone(db: DiaryDatabase, foundPhoto: Boolean) {
        val note = LegacyNote(9, "2020-05-05 08:00:00", "2020-05-05 08:00:00", "다른 기기 일기", null, null, null, null, null, null, null)
        val mapper = LegacyEntryMapper(LocalDate(2020, 5, 5), TimeZone.of("Asia/Seoul")) { "other" }
        db.entryDao().insertAll(listOf(mapper.map(note).entry.asEntity()))
        val photo = MediaEntity(
            id = "other-photo",
            entryId = "other",
            sortOrder = 0,
            status = if (foundPhoto) MediaStatus.NORMAL.id else MediaStatus.MISSING.id,
            fileName = "c.jpg".takeIf { foundPhoto },
            sha256 = "c".takeIf { foundPhoto },
            width = null,
            height = null,
            byteSize = null,
            legacyPath = "/other/c.png",
            createdAt = 0
        )
        db.mediaDao().insertAll(listOf(photo))
    }

    /** 같은 글이 합쳐 왔어도 사진은 이 기기에만 있을 수 있음 */
    @Test
    fun a_merged_copy_without_its_photo_gets_the_photo_on_this_phone() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "둘째")

        runner(versionCode = 38).retryPartial(db)

        assertEquals(2, db.entryDao().countAll())
        assertEquals(1, db.mediaDao().forEntry("merged").size)
    }

    /** 번호도 적지 못할 만큼 공간이 없으면 얼마나 비워야 하는지 알림 */
    @Test
    fun a_full_phone_is_told_how_much_room_is_needed() = onPhoneWithoutNumbers { db ->
        free = 0

        val retried = runner(versionCode = 38, fileSystem = fullFor("moved-entries.tmp")).retryPartial(db)

        assertTrue(assertIs<PartialRetry.NoSpace>(retried).bytesShort > 0)
        assertEquals(1, db.entryDao().countAll())
    }

    /** 번호를 적지 못한 채 더하면 다음에 또 두 편이 됨. 적을 수 있을 때까지 미룸 */
    @Test
    fun nothing_is_added_until_the_numbers_can_be_written() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")

        assertFailsWith<IOException> { runner(versionCode = 38, fileSystem = fullFor("moved-entries.tmp")).retryPartial(db) }
        assertEquals(1, db.entryDao().countAll())
        assertEquals(MigrationStep.PARTIAL, runner().state().step)

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        assertEquals(2, db.entryDao().countAll())
    }
}
