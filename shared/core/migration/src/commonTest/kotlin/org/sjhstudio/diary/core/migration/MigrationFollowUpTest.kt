package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okio.IOException
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationState
import org.sjhstudio.diary.core.model.MigrationStep

class MigrationFollowUpTest {
    @Test
    fun follow_up_does_not_open_the_diary_database_before_migration() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00"))).close()
            val result = MigrationFollowUp(env.runner(), backgroundScope) { error("이전 전에는 일기 DB를 열지 않는다") }.run()
            assertEquals(FollowUpResult(), result)
            assertFalse(dir.fs.exists(env.paths.databasePath))
        }
    }

    @Test
    fun follow_up_finds_a_photo_that_came_back() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val later = dir.root / "cache" / "later.jpg"
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = "$later,"))).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.photo("later.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3))
                val followUp = MigrationFollowUp(env.runner(), backgroundScope) { db }
                assertEquals(FollowUpResult(entriesRecovered = 0, photosFound = 1), followUp.run())
                assertEquals(1, followUp.retries.value.finished, "열어 둔 결과 화면이 숫자를 다시 읽음")
            } finally {
                db.close()
            }
        }
    }

    /** 백업에서 와 기다리는 사진의 원본이 이 기기에 남아 있으면 기다리던 이름으로 둠. 일기에 잇는 것은 이어 받기 */
    @Test
    fun a_photo_waiting_from_a_backup_comes_back_from_its_old_place() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("a.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3))
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = "$photo"))).close()
            assertIs<MigrationResult.Finished>(env.runner().run())
            val db = env.open(env.paths.databasePath.toString())
            try {
                val entryId = requireNotNull(db.entryDao().getByLegacyId(1)).id
                val waiting = db.mediaDao().forEntry(entryId).single().copy(status = MediaStatus.PENDING.id)
                db.mediaDao().update(waiting)
                val file = env.paths.mediaDir / requireNotNull(waiting.fileName)
                dir.fs.delete(file)

                assertEquals(0, env.runner().recheckMissingPhotos(db))

                assertTrue(dir.fs.exists(file))
                assertEquals(waiting, db.mediaDao().forEntry(entryId).single())
            } finally {
                db.close()
            }
        }
    }

    /** 일부만 옮긴 기기에서 사진을 옮길 공간이 모자라면 조용히 0편으로 넘기지 않고 모자란 양을 알림 */
    @Test
    fun follow_up_reports_a_space_shortage_instead_of_nothing() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("b.png", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3))
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = (dir.root / "cache" / "a.png").toString()),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = photo.toString())
                )
            ).close()
            assertIs<MigrationResult.Finished>(env.runner(events = env.onVerifying { env.breakFingerprintOf(photo) }).run())
            env.restoreFingerprintOf(photo)
            env.photo("a.png", byteArrayOf(0x50, 0x4E, 0x47))
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.free = 0
                val result = MigrationFollowUp(env.runner(versionCode = 38), backgroundScope) { db }.run()

                assertEquals(0, result.entriesRecovered)
                assertTrue(result.bytesShort > 0)
                assertEquals(0, result.photosFound)
                assertEquals(1, db.entryDao().countAll())
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            } finally {
                db.close()
            }
        }
    }

    /** 찾는 동안 사용자가 바꾼 사진 순서를 옛 순서로 덮지 않음 */
    @Test
    fun found_photos_keep_the_order_changed_meanwhile() = runTest {
        twoLostPhotos { env, db, entryId ->
            val before = db.mediaDao().forEntry(entryId)
            db.draftDao().openEdit(entryId, 1L, db.entryDao(), db.mediaDao())
            var swapped = false
            env.runner(makeThumbnail = {
                if (!swapped) {
                    swapped = true
                    val (first, second) = before
                    db.mediaDao().deleteForEntry(entryId)
                    db.mediaDao().insertAll(listOf(second.copy(sortOrder = 0), first.copy(sortOrder = 1)))
                }
                true
            }).recheckMissingPhotos(db)
            val after = db.mediaDao().forEntry(entryId)
            assertEquals(before.map { it.id }.reversed(), after.map { it.id })
            assertEquals(after.map { it.fileName }, db.draftDao().media(entryId).map { it.fileName })
            assertTrue(after.all { it.status == MediaStatus.NORMAL.id && it.fileName != null })
        }
    }

    @Test
    fun a_failed_thumbnail_counts_separately_from_the_recovered_photo() = runTest {
        twoLostPhotos { env, db, entryId ->
            var made = 0
            val found = env.runner(makeThumbnail = { ++made != 1 }).recheckMissingPhotos(db)
            assertEquals(2, found)
            assertEquals(2, db.mediaDao().forEntry(entryId).count { it.status == MediaStatus.NORMAL.id })
            val report = checkNotNull(env.runner().report())
            assertEquals(2, report.photosFound)
            assertEquals(0, report.photosMissing)
            assertEquals(1, report.thumbnailsFailed)
        }
    }

    /** 합쳐 온 일기의 사진은 이전 결과에 없던 사진이라 사진 합계를 늘리지 않음 */
    @Test
    fun a_photo_outside_the_migration_does_not_change_the_total() = runTest {
        twoLostPhotos { env, db, _ ->
            val path = env.photo("merged.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 9))
            val merged = db.mediaDao().missingWithLegacyPath().first()
                .copy(id = "merged", sortOrder = 2, legacyPath = path.toString())
            db.mediaDao().insertAll(listOf(merged))

            assertEquals(3, env.runner().recheckMissingPhotos(db))
            val report = checkNotNull(env.runner().report())
            assertEquals(2, report.photosFound)
            assertEquals(0, report.photosMissing)
        }
    }

    /** 도중에 앱이 꺼져도 앞서 찾은 사진은 남음 */
    @Test
    fun photos_found_before_an_interruption_are_kept() = runTest {
        twoLostPhotos { env, db, entryId ->
            var made = 0
            assertFailsWith<CancellationException> {
                env.runner(makeThumbnail = { if (++made == 2) throw CancellationException("끊김") else true }).recheckMissingPhotos(db)
            }
            assertEquals(1, db.mediaDao().forEntry(entryId).count { it.status == MediaStatus.NORMAL.id })
            assertEquals(1, env.runner().report()?.photosFound)
        }
    }

    /** 이전 때 못 찾은 사진 두 장의 원본이 다시 나타난 일기 하나 */
    private suspend fun twoLostPhotos(check: suspend (MigrationEnv, DiaryDatabase, String) -> Unit) = TempDir().use { dir ->
        val env = MigrationEnv(dir)
        val paths = listOf("a.jpg", "b.jpg").map { dir.root / "cache" / it }
        val row = LegacyFixtures.Row("2024-01-01 10:00:00", picture = paths.joinToString("") { "$it," })
        LegacyFixtures.create(env.legacy.noteDb, listOf(row)).close()
        assertIs<MigrationResult.Finished>(env.runner().run())
        val db = env.open(env.paths.databasePath.toString())
        try {
            paths.forEachIndexed { index, path ->
                env.photo(path.name, byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), index.toByte()))
            }
            check(env, db, db.mediaDao().missingWithLegacyPath().first().entryId)
        } finally {
            db.close()
        }
    }

    /** 공간이 꽉 차 사진을 다시 찾지 못해도, 일기를 못 옮긴 까닭은 알려야 함 */
    @Test
    fun a_failed_photo_recheck_does_not_hide_the_shortage() = runTest {
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = MigrationStep.PARTIAL)

                override suspend fun retryPartial(db: DiaryDatabase): PartialRetry = PartialRetry.NoSpace(1_200)

                override suspend fun recheckMissingPhotos(db: DiaryDatabase): Int? = throw IOException("ENOSPC")
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                assertEquals(FollowUpResult(bytesShort = 1_200), MigrationFollowUp(migration, backgroundScope) { db }.run())
            } finally {
                db.close()
            }
        }
    }

    /** 못 옮긴 일기를 다시 읽지 못해도 사진은 다시 찾고, 열어 둔 결과 화면에 알림 */
    @Test
    fun a_failed_retry_does_not_stop_the_photo_recheck() = runTest {
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = MigrationStep.PARTIAL)

                override suspend fun retryPartial(db: DiaryDatabase): PartialRetry = throw IOException("EIO")

                override suspend fun recheckMissingPhotos(db: DiaryDatabase): Int = 1
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val followUp = MigrationFollowUp(migration, backgroundScope) { db }
                assertEquals(FollowUpResult(photosFound = 1), followUp.run())
                assertEquals(1, followUp.retries.value.finished)
            } finally {
                db.close()
            }
        }
    }

    /** 설정의 다시 시도는 화면을 떠나도 끝까지 돎. 도중에 끊기면 다시 옮길 일만 남음 */
    @Test
    fun deferred_retry_from_settings_finishes_after_leaving_the_screen() = runTest {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        var runs = 0
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult {
                    runs++
                    started.complete(Unit)
                    release.await()
                    finished.complete(Unit)
                    return MigrationResult.AlreadyFinished(MigrationState(step = MigrationStep.DONE))
                }
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                // 앱 범위는 시험이 끝날 때까지 살아 있음
                val followUp = MigrationFollowUp(migration, backgroundScope) { db }
                val screen = launch { followUp.retryDeferredNow() }
                started.await()

                screen.cancel()
                // 화면을 다시 열면 진행 중으로 보이고, 다시 눌러도 같은 작업을 기다림
                assertTrue(followUp.retries.value.running)
                val again = async { followUp.retryDeferredNow() }
                testScheduler.advanceUntilIdle()
                release.complete(Unit)
                finished.await()
                again.await()

                assertTrue(screen.isCancelled)
                assertEquals(1, runs)
                assertFalse(followUp.retries.value.running)
            } finally {
                db.close()
            }
        }
    }

    /** 앱을 열 때의 자동 재시도와 설정의 다시 시도는 같은 임시 DB를 쓰므로 하나만 돎 */
    @Test
    fun app_open_and_settings_retries_share_one_run() = runTest {
        val release = CompletableDeferred<Unit>()
        var runs = 0
        var step = MigrationStep.DEFERRED
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = step)

                override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult {
                    runs++
                    release.await()
                    step = MigrationStep.DONE
                    return MigrationResult.AlreadyFinished(MigrationState(step = step))
                }
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val followUp = MigrationFollowUp(migration, backgroundScope) { db }
                val opening = async { followUp.run() }
                // 앱 범위의 일은 advanceUntilIdle이 돌리지 않음
                testScheduler.runCurrent()
                assertTrue(followUp.retries.value.running)
                val settings = async { followUp.retryDeferredNow() }
                testScheduler.advanceUntilIdle()
                release.complete(Unit)
                opening.await()
                settings.await()
                assertEquals(1, runs)
            } finally {
                db.close()
            }
        }
    }

    /** 업데이트 직후가 아니라 앱 열기 작업이 아무것도 안 옮겼으면, 기다리던 설정의 다시 시도가 한 번 더 돎 */
    @Test
    fun settings_retry_runs_again_when_the_app_open_run_skipped() = runTest {
        val release = CompletableDeferred<Unit>()
        val kinds = mutableListOf<Boolean>()
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = MigrationStep.DEFERRED)

                override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult {
                    kinds += onlyAfterUpdate
                    if (onlyAfterUpdate) release.await()
                    return MigrationResult.AlreadyFinished(MigrationState(step = MigrationStep.DEFERRED))
                }
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val followUp = MigrationFollowUp(migration, backgroundScope) { db }
                val opening = async { followUp.run() }
                testScheduler.advanceUntilIdle()
                val settings = async { followUp.retryDeferredNow() }
                testScheduler.advanceUntilIdle()
                release.complete(Unit)
                opening.await()
                settings.await()
                assertEquals(listOf(true, false), kinds)
            } finally {
                db.close()
            }
        }
    }

    /** 옮기지 못한 까닭은 다음에 옮길 때까지 남음. 앱을 다시 열 때 옮기지 않고 지나간 것은 결과가 아님 */
    @Test
    fun the_last_failure_stays_until_the_next_real_try() = runTest {
        val full = MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, neededBytes = 1_200)
        val skipped = MigrationResult.AlreadyFinished(MigrationState(step = MigrationStep.DEFERRED))
        val results = ArrayDeque(listOf<() -> MigrationResult>({ full }, { skipped }, { throw IOException("EIO") }))
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = MigrationStep.DEFERRED)

                override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult = results.removeFirst()()
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                // 앱 범위처럼 하나가 실패해도 나머지는 살아 있음
                val app = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
                val followUp = MigrationFollowUp(migration, app) { db }
                followUp.retryDeferredNow()
                assertEquals(DeferredRetries(finished = 1, failure = full), followUp.retries.value)

                followUp.run()
                assertEquals(DeferredRetries(finished = 2, failure = full), followUp.retries.value)

                assertFailsWith<IOException> { followUp.retryDeferredNow() }
                assertEquals(MigrationFailureKind.UNKNOWN, followUp.retries.value.failure?.kind)
                assertFalse(followUp.retries.value.running)
            } finally {
                db.close()
            }
        }
    }

    /** 앱 열기 작업이 실제로 옮기다 실패했으면 그 실패를 그대로 받고 다시 돌지 않음 */
    @Test
    fun settings_retry_takes_the_app_open_failure_as_is() = runTest {
        val release = CompletableDeferred<Unit>()
        val kinds = mutableListOf<Boolean>()
        val failed = MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE)
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = MigrationStep.DEFERRED)

                override suspend fun retryDeferred(db: DiaryDatabase, onlyAfterUpdate: Boolean): MigrationResult {
                    kinds += onlyAfterUpdate
                    release.await()
                    return failed
                }
            }
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val followUp = MigrationFollowUp(migration, backgroundScope) { db }
                val opening = async { followUp.run() }
                testScheduler.advanceUntilIdle()
                val settings = async { followUp.retryDeferredNow() }
                testScheduler.advanceUntilIdle()
                release.complete(Unit)
                opening.await()
                assertEquals(failed, settings.await())
                assertEquals(listOf(true), kinds)
            } finally {
                db.close()
            }
        }
    }
}
