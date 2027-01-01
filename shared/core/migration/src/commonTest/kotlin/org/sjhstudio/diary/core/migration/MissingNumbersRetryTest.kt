package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertContentEquals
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

    /** 관계없는 일기에 같은 옛 경로가 있어도 이 일기의 사진이 온 것은 아님 */
    @Test
    fun the_same_path_on_another_entry_does_not_hide_a_missing_photo() = onPhoneWithoutNumbers { db ->
        var second: LegacyNote? = null
        LegacyDbReader.open((paths.snapshotDir / "note.db").toString()).use { reader ->
            reader.readAll { if (it.id.toInt() == 2) second = it }
        }
        mergeSecondFromOldBackup(db, requireNotNull(second).contents.orEmpty())
        mergeFromOtherPhone(db, foundPhoto = false)
        val unrelated = db.mediaDao().forEntry("other").single()
        db.mediaDao().update(unrelated.copy(legacyPath = (dir.root / "cache" / "b.png").toString()))

        runner(versionCode = 38).retryPartial(db)

        assertEquals(2, db.entryDao().getByLegacyId(2)?.legacyId)
        assertEquals(1, db.mediaDao().forEntry("merged").size)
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

        runner(versionCode = 38).retryPartial(db)

        assertEquals("다른 기기에서 고친 둘째", db.entryDao().get("merged")?.plainText)
        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    /** 이전한 뒤 앱에서 고치면 고친 시각도 바뀜 */
    private suspend fun MigrationEnv.edit(db: DiaryDatabase, legacyId: Int, text: String) {
        val moved = assertNotNull(db.entryDao().getByLegacyId(legacyId))
        val later = clock.now().toEpochMilliseconds() + 60_000
        db.backupDao().updateEntry(moved.copy(plainText = text, bodyHtml = "<p>$text</p>", updatedAt = later))
    }

    /** 예전 드라이브 백업에서 합쳐 온 둘째. 번호와 작성 시각이 이 기기의 둘째와 같음 */
    private suspend fun MigrationEnv.mergeSecondFromOldBackup(db: DiaryDatabase, text: String, number: Long = 2) {
        val note = LegacyNote(number, "2024-01-02 10:00:00", "2024-01-02 10:00:00", text, null, null, null, null, null, null, null)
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

    /** 합쳐 온 글을 고쳐도 이 기기에만 있는 글은 그대로 남음 */
    @Test
    fun an_edited_older_text_does_not_hide_the_newer_text_on_this_phone() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "백업할 때의 둘째")
        val path = (dir.root / "cache" / "b.png").toString()
        db.mediaDao().insertAll(listOf(MediaEntity("photo", "merged", 0, MediaStatus.NORMAL.id, "b.png", "b", null, null, null, path, 0)))
        edit(db, 2, "합친 뒤 고친 둘째")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(setOf("첫째", "둘째", "합친 뒤 고친 둘째"), db.backupDao().allEntries().map { it.plainText }.toSet())
    }

    /** 옮긴 번호를 다 찾지 못한 채 공간이 부족했어도, 비운 뒤에는 들어옴 */
    @Test
    fun an_unsure_retry_without_room_does_not_block_the_next_one() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "합친 뒤 고친 둘째")
        free = 0
        assertIs<PartialRetry.NoSpace>(runner(versionCode = 38).retryPartial(db))
        free = Long.MAX_VALUE

        runner(versionCode = 38).retryPartial(db)

        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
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

    /** 합쳐 온 일기를 지우면 2.8.0이 잘못 적은 번호가 옮긴 뒤 지운 일기처럼 보임 */
    @Test
    fun a_number_taken_from_a_merged_entry_does_not_hide_the_text_after_that_entry_is_deleted() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "백업할 때의 둘째")
        dir.write("files/migration/moved-numbers.txt", "1,2")
        db.entryDao().deletePermanently("merged")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
    }

    /** 옮긴 뒤 지운 일기의 번호와, 그 뒤에 합쳐 온 일기를 헷갈리지 않음. 헷갈리면 못 옮긴 일기까지 계속 들어오지 못함 */
    @Test
    fun an_entry_deleted_on_this_phone_stays_deleted_after_another_is_merged() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        mergeSecondFromOldBackup(db, "둘째")
        val path = (dir.root / "cache" / "b.png").toString()
        db.mediaDao().insertAll(listOf(MediaEntity("photo", "merged", 0, MediaStatus.NORMAL.id, "b.png", "b", null, null, null, path, 0)))

        assertEquals(PartialRetry.Added(0), runner(versionCode = 38).retryPartial(db))

        assertEquals(listOf("merged"), db.backupDao().allEntries().map { it.id })
        // 지운 일기인지 합쳐 온 일기의 번호인지 앞 버전의 파일로는 가릴 수 없음
        val report = assertNotNull(runner().report())
        assertTrue(report.unsure)
        assertEquals(1, report.entriesMigrated)
    }

    /** 적어 둔 번호에 없으면 고친 일기라도 합쳐 온 일기. 옮긴 일기로 보면 이 기기의 사진이 빠짐 */
    @Test
    fun an_edited_merge_does_not_hide_the_photo_on_this_phone() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "합친 뒤 고친 둘째")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(setOf("둘째", "합친 뒤 고친 둘째"), db.backupDao().allEntries().map { it.plainText }.toSet())
        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    /** 2.8.0은 다른 번호로 합쳐 온 같은 글도 이 기기의 번호로 적음. 그 글이 남아 있으면 삭제한 일기가 아님 */
    @Test
    fun a_copy_under_another_number_does_not_hide_the_photo_on_this_phone() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1,2")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        mergeSecondFromOldBackup(db, "둘째", number = 9)

        runner(versionCode = 38).retryPartial(db)

        assertPhotoCame(db, "merged")
    }

    /** 적힌 번호가 맞지 않아 일기 DB와 합쳐 셈한 번호에도 같은 기준을 씀 */
    @Test
    fun a_copy_under_another_number_does_not_hide_the_photo_when_the_numbers_are_recounted() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1,2")
        val first = assertNotNull(db.entryDao().getByLegacyId(1))
        db.entryDao().deletePermanently(first.id)
        db.entryDao().insertAll(listOf(first.copy(id = "other", legacyCreateDate = "2020-05-05 08:00:00")))
        mergeSecondFromOldBackup(db, "둘째", number = 9)
        countPhotosLikeThePreviousApp()

        runner(versionCode = 38).retryPartial(db)

        assertPhotoCame(db, "merged")
    }

    /** 옮긴 번호가 지난 결과와 맞으면, 같은 글이 다른 번호로 합쳐 왔어도 고친 둘째를 옮긴 일기로 세지 않음 */
    @Test
    fun a_copy_of_the_deleted_entry_does_not_make_an_edited_merge_ours() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1")
        val first = assertNotNull(db.entryDao().getByLegacyId(1))
        db.entryDao().deletePermanently(first.id)
        db.entryDao().insertAll(listOf(first.copy(id = "copy", legacyId = 9)))
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "합친 뒤 고친 둘째")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    /** 지난 결과도 옮긴 번호도 없으면 사진이 모자란 일기를 옮긴 일기로 확정하지 않음 */
    @Test
    fun an_edited_merge_does_not_hide_the_photo_when_the_report_is_broken() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "합친 뒤 고친 둘째")
        dir.write("files/migration/report.json", "{")

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    /** 2.8.0까지는 DB를 바꾸기 전에 번호를 적어, 바꾸지 못하고 꺼지면 들어간 적 없는 번호가 남음 */
    @Test
    fun a_number_that_never_reached_the_diary_does_not_hide_its_entry() = onPhoneWithoutNumbers { db ->
        dir.write("files/migration/moved-numbers.txt", "1,2")
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)

        runner(versionCode = 38).retryPartial(db)

        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    /** 옮긴 번호가 지난 결과와 맞으면 앱에서 뺀 사진도 뺀 그대로 둠 */
    @Test
    fun a_photo_removed_in_the_app_stays_removed() = onPhoneWithoutNumbers { db ->
        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        val second = assertNotNull(db.entryDao().getByLegacyId(2))
        db.mediaDao().deleteForEntry(second.id)
        edit(db, 2, "사진을 뺀 둘째")
        dir.fs.delete(paths.migrationDir / "moved-entries.txt")
        dir.write("files/migration/moved-numbers.txt", "1,2")
        val store = MigrationStateStore(dir.fs, paths.migrationDir)
        store.writeState(store.readState().copy(step = MigrationStep.PARTIAL))
        db.forgetTurns()

        assertEquals(PartialRetry.Added(0), runner(versionCode = 39).retryPartial(db))

        assertEquals(2, db.entryDao().countAll())
        assertTrue(db.mediaDao().forEntry(second.id).isEmpty())
    }

    private suspend fun MigrationEnv.assertPhotoCame(db: DiaryDatabase, entryId: String) {
        val photo = db.mediaDao().forEntry(entryId).single()
        assertEquals(MediaStatus.NORMAL.id, photo.status)
        assertContentEquals(png, dir.fs.read(paths.mediaDir / assertNotNull(photo.fileName)) { readByteArray() })
    }

    /** 지난 결과도 옮긴 번호도 없으면 고친 일기가 옮긴 것인지 합쳐 온 것인지 모름. 원래 글도 남김 */
    @Test
    fun both_texts_stay_when_the_report_is_broken() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")
        dir.write("files/migration/report.json", "{")

        runner(versionCode = 38).retryPartial(db)

        assertEquals(setOf("첫째", "고친 글", "둘째"), db.backupDao().allEntries().map { it.plainText }.toSet())
    }

    /** DB를 바꾼 뒤 공간이 차 결과도 번호도 못 적음. 그사이 합쳐 와 고친 둘째를 옮긴 일기로 되찾으면 원래 글이 빠짐 */
    @Test
    fun a_recovered_report_does_not_count_an_edited_merge_as_moved() = onPhoneWithoutNumbers { db ->
        mergeSecondFromOldBackup(db, "둘째")
        val path = (dir.root / "cache" / "b.png").toString()
        db.mediaDao().insertAll(listOf(MediaEntity("lost", "merged", 0, MediaStatus.MISSING.id, null, null, null, null, null, path, 1)))
        edit(db, 2, "합친 뒤 고친 둘째")
        val store = MigrationStateStore(dir.fs, paths.migrationDir)
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
        dir.fs.delete(paths.migrationDir / "report.json")

        assertIs<MigrationResult.Finished>(runner().run())
        assertEquals(MigrationStep.PARTIAL, runner().state().step)
        runner(versionCode = 38).retryPartial(db)

        assertEquals(setOf("첫째", "둘째", "합친 뒤 고친 둘째"), db.backupDao().allEntries().map { it.plainText }.toSet())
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
        countPhotosLikeThePreviousApp()

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
        assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
        assertEquals(1, assertNotNull(runner().report()).photosFound)
    }

    /** 2.8.0이 더 센 사진의 일기를 지워 까닭을 알 수 없어도, 못 옮긴 둘째는 들어옴 */
    @Test
    fun a_photo_count_nothing_explains_does_not_block_an_unread_entry() = onPhoneWithoutNumbers { db ->
        mergeFromOtherPhone(db, foundPhoto = false)
        countPhotosLikeThePreviousApp()

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))

        assertEquals(3, db.entryDao().countAll())
    }

    /** 관계없는 일기의 사진으로 사진 수가 설명돼도, 고친 둘째가 옮긴 일기라는 근거는 아님 */
    @Test
    fun a_photo_of_an_unrelated_entry_does_not_make_an_edited_merge_ours() = onPhoneWithoutNumbers { db ->
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
        mergeSecondFromOldBackup(db, "둘째")
        edit(db, 2, "합친 뒤 고친 둘째")
        mergeFromOtherPhone(db, foundPhoto = true)
        countPhotosLikeThePreviousApp(photos = 2)

        runner(versionCode = 38).retryPartial(db)

        assertPhotoCame(db, assertNotNull(db.entryDao().getByLegacyId(2)).id)
    }

    private fun MigrationEnv.countPhotosLikeThePreviousApp(photos: Int = 1) {
        val store = MigrationStateStore(dir.fs, paths.migrationDir)
        val report = assertNotNull(store.readReport())
        assertEquals(0, report.photosFound + report.photosMissing)
        store.writeReport(report.copy(photosFound = photos))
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

        val retried = runner(versionCode = 38, fileSystem = fullFor("moved-entries.new")).retryPartial(db)

        assertTrue(assertIs<PartialRetry.NoSpace>(retried).bytesShort > 0)
        assertEquals(1, db.entryDao().countAll())
    }

    /** 번호를 적지 못한 채 더하면 다음에 또 두 편이 됨. 적을 수 있을 때까지 미룸 */
    @Test
    fun nothing_is_added_until_the_numbers_can_be_written() = onPhoneWithoutNumbers { db ->
        edit(db, 1, "고친 글")

        assertFailsWith<IOException> { runner(versionCode = 38, fileSystem = fullFor("moved-entries.new")).retryPartial(db) }
        assertEquals(1, db.entryDao().countAll())
        assertEquals(MigrationStep.PARTIAL, runner().state().step)

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        assertEquals(2, db.entryDao().countAll())
    }
}
