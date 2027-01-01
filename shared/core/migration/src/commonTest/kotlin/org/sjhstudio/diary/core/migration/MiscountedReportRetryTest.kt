package org.sjhstudio.diary.core.migration

import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.MigrationStep

/** 지난 결과의 편수를 그대로 믿을 수 없는 기기. 못 옮긴 일기가 남았는데 끝냈다고 보면 안 됨 */
class MiscountedReportRetryTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 9)

    /** 첫째는 백업에서 합쳐 왔고, 미룬 이전에서 둘째만 검증에서 빠진 기기 */
    private fun onPhoneMissingSecond(mergedNumber: Int = 1, check: suspend MigrationEnv.(DiaryDatabase) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("b.png", png)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = photo.toString())
                )
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(mergedNumber, "2024-01-01 10:00:00", "첫째").asEntity()))
                val disk = WrongPhotoRecord(dir.fs, env.paths.photosJson, env.sha(photo))
                assertIs<MigrationResult.Finished>(env.runner(fileSystem = disk).retryDeferred(db))
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
                env.check(db)
            } finally {
                db.close()
            }
        }
    }

    private val MigrationEnv.snapshot: Path get() = paths.snapshotDir / "note.db"
    private val MigrationEnv.store get() = MigrationStateStore(dir.fs, paths.migrationDir)

    /** 사본에서 둘째가 사라짐. 온전한 사본을 돌려줌 */
    private fun MigrationEnv.loseSecondFromCopy(): Path {
        val whole = dir.root / "whole.db"
        dir.fs.copy(snapshot, whole)
        LegacyFixtures.open(snapshot).use { it.execSQL("DELETE FROM Note WHERE _id = 2") }
        return whole
    }

    /** 2.8.1은 합쳐 온 일기를 편수에서 뺌 */
    private fun MigrationEnv.undercount() = store.writeReport(assertNotNull(store.readReport()).copy(entriesTotal = 1, entriesMigrated = 0))

    /** 2.8.1은 번호만 한 줄로 적고, 차례를 올리지 않음 */
    private suspend fun MigrationEnv.numbersOfPreviousVersion(db: DiaryDatabase, numbers: String) {
        dir.write("files/migration/moved-entries.txt", numbers)
        db.forgetTurns()
    }

    /** 원본이 있으면 줄어든 사본을 다시 떠, 편수가 맞는지 볼 것 없이 빠진 일기를 찾음 */
    @Test
    fun a_shrunken_copy_is_taken_again_from_the_original() = onPhoneMissingSecond { db ->
        undercount()
        numbersOfPreviousVersion(db, "1")
        loseSecondFromCopy()

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        assertEquals(MigrationStep.DONE, runner().state().step)
        assertEquals(2, runner().report()?.entriesMigrated)
    }

    @Test
    fun a_report_the_previous_version_undercounted_does_not_finish_with_a_shrunken_copy() = onPhoneMissingSecond { db ->
        undercount()
        numbersOfPreviousVersion(db, "1")
        waitsUntilTheCopyIsWhole(db)
    }

    /** 이 버전이 번호를 적었어도 결과의 편수는 앞 버전이 적게 적은 것일 수 있음 */
    @Test
    fun an_undercounted_report_with_current_numbers_does_not_finish_either() = onPhoneMissingSecond { db ->
        undercount()
        waitsUntilTheCopyIsWhole(db)
    }

    @Test
    fun a_retry_without_room_does_not_let_a_shrunken_copy_finish_later() = onPhoneMissingSecond { db ->
        undercount()
        numbersOfPreviousVersion(db, "1")
        free = 0
        assertIs<PartialRetry.NoSpace>(runner(versionCode = 38).retryPartial(db))
        free = Long.MAX_VALUE
        waitsUntilTheCopyIsWhole(db)
    }

    /** 결과 파일이 깨져도 읽히는 일기만 더하고 끝내지 않음. 사진 사본도 그대로 남음 */
    @Test
    fun a_broken_report_does_not_finish_with_a_shrunken_copy() = onPhoneMissingSecond { db ->
        dir.write("files/migration/report.json", "{")
        waitsUntilTheCopyIsWhole(db)
    }

    /** 원본과 목록을 잃고 설정만 남은 기기. 다시 시도할수록 완료로 바뀌면 안 됨 */
    @Test
    fun a_copy_that_lost_its_manifest_never_finishes() = onPhoneMissingSecond { db ->
        dir.write("shared_prefs/pref.xml", "<map/>")
        dir.fs.delete(legacy.noteDb)
        dir.fs.delete(paths.snapshotDir / LegacySnapshotter.MANIFEST)
        loseSecondFromCopy()
        for (version in 38..40) {
            assertEquals(PartialRetry.Added(0), runner(versionCode = version).retryPartial(db))
            assertEquals(MigrationStep.PARTIAL, runner().state().step)
            assertTrue(assertNotNull(runner().report()).unsure)
        }
    }

    /** 온전하지 않은 사본에는 둘째의 옛 글만 있을 수 있음. 온전한 사본을 되찾으면 마지막 글도 들어옴 */
    @Test
    fun an_entry_from_a_stale_copy_is_compared_again_with_the_whole_copy() = onPhoneMissingSecond { db ->
        dir.fs.delete(legacy.noteDb)
        val whole = dir.root / "whole.db"
        dir.fs.copy(snapshot, whole)
        LegacyFixtures.open(snapshot).use { it.execSQL("UPDATE Note SET CONTENTS = '옛 둘째' WHERE _id = 2") }
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        assertEquals(MigrationStep.PARTIAL, runner().state().step)
        assertEquals(PartialRetry.Added(0), runner(versionCode = 39).retryPartial(db))

        dir.fs.copy(whole, snapshot)
        assertEquals(PartialRetry.Added(1), runner(versionCode = 40).retryPartial(db))

        assertEquals(listOf("둘째", "옛 둘째", "첫째"), db.backupDao().allEntries().map { it.plainText }.sorted())
        assertEquals(MigrationStep.DONE, runner().state().step)
        assertFalse(assertNotNull(runner().report()).unsure)
    }

    /** 온전하지 않은 사본에서 넣은 글이 온전한 사본과 같으면 한 번 더 넣지 않고 끝냄 */
    @Test
    fun an_entry_from_an_unproven_copy_is_confirmed_by_the_whole_copy() = onPhoneMissingSecond { db ->
        dir.fs.delete(legacy.noteDb)
        val whole = dir.root / "whole.db"
        dir.fs.copy(snapshot, whole)
        LegacyFixtures.open(snapshot).use { it.execSQL("DELETE FROM Note WHERE _id = 1") }
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        dir.fs.copy(whole, snapshot)
        assertEquals(PartialRetry.Added(0), runner(versionCode = 39).retryPartial(db))

        assertEquals(2, db.entryDao().countAll())
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    /** 2.7.0은 합쳐 온 일기의 번호도 적었고, 2.8.1이 그대로 이어받음. 지운 일기인지 못 옮긴 일기인지 몰라 끝내지 않음 */
    @Test
    fun a_number_left_by_a_deleted_merged_entry_does_not_finish_the_transfer() = onPhoneMissingSecond { db ->
        numbersOfPreviousVersion(db, "1,2")
        for (version in 38..40) {
            assertEquals(PartialRetry.Added(0), runner(versionCode = version).retryPartial(db))
            assertEquals(MigrationStep.PARTIAL, runner().state().step)
            val report = assertNotNull(runner().report())
            assertTrue(report.unsure)
            // 확인하지 못한 일기를 옮긴 일기로 세지 않음
            assertEquals(1, report.entriesMigrated)
        }
        // 나중에 같은 일기를 백업에서 합쳐 오면 확인됨
        db.entryDao().insertAll(listOf(mergedFromOtherPhone(2, "2024-01-02 10:00:00", "둘째").asEntity()))
        runner(versionCode = 41).retryPartial(db)
        assertEquals(MigrationStep.DONE, runner().state().step)
        assertEquals(2, db.entryDao().countAll())
    }

    /** 확인하지 못한 번호의 일기를 이번에 읽지 못했어도, 다음에 읽히면 확인한 번호로 바뀌지 않음 */
    @Test
    fun an_unproven_number_stays_unproven_while_its_entry_cannot_be_read() = onPhoneMissingSecond { db ->
        numbersOfPreviousVersion(db, "1,2")
        dir.fs.delete(legacy.noteDb)
        val whole = loseSecondFromCopy()
        runner(versionCode = 38).retryPartial(db)

        dir.fs.copy(whole, snapshot)
        runner(versionCode = 39).retryPartial(db)

        assertEquals(MigrationStep.PARTIAL, runner().state().step)
        assertTrue(assertNotNull(runner().report()).unsure)
    }

    /** 앞 버전의 번호가 백업에서 합쳐 온 옛 글을 가리킴. 이 기기의 마지막 글을 빠뜨리지 않음 */
    @Test
    fun an_older_merged_text_does_not_hide_the_text_on_this_phone() = onPhoneMissingSecond { db ->
        db.entryDao().insertAll(listOf(mergedFromOtherPhone(2, "2024-01-02 10:00:00", "옛 둘째").asEntity()))
        numbersOfPreviousVersion(db, "1,2")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(listOf("둘째", "옛 둘째", "첫째"), db.backupDao().allEntries().map { it.plainText }.sorted())
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    /** 2.8.1이 공간이 모자라 번호를 적게 적고 멈춘 기기. 지운 일기를 되살리지 않고, 켤 때마다 멈추지도 않음 */
    @Test
    fun too_few_or_broken_numbers_do_not_stop_every_launch() {
        for (numbers in listOf("", "1x", "turn=1\n1x\n\n", "turn=1\n1x\n2\n")) {
            onPhoneMissingSecond { db ->
                dir.write("files/migration/moved-entries.txt", numbers)
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)

                assertEquals(PartialRetry.Added(0), runner(versionCode = 38).retryPartial(db))

                assertEquals(0, db.entryDao().countAll())
                assertEquals(38, runner().state().retriedVersionCode)
                assertTrue(assertNotNull(runner().report()).unsure)
            }
        }
    }

    /** 첫 줄만 깨진 번호 파일. 아래 줄의 확인하지 못한 번호를 지켜 지운 일기를 되살리지 않음 */
    @Test
    fun doubtful_numbers_survive_a_broken_first_line() = onPhoneMissingSecond { db ->
        dir.write("files/migration/moved-entries.txt", "xurn=0\n1\n2\n")

        assertEquals(PartialRetry.Added(0), runner(versionCode = 38).retryPartial(db))

        assertEquals(1, db.entryDao().countAll())
    }

    /** 번호 파일을 처음 바꾸기 직전에 꺼짐. 다 적어 둔 임시 파일의 확인하지 못한 번호를 그대로 씀 */
    @Test
    fun staged_numbers_are_used_even_before_the_first_file_is_named() = onPhoneMissingSecond { db ->
        db.forgetTurns()
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")
        dir.write("files/migration/moved-entries.tmp", "turn=0\n\n1\n")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(listOf("둘째"), db.backupDao().allEntries().map { it.plainText })
    }

    /** 확인하지 못한 일기가 고친 채로 백업에서 돌아오면 확인됨 */
    @Test
    fun an_edited_entry_that_comes_back_is_confirmed() = onPhoneMissingSecond { db ->
        numbersOfPreviousVersion(db, "1,2")
        runner(versionCode = 38).retryPartial(db)
        assertTrue(assertNotNull(runner().report()).unsure)
        val edited = mergedFromOtherPhone(2, "2024-01-02 10:00:00", "고친 둘째").asEntity()
        db.entryDao().insertAll(listOf(edited.copy(updatedAt = clock.now().toEpochMilliseconds() + 60_000)))
        val photo = (dir.root / "cache" / "b.png").toString()
        db.mediaDao().insertAll(listOf(MediaEntity("p", edited.id, 0, MediaStatus.MISSING.id, null, null, null, null, null, photo, 0)))

        runner(versionCode = 39).retryPartial(db)

        assertEquals(MigrationStep.DONE, runner().state().step)
        assertEquals(2, db.entryDao().countAll())
    }

    /** 내용이 같은 사진을 합치며 이 기기의 옛 경로가 사라진 일기. 사진이 모자란다고 보지 않음 */
    @Test
    fun a_photo_merged_into_the_same_picture_is_not_lacking() = onPhoneMissingSecond { db ->
        numbersOfPreviousVersion(db, "1,2")
        val edited = mergedFromOtherPhone(2, "2024-01-02 10:00:00", "둘째").asEntity()
        db.entryDao().insertAll(listOf(edited.copy(updatedAt = clock.now().toEpochMilliseconds() + 60_000)))
        PhotoAliases(dir.fs, paths.backupDir).remember(edited.id, (dir.root / "cache" / "b.png").toString(), "a")
        db.mediaDao().insertAll(listOf(MediaEntity("p", edited.id, 0, MediaStatus.NORMAL.id, "a.png", "a", 1, 1, 1, "/other/a.png", 0)))

        runner(versionCode = 38).retryPartial(db)

        assertEquals(MigrationStep.DONE, runner().state().step)
        assertEquals(2, db.entryDao().countAll())
    }

    /** 합친 기록만 남고 사진은 없는 일기. 사진이 없던 예전 백업으로 바꾸면 생김 */
    @Test
    fun a_merged_photo_that_is_gone_keeps_the_transfer_open() = onPhoneMissingSecond { db ->
        numbersOfPreviousVersion(db, "1,2")
        val edited = mergedFromOtherPhone(2, "2024-01-02 10:00:00", "둘째").asEntity()
        db.entryDao().insertAll(listOf(edited.copy(updatedAt = clock.now().toEpochMilliseconds() + 60_000)))
        PhotoAliases(dir.fs, paths.backupDir).remember(edited.id, (dir.root / "cache" / "b.png").toString(), "a")

        runner(versionCode = 38).retryPartial(db)

        assertEquals(MigrationStep.PARTIAL, runner().state().step)
    }

    /** 내부 시험 버전은 차례를 적었지만 확인하지 못한 번호를 가리지 않음 */
    @Test
    fun numbers_of_the_internal_build_are_checked_too() = onPhoneMissingSecond { db ->
        dir.write("files/migration/moved-entries.txt", "turn=1\n1,2")

        runner(versionCode = 38).retryPartial(db)

        assertEquals(MigrationStep.PARTIAL, runner().state().step)
        assertTrue(assertNotNull(runner().report()).unsure)
    }

    /** 2.7.0은 합쳐 온 일기의 번호도 적음. 그 일기가 백업으로 바뀐 뒤에는 편수가 우연히 맞아도 둘째를 옮긴 일기로 보지 않음 */
    @Test
    fun a_matching_count_does_not_prove_an_entry_was_moved() = onPhoneMissingSecond { db ->
        numbersOfVersion270(db, "1,2")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        db.entryDao().insertAll(listOf(mergedFromOtherPhone(1, "2020-05-05 08:00:00", "다른 기기 일기").asEntity()))
        // 지난 결과의 편수와 사진 수가 우연히 둘째와도 맞음
        store.writeReport(assertNotNull(store.readReport()).copy(entriesMigrated = 1, photosFound = 0, photosMissing = 1))

        runner(versionCode = 38).retryPartial(db)

        assertNotEquals(MigrationStep.DONE, runner().state().step)
        assertTrue(assertNotNull(runner().report()).unsure)
    }

    /** 2.7.0이 적은 번호가 지난 결과보다 많으면 못 옮긴 일기가 섞임. 지운 일기가 돌아오더라도 빠뜨리지 않음 */
    @Test
    fun numbers_that_outnumber_the_report_do_not_hide_an_entry() = onPhoneMissingSecond { db ->
        numbersOfVersion270(db, "1,2")
        store.writeReport(assertNotNull(store.readReport()).copy(entriesMigrated = 1))

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(listOf("둘째", "첫째"), db.backupDao().allEntries().map { it.plainText }.sorted())
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    private suspend fun MigrationEnv.numbersOfVersion270(db: DiaryDatabase, numbers: String) {
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")
        dir.write("files/migration/moved-numbers.txt", numbers)
        db.forgetTurns()
    }

    /** 원본을 한 편 더 넣기 전에 공간이 차고 그사이 지웠으면, 지운 일기로 남음 */
    @Test
    fun an_entry_deleted_before_its_text_is_added_again_does_not_come_back() = onPhoneMissingSecond { db ->
        dir.fs.delete(legacy.noteDb)
        val whole = dir.root / "whole.db"
        dir.fs.copy(snapshot, whole)
        LegacyFixtures.open(snapshot).use { it.execSQL("UPDATE Note SET CONTENTS = '옛 둘째' WHERE _id = 2") }
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        dir.fs.copy(whole, snapshot)
        free = 0
        assertIs<PartialRetry.NoSpace>(runner(versionCode = 39).retryPartial(db))
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)
        free = Long.MAX_VALUE

        assertEquals(PartialRetry.Added(0), runner(versionCode = 39).retryPartial(db))

        assertEquals(listOf("첫째"), db.backupDao().allEntries().map { it.plainText })
        assertTrue(assertNotNull(runner().report()).unsure)
    }

    /** 번호 파일을 잃고 일기 수가 지난 결과보다 적으면 지운 일기가 있음. 되살리지도, 계속 멈추지도 않음 */
    @Test
    fun lost_numbers_leave_a_deleted_entry_deleted() = onPhoneMissingSecond { db ->
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        for (version in 38..39) assertEquals(PartialRetry.Added(0), runner(versionCode = version).retryPartial(db))

        assertEquals(0, db.entryDao().countAll())
        assertTrue(assertNotNull(runner().report()).unsure)
    }

    /** 번호 파일을 잃어도 글이 모두 들어 있으면 다른 번호로 합쳐 온 일기까지 셈해 끝냄 */
    @Test
    fun lost_numbers_do_not_block_a_phone_that_already_has_every_entry() = onPhoneMissingSecond(mergedNumber = 7) { db ->
        db.entryDao().insertAll(listOf(mergedFromOtherPhone(8, "2024-01-02 10:00:00", "둘째").asEntity()))
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")

        runner(versionCode = 38).retryPartial(db)

        assertEquals(2, db.entryDao().countAll())
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    /** 사본을 다시 뜨다 공간이 찼으면 얼마나 모자란지 알림. 실패한 임시 파일을 지운 뒤의 여유만 보면 놓침 */
    @Test
    fun a_copy_that_does_not_fit_reports_the_shortage() = onPhoneMissingSecond { db ->
        loseSecondFromCopy()
        free = 50L * 1024 * 1024
        val disk = fullFor("note.db.ready.tmp")

        assertIs<PartialRetry.NoSpace>(runner(versionCode = 38, fileSystem = disk).retryPartial(db))

        free = Long.MAX_VALUE
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
    }

    /** 원본이 없을 때 사본을 먼저 읽으면 WAL이 합쳐져, 다음에 온전한 사본인지 알 수 없게 됨 */
    @Test
    fun a_report_that_cannot_be_read_leaves_the_copy_untouched() = onPhoneMissingSecond { db ->
        assertTrue(SnapshotRecovery(dir.fs, LegacySnapshotter(dir.fs, clock), legacy, paths.snapshotDir).restore(copiedBefore = true))
        dir.fs.delete(legacy.noteDb)
        val before = sha(snapshot)

        val disk = unreadable(paths.migrationDir / "report.json")
        assertFailsWith<IOException> { runner(versionCode = 38, fileSystem = disk).retryPartial(db) }

        assertEquals(before, sha(snapshot))
    }

    private suspend fun MigrationEnv.waitsUntilTheCopyIsWhole(db: DiaryDatabase) {
        dir.fs.delete(legacy.noteDb)
        val whole = loseSecondFromCopy()
        assertEquals(PartialRetry.Added(0), runner(versionCode = 38).retryPartial(db))
        assertEquals(MigrationStep.PARTIAL, runner().state().step)
        assertTrue(runner().keepsPhotoCopies())

        dir.fs.copy(whole, snapshot)
        assertEquals(PartialRetry.Added(1), runner(versionCode = 39).retryPartial(db))
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    /** 앞 버전이 번호를 확정하고 결과를 적기 전에 꺼진 기기. 이미 다 옮겼으니 끝남 */
    @Test
    fun entries_added_before_the_report_was_written_finish_the_transfer() = onPhoneMissingSecond { db ->
        val before = assertNotNull(store.readReport())
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        store.writeReport(before)
        store.writeState(store.readState().copy(step = MigrationStep.PARTIAL, retriedVersionCode = 37))
        numbersOfPreviousVersion(db, "1,2")

        assertEquals(PartialRetry.Added(0), runner(versionCode = 38).retryPartial(db))

        val report = assertNotNull(runner().report())
        assertEquals(Triple(2, 2, 0), Triple(report.entriesTotal, report.entriesMigrated, report.entriesUnreadable))
        assertEquals(1 to 0, report.photosFound to report.photosMissing)
        assertEquals(MigrationStep.DONE, runner().state().step)
    }

    /** 결과 파일을 잠깐 읽지 못한 것은 깨진 것과 다름. 번호를 새로 적지 않고 다음에 다시 봄 */
    @Test
    fun a_report_that_cannot_be_read_now_is_read_again_later() = onPhoneMissingSecond { db ->
        val numbers = paths.migrationDir / "moved-entries.txt"
        numbersOfPreviousVersion(db, "1")
        val disk = unreadable(paths.migrationDir / "report.json")

        assertFailsWith<IOException> { runner(versionCode = 38, fileSystem = disk).retryPartial(db) }

        assertEquals("1", dir.fs.read(numbers) { readUtf8() })
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
    }

    /** 번호 파일을 잃으면 편수와 사진 수가 우연히 맞을 수 있음. 합친 뒤 고친 둘째를 옮긴 일기로 보면 원래 글이 빠짐 */
    @Test
    fun lost_numbers_are_not_guessed_from_the_counts() = onPhoneMissingSecond(mergedNumber = 7) { db ->
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")
        val report = assertNotNull(store.readReport())
        store.writeReport(report.copy(photosFound = 1))
        val edited = mergedFromOtherPhone(2, "2024-01-02 10:00:00", "합친 뒤 고친 둘째")
        db.entryDao().insertAll(listOf(edited.asEntity().copy(updatedAt = clock.now().toEpochMilliseconds() + 60_000)))

        runner(versionCode = 38).retryPartial(db)

        assertEquals(listOf("둘째", "첫째", "합친 뒤 고친 둘째"), db.backupDao().allEntries().map { it.plainText }.sorted())
    }

    /** 다른 일기에 같은 옛 경로의 사진이 있어도 이 일기의 사진은 찾지 못한 사진 */
    @Test
    fun a_photo_of_another_entry_is_not_counted_as_found() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val lost = (dir.root / "cache" / "lost.png").toString()
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = lost))
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(9, "2020-05-05 08:00:00", "다른 일기").asEntity()))
                val photo = MediaEntity("p", "other-9", 0, MediaStatus.NORMAL.id, "c.png", "c", null, null, null, lost, 0)
                db.mediaDao().insertAll(listOf(photo))

                val report = assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db)).report

                assertEquals(0 to 1, report.photosFound to report.photosMissing)
            } finally {
                db.close()
            }
        }
    }

    /** 백업에서 합쳐 온 일기의 사진을 찾아도, 이 기기에서 못 찾은 사진은 그대로 */
    @Test
    fun a_photo_found_for_a_merged_entry_does_not_lower_the_missing_count() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val lost = (dir.root / "cache" / "lost.png").toString()
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = lost))
            ).close()
            assertEquals(1, assertIs<MigrationResult.Finished>(env.runner().run()).report.photosMissing)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val found = env.photo("other.png", png).toString()
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(9, "2020-05-05 08:00:00", "다른 일기").asEntity()))
                val photo = MediaEntity("p", "other-9", 0, MediaStatus.MISSING.id, null, null, null, null, null, found, 0)
                db.mediaDao().insertAll(listOf(photo))

                assertEquals(1, env.runner().recheckMissingPhotos(db))

                val report = assertNotNull(env.runner().report())
                assertEquals(0 to 1, report.photosFound to report.photosMissing)
            } finally {
                db.close()
            }
        }
    }

    /** 이 기기에서 이미 찾은 사진과 같은 경로를 백업 일기가 찾아도, 못 찾은 다른 사진은 그대로 */
    @Test
    fun a_merged_entry_with_an_already_found_path_does_not_lower_the_missing_count() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val here = env.photo("here.png", png).toString()
            val lost = (dir.root / "cache" / "lost.png").toString()
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = here),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = lost)
                )
            ).close()
            val first = assertIs<MigrationResult.Finished>(env.runner().run()).report
            assertEquals(1 to 1, first.photosFound to first.photosMissing)
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(9, "2020-05-05 08:00:00", "다른 일기").asEntity()))
                val photo = MediaEntity("p", "other-9", 0, MediaStatus.MISSING.id, null, null, null, null, null, here, 0)
                db.mediaDao().insertAll(listOf(photo))

                assertEquals(1, env.runner().recheckMissingPhotos(db))

                val report = assertNotNull(env.runner().report())
                assertEquals(1 to 1, report.photosFound to report.photosMissing)
            } finally {
                db.close()
            }
        }
    }

    /** 한 일기가 같은 사진을 두 번 쓰면 두 장으로 세었으므로 찾을 때도 두 장 */
    @Test
    fun a_photo_used_twice_in_one_entry_is_found_twice() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val path = (dir.root / "cache" / "twice.png").toString()
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = "$path,$path"))
            ).close()
            assertEquals(2, assertIs<MigrationResult.Finished>(env.runner().run()).report.photosMissing)
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.photo("twice.png", png)
                assertEquals(2, env.runner().recheckMissingPhotos(db))
                assertEquals(2 to 0, assertNotNull(env.runner().report()).let { it.photosFound to it.photosMissing })
            } finally {
                db.close()
            }
        }
    }

    /** 이 기기의 두 일기가 같은 사진을 쓰면 두 장으로 셈 */
    @Test
    fun a_photo_shared_by_two_entries_on_this_phone_is_found_twice() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val path = (dir.root / "cache" / "shared.png").toString()
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = path),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = path)
                )
            ).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.photo("shared.png", png)
                assertEquals(2, env.runner().recheckMissingPhotos(db))
                assertEquals(2 to 0, assertNotNull(env.runner().report()).let { it.photosFound to it.photosMissing })
            } finally {
                db.close()
            }
        }
    }

    /** 백업 일기에도 같은 경로의 못 찾은 사진이 있음. 그 사진을 찾아도 결과에는 한 장만 셈 */
    @Test
    fun a_photo_found_for_two_entries_is_counted_once() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val (back, lost) = listOf("back.png", "lost.png").map { (dir.root / "cache" / it).toString() }
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = back),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = lost)
                )
            ).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().insertAll(
                    listOf(env.mergedFromOtherPhone(9, "2020-05-05 08:00:00", "다른 일기").asEntity().copy(legacyId = null))
                )
                db.mediaDao().insertAll(
                    listOf(MediaEntity("p", "other-9", 0, MediaStatus.MISSING.id, null, null, null, null, null, back, 0))
                )
                env.photo("back.png", png)

                assertEquals(2, env.runner().recheckMissingPhotos(db))

                val report = assertNotNull(env.runner().report())
                assertEquals(1 to 1, report.photosFound to report.photosMissing)
            } finally {
                db.close()
            }
        }
    }

    /** 일기를 넣은 뒤에는 번호 파일을 읽지 못해도 옮기지 못했다고 하지 않음 */
    @Test
    fun entries_already_added_are_not_reported_as_failed() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            var fileSystem = dir.fs
            val disk = object : okio.ForwardingFileSystem(dir.fs) {
                override fun source(file: Path) = fileSystem.source(file)
            }
            try {
                val runner = env.runner(fileSystem = disk, arriving = { add ->
                    add()
                    fileSystem = env.unreadable(env.paths.migrationDir / "moved-entries.txt")
                })

                val result = assertIs<MigrationResult.Finished>(runner.retryDeferred(db))

                assertEquals(2, result.report.entriesMigrated)
                assertNull(runner.state().failure)
                assertEquals(MigrationStep.DONE, runner.state().step)
            } finally {
                db.close()
            }
        }
    }
}
