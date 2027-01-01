package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import org.sjhstudio.diary.core.model.MigrationStep

class MigrationCommitTest {
    /** 끝났다고 적지 못해 앱이 그대로 열림. 그 사이 고친 일기를 다음 실행이 지우면 안 됨 */
    @Test
    fun an_entry_edited_before_the_finish_was_recorded_survives() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            val entry = checkNotNull(db.entryDao().getByLegacyId(1))
            db.entryDao().update(entry.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>"))
            db.close()
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))

            env.runner().run()

            val again = env.open(env.paths.databasePath.toString())
            assertEquals(3, again.entryDao().countAll())
            assertEquals("고친 글", again.entryDao().get(entry.id)?.plainText)
            again.close()
        }
    }

    /** DB를 바꾼 직후 끊기고 원본까지 사라져도 결과를 적고 마무리함 */
    @Test
    fun a_commit_is_finished_even_if_the_originals_are_gone() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
            dir.fs.delete(env.paths.migrationDir / "report.json")
            dir.fs.delete(env.legacy.noteDb)

            assertTrue(env.runner().needsMigration())
            val result = assertIs<MigrationResult.Finished>(env.runner().run())

            assertEquals(3, result.report.entriesMigrated)
            assertFalse(env.runner().needsMigration())
        }
    }

    /** 빈 채 열렸던 옛 DB의 WAL이 남아 있으면 새 DB 위에 다시 적용될 수 있음 */
    @Test
    fun leftover_wal_of_the_old_empty_database_is_removed_before_the_swap() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            val wal = dir.write("databases/diary.db-wal", byteArrayOf(1, 2, 3))
            val shm = dir.write("databases/diary.db-shm", byteArrayOf(1, 2, 3))

            assertIs<MigrationResult.Finished>(env.runner().run())

            assertFalse(dir.fs.exists(wal))
            assertFalse(dir.fs.exists(shm))
            val db = env.open(env.paths.databasePath.toString())
            assertEquals(3, db.entryDao().countAll())
            db.close()
        }
    }

    /** 이름을 바꾼 뒤 끊긴 DB를 열지 못함. 일기가 있는지 모르니 지우지 않음 */
    @Test
    fun a_committed_database_that_cannot_be_opened_is_not_deleted() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))

            val result = env.runner(openDb = { error("열지 못함") }).run()

            assertIs<MigrationResult.Failed>(result)
            assertTrue(dir.fs.exists(env.paths.databasePath))
        }
    }

    /** DB를 바꾼 뒤 결과를 적지 못하면 미룬 이전이 됨. 그 뒤 고치고 삭제한 일기를 다시 옮기면 안 됨 */
    @Test
    fun entries_moved_before_the_report_failed_are_neither_doubled_nor_brought_back() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Failed>(env.runner(fileSystem = UnwritableReport(dir.fs)).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val edited = assertNotNull(db.entryDao().getByLegacyId(1))
                db.entryDao().update(edited.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>"))
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)

                assertIs<MigrationResult.Finished>(env.runner(versionCode = 38).retryDeferred(db))

                assertEquals(2, db.entryDao().countAll())
                assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
                assertNull(db.entryDao().getByLegacyId(2))
            } finally {
                db.close()
            }
        }
    }

    /** 다 옮긴 이전도 끝났다고 적기 전에 끊기면 삭제한 일기가 못 옮긴 일기로 세어져 업데이트 뒤 되살아남 */
    @Test
    fun an_entry_deleted_before_the_finish_was_recorded_stays_deleted() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)
            db.close()
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))

            env.runner().run()

            val again = env.open(env.paths.databasePath.toString())
            try {
                env.runner(versionCode = 38).retryPartial(again)
                assertEquals(2, again.entryDao().countAll())
                assertNull(again.entryDao().getByLegacyId(2))
            } finally {
                again.close()
            }
        }
    }

    /** 이전 결과(`report.json`)를 쓰지 못하는 저장소 */
    private class UnwritableReport(real: FileSystem) : ForwardingFileSystem(real) {
        override fun sink(file: Path, mustCreate: Boolean): Sink =
            if (file.name.startsWith("report")) throw IOException("EIO") else super.sink(file, mustCreate)
    }

    @Test
    fun an_interruption_before_replacing_an_empty_database_restarts_the_move() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(1)).close()
            dir.fs.createDirectories(env.paths.snapshotDir)
            dir.fs.copy(env.legacy.noteDb, env.paths.snapshotDir / env.legacy.noteDb.name)
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
            val db = env.open(env.paths.databasePath.toString())
            assertEquals(0, db.entryDao().countAll())
            db.close()

            val result = assertIs<MigrationResult.Finished>(env.runner().run())

            assertEquals(1, result.report.entriesMigrated)
        }
    }

    @Test
    fun a_missing_state_does_not_bring_back_deleted_entries() = verifyDeletion { dir, _ ->
        dir.fs.delete(dir.root / "files/migration/state.json")
    }

    @Test
    fun an_unknown_step_does_not_bring_back_deleted_entries() = verifyDeletion { dir, _ ->
        dir.write("files/migration/state.json", """{"version":1,"attempt":1,"step":"Unknown"}""")
    }

    @Test
    fun deleting_every_entry_before_the_final_state_is_recorded_is_permanent() = verifyDeletion { _, store ->
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
    }

    @Test
    fun an_open_failure_does_not_undo_the_commit() = verifyDeletion { dir, store ->
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
        val locked = MigrationEnv(dir).runner(openDb = { throw IOException("일시적으로 열지 못함") })
        assertIs<MigrationResult.Failed>(locked.run())
    }

    /** 실패 화면에서 새 일기부터 쓰기로 하면 다음에 켤 때 실패 화면이 다시 뜨지 않음 */
    @Test
    fun choosing_new_entries_after_an_open_failure_is_remembered() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
            val locked = env.runner(openDb = { throw IOException("열지 못함") })

            assertEquals(MigrationStep.COMMITTING, assertIs<MigrationResult.Failed>(locked.run()).step)
            // 다시 시도해도 처음부터 옮기지 않음
            assertEquals(MigrationStep.COMMITTING, assertIs<MigrationResult.Failed>(locked.run()).step)
            locked.defer()

            assertEquals(MigrationStep.DEFERRED, store.readState().step)
            assertIs<MigrationResult.AlreadyFinished>(locked.run())
        }
    }

    @Test
    fun a_commit_that_opens_on_the_next_try_finishes_without_moving_again() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
            assertIs<MigrationResult.Failed>(env.runner(openDb = { throw IOException("열지 못함") }).run())

            assertEquals(3, assertIs<MigrationResult.Finished>(env.runner().run()).report.entriesMigrated)
            assertEquals(MigrationStep.DONE, store.readState().step)
        }
    }

    @Test
    fun a_finished_report_survives_the_loss_of_the_numbers() = verifyDeletion { dir, store ->
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
        dir.fs.delete(dir.root / "files/migration/moved-entries.txt")
    }

    @Test
    fun a_finished_report_survives_an_empty_numbers_file() = verifyDeletion { dir, store ->
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
        dir.write("files/migration/moved-entries.txt", "")
    }

    @Test
    fun damaged_numbers_during_commit_do_not_restore_deleted_entries() = verifyDeletion { dir, store ->
        store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
        dir.write("files/migration/moved-entries.txt", "1x")
    }

    private fun verifyDeletion(change: suspend (TempDir, MigrationStateStore) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(1)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val path = env.paths.databasePath.toString()
            val db = env.open(path)
            try {
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
            } finally {
                db.close()
            }
            change(dir, MigrationStateStore(dir.fs, env.paths.migrationDir))

            env.runner().run()

            val again = env.open(path)
            try {
                env.runner().retryDeferred(again)
                assertEquals(0, again.entryDao().countAll())
                assertFalse(env.runner().needsMigration())
            } finally {
                again.close()
            }
        }
    }

    /** 결과 파일을 잠깐 읽지 못했을 뿐이면 다시 세어 덮지 않음. 그사이 지운 일기가 못 옮긴 일기로 바뀜 */
    @Test
    fun a_report_that_cannot_be_read_now_is_not_counted_again() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3)).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val store = MigrationStateStore(dir.fs, env.paths.migrationDir)
            val report = assertNotNull(store.readReport())
            store.writeState(store.readState().copy(step = MigrationStep.COMMITTING))
            val db = env.open(env.paths.databasePath.toString())
            db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(1)).id)
            db.close()

            env.runner(fileSystem = env.unreadable(env.paths.migrationDir / "report.json")).run()
            assertEquals(report, store.readReport())

            assertEquals(report, assertIs<MigrationResult.Finished>(env.runner().run()).report)
            assertEquals(MigrationStep.DONE, env.runner().state().step)
        }
    }
}
