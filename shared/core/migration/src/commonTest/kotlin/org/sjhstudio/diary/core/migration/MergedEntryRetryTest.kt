package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import okio.IOException
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DraftEntity
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationStep

/**
 * 이전을 미루거나 일부만 옮긴 뒤 다른 기기 백업을 합친 기기(`docs/migration.md` "미룬 이전과 합친 일기")
 * 번호가 겹쳐도 옛 일기를 건너뛰거나 합쳐 온 일기를 지우면 안 됨
 */
class MergedEntryRetryTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 9)

    /** 다른 기기에서 이전된 일기가 합쳐 옴. 같은 옛 번호를 들고 있어도 이 기기의 일기와는 다른 일기 */
    private fun MigrationEnv.mergedFromOtherPhone(legacyId: Int, createDate: String, text: String) = Entry(
        "other-$legacyId",
        LocalDate(2020, 5, 5),
        LocalTime(8, 0),
        "<p>$text</p>",
        text,
        null,
        null,
        null,
        false,
        clock.now(),
        clock.now(),
        legacyId = legacyId,
        legacyCreateDate = createDate
    )

    /** 일기 두 편을 이전하다 실패하고 "새 일기부터 쓰기"를 고른 기기 */
    private suspend fun MigrationEnv.deferredWithTwoOldEntries() {
        val picture = photo("a.jpg", jpeg)
        LegacyFixtures.create(
            legacy.noteDb,
            listOf(
                LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = picture.toString()),
                LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째")
            )
        ).close()
        assertIs<MigrationResult.Failed>(runner(events = failAtVerifying()).run())
        runner().defer()
    }

    /** 이전 뒤 완전히 삭제한 일기는 못 옮긴 일기가 아님. 다시 읽기가 되살리면 안 됨 */
    @Test
    fun partial_retry_does_not_bring_back_entries_deleted_for_good() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val healthy = dir.root / "healthy.db"
            LegacyFixtures.create(healthy, LegacyFixtures.manyRows(2_000, contentLength = 300)).close()
            dir.fs.createDirectories(env.legacy.noteDb.parent!!)
            dir.fs.copy(healthy, env.legacy.noteDb)
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            val first = assertIs<MigrationResult.Finished>(env.runner().run())
            assertEquals(MigrationOutcome.PARTIAL, first.report.outcome)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val deleted = assertNotNull(db.entryDao().getByLegacyId(1))
                db.entryDao().deletePermanently(deleted.id)
                dir.fs.delete(env.paths.snapshotDir / "note.db")
                dir.fs.copy(healthy, env.paths.snapshotDir / "note.db")

                val added = env.runner(versionCode = 38).retryPartial(db)

                assertEquals(PartialRetry.Added(first.report.entriesUnreadable), added)
                assertNull(db.entryDao().getByLegacyId(1))
                assertEquals(1_999, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    /** 옮긴 번호를 읽지 못한 것은 없는 것과 다름. 빈 값으로 보면 삭제한 일기가 되살아남 */
    @Test
    fun partial_retry_waits_when_the_moved_numbers_cannot_be_read() = runTest {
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
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(photo) }).run())
            env.restoreFingerprintOf(photo)
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
                val blocked = env.unreadable(env.paths.migrationDir / "moved-entries.txt")
                assertFailsWith<IOException> { env.runner(versionCode = 38, fileSystem = blocked).retryPartial(db) }
                val numbers = env.paths.migrationDir / "moved-entries.txt"
                val original = dir.fs.read(numbers) { readUtf8() }
                dir.fs.write(numbers) { writeUtf8("1x") }
                assertFailsWith<IOException> { env.runner(versionCode = 38).retryPartial(db) }
                dir.fs.write(numbers) {}
                assertFailsWith<IOException> { env.runner(versionCode = 38).retryPartial(db) }
                dir.fs.delete(numbers)
                assertFailsWith<IOException> { env.runner(versionCode = 38).retryPartial(db) }
                dir.fs.write(numbers) { writeUtf8(original) }

                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))
                assertNull(db.entryDao().getByLegacyId(1))
            } finally {
                db.close()
            }
        }
    }

    /** 2.8.0에서 일부만 옮긴 기기는 옮긴 번호가 예전 이름의 파일에 있음 */
    @Test
    fun numbers_recorded_by_the_previous_app_still_keep_deleted_entries_out() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("b.png", png)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = photo.toString()),
                    LegacyFixtures.Row("2024-01-03 10:00:00", contents = "셋째")
                )
            ).close()
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(photo) }).run())
            env.restoreFingerprintOf(photo)
            dir.fs.atomicMove(env.paths.migrationDir / "moved-entries.txt", env.paths.migrationDir / "moved-numbers.txt")
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)

                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))
                assertNull(db.entryDao().getByLegacyId(1))
                assertEquals(2, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    /** DB를 바꾸기 전에 끊긴 시도의 번호를 믿으면, 이번에 못 옮긴 일기를 삭제한 일기로 보고 다시 읽지 않음 */
    @Test
    fun numbers_left_by_an_unfinished_attempt_do_not_hide_an_entry() = runTest {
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
            dir.write("files/migration/moved-numbers.txt", "1,2")
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(photo) }).run())
            env.restoreFingerprintOf(photo)
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))
            } finally {
                db.close()
            }
        }
    }

    /** 끝난 이전의 상태 파일이 깨져도 미룬 이전으로 돌아가지 않음. 돌아가면 삭제한 일기까지 다시 옮김 */
    @Test
    fun a_broken_state_file_does_not_undo_a_finished_migration() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"))).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            dir.write("files/migration/state.json", "{\"step\":")

            assertFalse(env.runner().needsMigration())
            assertIs<MigrationResult.AlreadyFinished>(env.runner().run())

            assertEquals(MigrationStep.DONE, env.runner().state().step)
        }
    }

    @Test
    fun an_unwritten_deferral_preserves_a_draft_and_its_photo_without_saved_entries() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "옛 일기"))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            val draft = DraftEntity("new", "2026-01-01", "08:00", "임시 저장", null, null, null, false, false, 1)
            val photos = listOf(DraftMediaEntity("new", "a.jpg", "hash", 1, 1, 6, 0))
            val path = env.paths.databasePath.toString()
            val written = env.open(path)
            try {
                written.draftDao().upsert(draft)
                written.draftDao().insertMedia(photos)
            } finally {
                written.close()
            }

            env.runner().run()

            val db = env.open(path)
            try {
                assertEquals(draft, db.draftDao().get("new"))
                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                assertEquals(1, db.entryDao().countAll())
                assertEquals(draft, db.draftDao().get("new"))
                assertEquals(photos, db.draftDao().media("new"))
            } finally {
                db.close()
            }
        }
    }

    /** 공간이 차 미뤘다고 적지 못해도 앱은 열림. 그사이 쓴 일기를 새 DB로 덮으면 다 잃음 */
    @Test
    fun an_unwritten_deferral_does_not_replace_entries_written_since() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "옛 일기", picture = picture.toString()))
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            val mine = env.mergedFromOtherPhone(77, "2020-05-05 08:00:00", "새로 쓴 일기").copy(legacyId = null, legacyCreateDate = null)
            val written = env.open(env.paths.databasePath.toString())
            try {
                written.entryDao().insertAll(listOf(mine.asEntity()))
            } finally {
                written.close()
            }

            env.runner().run()

            assertEquals(MigrationStep.DEFERRED, env.runner().state().step)
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertEquals("새로 쓴 일기", db.entryDao().get(mine.id)?.plainText)
                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                assertEquals(2, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun deferred_retry_moves_old_entries_even_when_a_merged_entry_has_the_same_number() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2020-05-05 08:00:00", "다른 기기 일기")
                db.entryDao().insertAll(listOf(other.asEntity()))

                val result = assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))

                assertEquals(2, result.report.entriesMigrated)
                assertEquals(3, db.entryDao().countAll())
                assertEquals("첫째", db.entryDao().getByLegacyId(1)?.plainText)
                assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
                // 다른 기기 일기는 내용 그대로 남고 번호만 내줌
                val kept = assertNotNull(db.entryDao().get(other.id))
                assertEquals("다른 기기 일기", kept.plainText)
                assertNull(kept.legacyId)
                assertEquals("2020-05-05 08:00:00", kept.legacyCreateDate)
                assertEquals(1, result.report.photosFound)
            } finally {
                db.close()
            }
            assertEquals(MigrationStep.DONE, env.runner().state().step)
        }
    }

    /** 검증이 번호로 찾다가 다른 기기 일기를 지우면 안 됨 */
    @Test
    fun a_failed_check_during_a_deferred_retry_never_removes_a_merged_entry() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2020-05-05 08:00:00", "다른 기기 일기")
                db.entryDao().insertAll(listOf(other.asEntity()))

                env.breakFingerprints()
                env.runner().retryDeferred(db)

                assertEquals("다른 기기 일기", db.entryDao().get(other.id)?.plainText)
            } finally {
                db.close()
            }
        }
    }

    /** 앞선 시도가 읽었던 일기를 미룬 이전이 못 읽었을 때, 그 시도의 번호 때문에 삭제한 일기로 보지 않음 */
    @Test
    fun numbers_left_before_a_deferred_retry_do_not_hide_an_unreadable_entry() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val healthy = dir.root / "healthy.db"
            LegacyFixtures.create(healthy, LegacyFixtures.manyRows(500, contentLength = 300)).close()
            dir.fs.createDirectories(env.legacy.noteDb.parent!!)
            dir.fs.copy(healthy, env.legacy.noteDb)
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            dir.write("files/migration/moved-numbers.txt", (1..500).joinToString(","))
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                val left = 500 - db.entryDao().countAll()
                assertTrue(left > 0)

                dir.fs.copy(healthy, env.paths.snapshotDir / "note.db")
                assertEquals(PartialRetry.Added(left), env.runner(versionCode = 38).retryPartial(db))
            } finally {
                db.close()
            }
        }
    }

    /** 2.8.0은 번호를 적고 일기를 넣은 뒤 결과를 적기 전에 꺼질 수 있었음. 그 뒤 고친 일기가 하나 있는 기기 */
    private fun afterAnInterruptedRetry(check: suspend MigrationEnv.(DiaryDatabase) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val state = env.paths.migrationDir / "state.json"
            val deferred = dir.fs.read(state) { readUtf8() }
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                dir.fs.atomicMove(env.paths.migrationDir / "moved-entries.txt", env.paths.migrationDir / "moved-numbers.txt")
                dir.fs.write(state) { writeUtf8(deferred) }
                val moved = assertNotNull(db.entryDao().getByLegacyId(1))
                env.clock.advance(1.minutes)
                val now = env.clock.now().toEpochMilliseconds()
                db.backupDao().updateEntry(moved.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>", updatedAt = now))
                env.clock.advance(1.minutes)

                env.check(db)

                assertEquals(2, db.entryDao().countAll())
                assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun an_entry_edited_after_an_interrupted_deferred_retry_is_not_added_again() = afterAnInterruptedRetry { db ->
        assertIs<MigrationResult.Finished>(runner().retryDeferred(db))
    }

    /** 첫 시도가 번호를 적지 못하고 끝나도, 언제부터 고쳤는지 다음 시도가 잊지 않음 */
    @Test
    fun an_edited_entry_is_not_added_again_after_the_numbers_could_not_be_written() = afterAnInterruptedRetry { db ->
        assertIs<MigrationResult.Failed>(runner(fileSystem = fullFor("moved-entries.tmp")).retryDeferred(db))

        assertIs<MigrationResult.Finished>(runner().retryDeferred(db))
    }

    /** 앞서 뜬 사본이 깨졌어도 원본에서 다시 떠 확인함 */
    @Test
    fun an_edited_entry_is_not_added_again_when_the_old_copy_is_broken() = afterAnInterruptedRetry { db ->
        dir.write("files/legacy-snapshot/note.db", "깨진 사본")

        assertIs<MigrationResult.Finished>(runner().retryDeferred(db))
    }

    @Test
    fun a_different_number_does_not_stand_in_for_a_deleted_entry() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val healthy = dir.root / "healthy.db"
            val rows = LegacyFixtures.manyRows(500, contentLength = 300)
            LegacyFixtures.create(healthy, rows).close()
            dir.fs.createDirectories(env.legacy.noteDb.parent!!)
            dir.fs.copy(healthy, env.legacy.noteDb)
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            val readable = mutableSetOf<Int>()
            LegacyDbReader.open(env.legacy.noteDb.toString()).use { reader -> reader.readAll { readable += it.id.toInt() } }
            val number = (1..500).first { it !in readable }
            val missing = rows[number - 1]
            assertIs<MigrationResult.Finished>(env.runner().run())
            assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
                dir.fs.delete(env.paths.migrationDir / "moved-entries.txt")
                dir.fs.copy(healthy, env.paths.snapshotDir / "note.db")
                val same = env.mergedFromOtherPhone(777, missing.createDate, missing.contents)
                db.entryDao().insertAll(listOf(same.asEntity()))
                assertFailsWith<IOException> { env.runner(versionCode = 38).retryPartial(db) }
                assertNull(db.entryDao().getByLegacyId(1))
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun a_merged_number_does_not_hide_an_unreadable_entry_on_the_next_retry() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val healthy = dir.root / "healthy.db"
            val rows = LegacyFixtures.manyRows(500, contentLength = 300)
            LegacyFixtures.create(healthy, rows).close()
            dir.fs.createDirectories(env.legacy.noteDb.parent!!)
            dir.fs.copy(healthy, env.legacy.noteDb)
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            val readable = mutableSetOf<Int>()
            LegacyDbReader.open(env.legacy.noteDb.toString()).use { reader -> reader.readAll { readable += it.id.toInt() } }
            val number = (1..500).first { it !in readable }
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(number, "1999-05-05 08:00:00", "다른 기기 일기")
                val first = rows.first()
                val same = env.mergedFromOtherPhone(1, first.createDate, first.contents)
                db.entryDao().insertAll(listOf(other.asEntity(), same.asEntity()))
                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)

                db.entryDao().deletePermanently(same.id)
                dir.fs.copy(healthy, env.paths.snapshotDir / "note.db")
                assertEquals(PartialRetry.Added(500 - readable.size), env.runner(versionCode = 38).retryPartial(db))
                assertEquals(500, db.entryDao().countAll())
                assertNull(db.entryDao().getByLegacyId(1))
                assertNull(db.entryDao().get(other.id)?.legacyId)
                assertNotNull(db.entryDao().getByLegacyId(number))
            } finally {
                db.close()
            }
        }
    }

    /** 같은 옛 기록을 나눠 가진 두 기기: 같은 시각, 같은 글이면 같은 일기라 두 번 넣지 않음 */
    @Test
    fun deferred_retry_does_not_add_what_a_merged_backup_already_brought() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2024-01-01 10:00:00", "첫째")
                val renumbered = env.mergedFromOtherPhone(7, "2024-01-02 10:00:00", "둘째")
                db.entryDao().insertAll(listOf(other.asEntity(), renumbered.asEntity()))

                val result = assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))

                assertEquals(2, db.entryDao().countAll())
                assertEquals(0, result.report.entriesMigrated)
                assertEquals(1, db.mediaDao().forEntry(other.id).size)
            } finally {
                db.close()
            }
            assertEquals(MigrationStep.DONE, env.runner().state().step)
        }
    }

    /** 공간이 부족해 한 번 멈췄어도, 합친 백업으로 이미 보이던 일기를 이번에 옮겼다고 알리지 않음 */
    @Test
    fun the_notice_counts_only_what_this_retry_added() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(7, "2024-01-02 10:00:00", "둘째").asEntity()))
                env.free = 1
                val followUp = MigrationFollowUp(env.runner(versionCode = 38), backgroundScope) { db }
                assertTrue(followUp.run().bytesShort > 0)
                env.free = Long.MAX_VALUE

                assertEquals(1, followUp.run().entriesRecovered)
                assertEquals(2, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    /** 같은 옛 일기를 다른 기기에서 고쳤으면 어느 쪽 글도 잃지 않음 */
    @Test
    fun deferred_retry_keeps_both_when_the_merged_entry_was_edited_elsewhere() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2024-01-01 10:00:00", "다른 기기에서 고친 글")
                db.entryDao().insertAll(listOf(other.asEntity()))

                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))

                assertEquals(3, db.entryDao().countAll())
                assertEquals("다른 기기에서 고친 글", db.entryDao().get(other.id)?.plainText)
                assertEquals("첫째", db.entryDao().getByLegacyId(1)?.plainText)
            } finally {
                db.close()
            }
        }
    }

    /** 일부만 옮긴 기기에서도 번호가 같다고 빠진 일기를 옮긴 일기로 치지 않음. 사용자가 고친 일기는 다시 넣지 않음 */
    @Test
    fun partial_retry_tells_a_merged_entry_from_an_edited_one() = checkPartialRetry("2020-05-05 08:00:00")

    @Test
    fun partial_retry_keeps_different_text_at_the_same_second_and_number() = checkPartialRetry("2024-01-02 10:00:00")

    private fun checkPartialRetry(otherTime: String) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val first = env.photo("a.jpg", jpeg)
            val second = env.photo("b.png", png)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = first.toString()),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = second.toString())
                )
            ).close()
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(second) }).run())
            assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            env.restoreFingerprintOf(second)

            val db = env.open(env.paths.databasePath.toString())
            try {
                val moved = assertNotNull(db.entryDao().getByLegacyId(1))
                db.entryDao().insertAll(listOf(env.mergedFromOtherPhone(2, otherTime, "다른 기기 일기").asEntity()))
                db.backupDao().updateEntry(moved.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>"))

                // 공간이 모자라면 아무것도 더하지 않고 얼마나 모자란지 알림. 상태를 두어 다음에 다시 읽음
                env.free = 0
                val short = assertIs<PartialRetry.NoSpace>(env.runner(versionCode = 38).retryPartial(db))
                assertTrue(short.bytesShort > 0)
                assertEquals(2, db.entryDao().countAll())
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
                env.free = Long.MAX_VALUE
                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))

                assertEquals(3, db.entryDao().countAll())
                assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
                assertEquals("둘째", db.entryDao().getByLegacyId(2)?.plainText)
            } finally {
                db.close()
            }
            assertEquals(MigrationStep.DONE, env.runner().state().step)
        }
    }

    /** 사진을 복사하는 사이에 합치기가 같은 번호의 일기를 넣음. 번호로 검증하면 합쳐 온 일기를 지움 */
    @Test
    fun an_entry_merged_while_photos_are_copied_is_not_deleted() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "옛 일기", picture = picture.toString()))
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2020-05-05 08:00:00", "다른 기기 일기")
                val mergeMeanwhile: suspend (okio.Path) -> Boolean = {
                    if (db.entryDao().get(other.id) == null) db.entryDao().insertAll(listOf(other.asEntity()))
                    true
                }

                assertIs<MigrationResult.Finished>(env.runner(makeThumbnail = mergeMeanwhile).retryDeferred(db))

                assertEquals("다른 기기 일기", db.entryDao().get(other.id)?.plainText)
                assertEquals("옛 일기", db.entryDao().getByLegacyId(1)?.plainText)
                assertEquals(2, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun the_same_entry_merged_during_a_retry_is_not_duplicated() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "옛 일기", picture = picture.toString()))
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "2024-01-01 10:00:00", "옛 일기")
                val mergeMeanwhile: suspend (okio.Path) -> Boolean = {
                    if (db.entryDao().get(other.id) == null) db.entryDao().insertAll(listOf(other.asEntity()))
                    true
                }

                assertIs<MigrationResult.Finished>(env.runner(makeThumbnail = mergeMeanwhile).retryDeferred(db))

                assertEquals("옛 일기", db.entryDao().get(other.id)?.plainText)
                assertEquals("옛 일기", db.entryDao().getByLegacyId(1)?.plainText)
                assertEquals(1, db.entryDao().countAll())
                assertEquals(1, db.mediaDao().forEntry(other.id).size)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun retry_compares_minutes_when_the_merged_entry_has_no_original_time() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val other = env.mergedFromOtherPhone(1, "unused", "첫째").asEntity()
                    .copy(legacyId = null, legacyCreateDate = null, date = "2024-01-01", time = "10:00")
                db.entryDao().insertAll(listOf(other))

                val result = assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))

                assertEquals(2, db.entryDao().countAll())
                assertEquals(1, result.report.entriesMigrated)
                assertEquals(1, db.mediaDao().forEntry(other.id).size)
                assertTrue(other.updatedAt != db.entryDao().get(other.id)?.updatedAt)
            } finally {
                db.close()
            }
        }
    }
}
