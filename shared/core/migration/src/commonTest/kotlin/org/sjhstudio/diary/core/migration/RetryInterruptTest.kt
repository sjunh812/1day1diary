package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.model.MigrationStep

/**
 * 미룬 이전을 다시 하다 끊기거나 겹친 때(`docs/migration.md` "미룬 이전과 합친 일기")
 * 검증하지 않은 줄을 옮긴 일기로 치거나 같은 일기를 두 번 넣으면 안 됨
 */
class RetryInterruptTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)

    /** 사진이 든 옛 일기 [count]편을 이전하다 실패하고 "새 일기부터 쓰기"를 고른 기기 */
    private suspend fun MigrationEnv.deferredWith(count: Int) {
        val picture = photo("a.jpg", jpeg)
        LegacyFixtures.create(legacy.noteDb, LegacyFixtures.manyRows(count).map { it.copy(picture = "$picture,") }).close()
        assertIs<MigrationResult.Failed>(runner(events = failAtVerifying()).run())
        runner().defer()
    }

    /** 일기를 일기 DB에 넣은 뒤, 결과를 적기 전에 끊김 */
    private suspend fun MigrationEnv.cutAfterAdding(
        db: DiaryDatabase,
        fileSystem: FileSystem = dir.fs,
        versionCode: Int = 37,
        retry: suspend (MigrationRunner) -> Unit = { it.retryDeferred(db) }
    ) = coroutineScope {
        val added = CompletableDeferred<Unit>()
        val job = launch {
            val runner = runner(
                fileSystem = fileSystem,
                versionCode = versionCode,
                arriving = {
                    it()
                    added.complete(Unit)
                    awaitCancellation()
                }
            )
            retry(runner)
        }
        added.await()
        job.cancelAndJoin()
    }

    /** 첫 묶음을 쓴 뒤 두 번째 묶음에서 끊김. 다음 다시 시도가 끊긴 묶음까지 다시 옮겨 검증해야 함 */
    @Test
    fun an_interrupted_deferred_retry_does_not_count_unverified_rows_as_moved() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWith(250)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val secondChunk = CompletableDeferred<Unit>()
                var chunks = 0
                val stopAtSecondChunk: suspend (Path) -> Boolean = {
                    if (++chunks == 2) {
                        secondChunk.complete(Unit)
                        awaitCancellation()
                    }
                    true
                }
                val job = launch { env.runner(makeThumbnail = stopAtSecondChunk).retryDeferred(db) }
                secondChunk.await()
                job.cancel()
                job.join()

                // 검증 전에 끊겼으니 일기 DB에는 아무것도 들어가지 않음
                assertEquals(0, db.entryDao().countAll())
                assertEquals(MigrationStep.DEFERRED, env.runner().state().step)

                val result = assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                assertEquals(250, result.report.entriesMigrated)
                assertEquals(250, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    /**
     * 일기를 넣은 뒤 배지를 다시 세다 앱이 꺼짐
     * 이전은 끝나지 않은 채로 남지만 그 일기는 이미 사용자가 고치고 지울 수 있음
     */
    @Test
    fun entries_added_before_a_cut_are_neither_doubled_nor_brought_back() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWith(3)
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.cutAfterAdding(db)
                assertEquals(MigrationStep.DEFERRED, env.runner().state().step)
                val edited = assertNotNull(db.entryDao().getByLegacyId(1))
                db.entryDao().update(edited.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>"))
                db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)

                val result = assertIs<MigrationResult.Finished>(env.runner(versionCode = 39).retryDeferred(db))

                assertEquals(2, db.entryDao().countAll())
                assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
                assertNull(db.entryDao().getByLegacyId(2))
                // 끊기기 전에 옮긴 일기와 사진도 결과에 나옴
                assertEquals(3, result.report.entriesMigrated)
                assertEquals(3, result.report.photosFound)
            } finally {
                db.close()
            }
        }
    }

    /** 끊기기 전에 넣은 일기가 있으면, 남은 한 편이 다시 빠져도 한 편도 못 옮긴 것이 아님 */
    @Test
    fun one_bad_entry_left_after_a_cut_ends_as_partly_moved() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val bad = env.photo("b.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = "$bad,")
                )
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val disk = WrongPhotoRecord(dir.fs, env.paths.photosJson, env.sha(bad))
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.cutAfterAdding(db, disk)
                assertEquals(1, db.entryDao().countAll())

                val result = assertIs<MigrationResult.Finished>(env.runner(fileSystem = disk).retryDeferred(db))

                assertEquals(1 to 1, result.report.entriesMigrated to result.report.entriesUnreadable)
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            } finally {
                db.close()
            }
        }
    }

    /** 일부만 옮긴 기기에서 빠진 일기를 넣고 끊겨도, 다음 결과에 옮긴 일기로 셈 */
    @Test
    fun an_entry_added_before_a_cut_is_counted_in_the_next_report() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val bad = env.photo("b.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = "$bad,")
                )
            ).close()
            val first = assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(bad) }).run())
            assertEquals(1 to 1, first.report.entriesMigrated to first.report.entriesUnreadable)
            env.restoreFingerprintOf(bad)
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.cutAfterAdding(db, versionCode = 38) { it.retryPartial(db) }
                assertEquals(2, db.entryDao().countAll())

                env.runner(versionCode = 38).retryPartial(db)

                val report = assertNotNull(env.runner().report())
                assertEquals(Triple(2, 2, 0), Triple(report.entriesTotal, report.entriesMigrated, report.entriesUnreadable))
                assertEquals(1, report.photosFound)
            } finally {
                db.close()
            }
        }
    }

    /** 2.8.0까지는 다시 찾은 사진을 사진 목록에 적지 않음. 일기에 보이는 사진을 찾지 못한 사진으로 세면 안 됨 */
    @Test
    fun photos_found_again_by_an_older_app_stay_found_in_the_next_report() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val late = env.photo("a.jpg", jpeg)
            val bad = env.photo("b.jpg", jpeg + 4)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = "$late,"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = "$bad,")
                )
            ).close()
            dir.fs.delete(late)
            val first = assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(bad) }).run())
            assertEquals(1, first.report.photosMissing)
            env.restoreFingerprintOf(bad)
            val listed = dir.fs.read(env.paths.photosJson) { readUtf8() }
            env.photo("a.jpg", jpeg)
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertEquals(1, env.runner().recheckMissingPhotos(db))
                dir.fs.write(env.paths.photosJson) { writeUtf8(listed) }

                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))

                val report = assertNotNull(env.runner().report())
                assertEquals(2 to 0, report.photosFound to report.photosMissing)
            } finally {
                db.close()
            }
        }
    }

    /** 번호 없이 넣으면 다음에 고친 일기를 한 번 더 넣고 삭제한 일기를 되살림 */
    @Test
    fun entries_are_not_added_when_their_numbers_cannot_be_kept() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWith(3)
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertIs<MigrationResult.Failed>(env.runner(fileSystem = UnwritableNumbers(dir.fs)).retryDeferred(db))
                assertEquals(0, db.entryDao().countAll())

                assertIs<MigrationResult.Finished>(env.runner().retryDeferred(db))
                assertEquals(3, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }

    /** 사진 목록([list])에서 [sha]를 늘 다르게 읽어, 그 사진이 든 일기가 검증에서 빠지는 저장소 */
    private class WrongPhotoRecord(real: FileSystem, private val list: Path, private val sha: String) : ForwardingFileSystem(real) {
        override fun source(file: Path): Source {
            val source = super.source(file)
            if (file != list) return source
            val text = source.buffer().use { it.readUtf8() }
            return Buffer().writeUtf8(text.replace(sha, "0".repeat(sha.length)))
        }
    }

    /** 옮긴 번호(`moved-entries.txt`)를 쓰지 못하는 저장소 */
    private class UnwritableNumbers(real: FileSystem) : ForwardingFileSystem(real) {
        override fun sink(file: Path, mustCreate: Boolean): Sink =
            if (file.name.startsWith("moved-")) throw IOException("ENOSPC") else super.sink(file, mustCreate)
    }

    /** 앱을 열 때의 후속 작업과 설정의 다시 시도가 겹쳐도 한 번만 넣음 */
    @Test
    fun two_deferred_retries_at_once_add_each_entry_once() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWith(40)
            val migration = OneAtATimeMigration(env.runner())
            val db = env.open(env.paths.databasePath.toString())
            try {
                val results =
                    coroutineScope {
                        listOf(async { migration.retryDeferred(db, onlyAfterUpdate = false) }, async { migration.retryDeferred(db) })
                            .awaitAll()
                    }

                assertEquals(1, results.count { it is MigrationResult.Finished })
                assertEquals(1, results.count { it is MigrationResult.AlreadyFinished })
                assertEquals(40, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }
}
