package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationStep

/** 끝나지 못한 이전이 다음 기회와 사진 사본을 잃지 않는지 */
class MigrationRetryStateTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)

    /** 다시 읽기가 끝나지 못하면 같은 버전에서 다음에 켤 때 다시 읽음 */
    @Test
    fun a_partial_retry_that_did_not_finish_runs_again_on_the_same_version() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val healthy = dir.root / "healthy.db"
            LegacyFixtures.create(healthy, LegacyFixtures.manyRows(2_000, contentLength = 300)).close()
            dir.fs.createDirectories(env.legacy.noteDb.parent!!)
            dir.fs.copy(healthy, env.legacy.noteDb)
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            val first = assertIs<MigrationResult.Finished>(env.runner().run())
            assertEquals(MigrationOutcome.PARTIAL, first.report.outcome)
            val snapshot = env.paths.snapshotDir / "note.db"
            val db = env.open(env.paths.databasePath.toString())
            try {
                val original = dir.root / "original.db"
                dir.fs.atomicMove(env.legacy.noteDb, original)
                LegacyFixtures.corruptHeader(snapshot)
                assertEquals(PartialRetry.Added(0), env.runner(versionCode = 38).retryPartial(db))
                assertEquals(PartialRetry.Added(0), env.runner(versionCode = 38).retryPartial(db))
                assertEquals(MigrationStep.PARTIAL, env.runner().state().step)

                dir.fs.atomicMove(original, env.legacy.noteDb)
                env.nowReads(healthy)
                assertEquals(PartialRetry.Added(first.report.entriesUnreadable), env.runner(versionCode = 38).retryPartial(db))
                assertEquals(2_000, db.entryDao().countAll())
                assertNull(env.runner(versionCode = 38).retryPartial(db))
            } finally {
                db.close()
            }
        }
    }

    /** 원본 없이 사본만 사라지거나 줄었으면 끝났다고 하지 않고, 다음 업데이트에서 다시 봄 */
    @Test
    fun a_lost_or_shrunken_copy_without_the_original_never_finishes() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(2_000, contentLength = 300)).close()
            LegacyFixtures.corruptMiddlePages(env.legacy.noteDb)
            val first = assertIs<MigrationResult.Finished>(env.runner().run()).report
            val snapshot = env.paths.snapshotDir / "note.db"
            dir.fs.delete(env.legacy.noteDb)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val damages =
                    listOf<() -> Unit>(
                        {},
                        { dir.fs.write(snapshot) {} },
                        { LegacyFixtures.create(snapshot, LegacyFixtures.manyRows(1)).close() }
                    )
                damages.forEachIndexed { index, damage ->
                    dir.fs.delete(snapshot, mustExist = false)
                    damage()
                    assertEquals(PartialRetry.Added(0), env.runner(versionCode = 38 + index).retryPartial(db), "손상 $index")
                    assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
                    assertEquals(first.copy(unsure = true), env.runner().report())
                }
            } finally {
                db.close()
            }
        }
    }

    /** 실패한 채 앱이 열려도 옮겨 둔 사진 사본을 정리가 지우면 안 됨 */
    @Test
    fun a_failed_migration_keeps_photo_copies() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = picture.toString()))
            ).close()

            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())

            assertEquals(MigrationStep.FAILED, env.runner().state().step)
            assertTrue(env.runner().keepsPhotoCopies())
        }
    }

    /** 상태 파일을 읽지 못한 것은 이전이 없던 것과 다름. 아직 쓸 사본을 지우면 안 됨 */
    @Test
    fun an_unreadable_state_keeps_photo_copies() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            assertFalse(env.runner().keepsPhotoCopies())

            dir.write("files/migration/state.json", "{\"step\":")

            assertTrue(env.runner().keepsPhotoCopies())
        }
    }

    /** 검증할 때 읽히지 않은 사본은 멀쩡할 수 있음. 캐시 원본까지 사라졌으면 그 사본이 마지막 한 장 */
    @Test
    fun a_photo_that_could_not_be_read_comes_back_from_its_copy() = withPhoto { env, picture, copy ->
        val gone = env.onVerifying { env.dir.fs.delete(picture) }
        val finished = env.runner(events = gone, fileSystem = env.unreadable(copy)).run()
        assertEquals(1, assertIs<MigrationResult.Finished>(finished).report.photosMissing)

        env.withDiary { db ->
            assertEquals(0, env.runner(fileSystem = env.unreadable(copy)).recheckMissingPhotos(db))
            assertTrue(env.runner().keepsPhotoCopies(), "다시 볼 때까지 정리가 사본을 지우면 안 됨")

            env.clock.advance(24.hours)
            assertEquals(1, env.runner().recheckMissingPhotos(db))
            assertTrue(db.mediaDao().missingWithLegacyPath().isEmpty())
            assertFalse(env.runner().keepsPhotoCopies())
        }
    }

    /** 다시 옮길 때도 읽히지 않으면 앞선 시도가 적은 해시를 잊지 않음 */
    @Test
    fun a_retry_that_cannot_read_the_copy_remembers_it() = withPhoto { env, picture, copy ->
        assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
        env.dir.fs.delete(picture)

        val finished = env.runner(fileSystem = env.unreadable(copy)).run()
        assertEquals(1, assertIs<MigrationResult.Finished>(finished).report.photosMissing)

        assertTrue(env.runner().keepsPhotoCopies())
        env.withDiary { db -> assertEquals(1, env.runner().recheckMissingPhotos(db)) }
    }

    /** 읽히는데 내용이 다른 사본은 돌아오지 않음. 계속 기다리면 사진 정리가 영영 멈춤 */
    @Test
    fun a_broken_copy_is_not_waited_for() = withPhoto { env, picture, copy ->
        val broken =
            env.onVerifying {
                env.dir.fs.write(copy) { writeUtf8("깨진 내용") }
                env.dir.fs.delete(picture)
            }
        assertIs<MigrationResult.Finished>(env.runner(events = broken).run())

        env.withDiary { db -> assertEquals(0, env.runner().recheckMissingPhotos(db)) }

        assertFalse(env.runner().keepsPhotoCopies())
    }

    /** 그 일기를 완전히 삭제했으면 사본도 기다리지 않음 */
    @Test
    fun a_copy_of_a_deleted_entry_is_not_waited_for() = withPhoto { env, picture, copy ->
        val gone = env.onVerifying { env.dir.fs.delete(picture) }
        assertIs<MigrationResult.Finished>(env.runner(events = gone, fileSystem = env.unreadable(copy)).run())

        env.withDiary { db ->
            db.entryDao().deletePermanently(db.mediaDao().missingWithLegacyPath().single().entryId)
            assertEquals(0, env.runner().recheckMissingPhotos(db))
        }

        assertFalse(env.runner().keepsPhotoCopies())
    }

    /** 일부만 옮긴 기기에서는 아직 못 옮긴 일기의 사본일 수 있음. 다시 찾기가 잊으면 앱 업데이트 뒤 사진 없이 옮겨짐 */
    @Test
    fun the_recheck_remembers_copies_of_entries_not_moved_yet() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val lost = env.photo("a.jpg", jpeg)
            val other = env.photo("b.jpg", jpeg + 4.toByte())
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(
                    LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째"),
                    LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째", picture = "$lost,$other,")
                )
            ).close()
            val copy = env.paths.mediaDir / "${env.sha(lost)}.jpg"
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            dir.fs.delete(lost)
            val broken = env.onVerifying { env.breakFingerprintOf(other) }
            val partial = assertIs<MigrationResult.Finished>(env.runner(events = broken, fileSystem = env.unreadable(copy)).run())
            assertEquals(1, partial.report.entriesUnreadable)
            env.restoreFingerprintOf(other)

            env.withDiary { db ->
                env.runner().recheckMissingPhotos(db)

                assertEquals(PartialRetry.Added(1), env.runner(versionCode = 38).retryPartial(db))
                assertTrue(db.mediaDao().missingWithLegacyPath().isEmpty())
            }
        }
    }

    /** 사진 목록을 읽지 못했다고 빈 목록으로 덮으면, 원본이 사라진 사진의 사본을 잊음 */
    @Test
    fun a_retry_that_cannot_read_the_photo_list_stops_and_keeps_it() = withPhoto { env, picture, _ ->
        assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
        env.dir.fs.delete(picture)

        assertIs<MigrationResult.Failed>(env.runner(fileSystem = env.unreadable(env.paths.photosJson)).run())

        assertEquals(1, assertIs<MigrationResult.Finished>(env.runner().run()).report.photosFound)
    }

    /** 내용이 깨진 목록은 다시 읽어도 같음. 이전도 사진 정리도 막지 않음 */
    @Test
    fun a_broken_photo_list_stops_nothing() = withPhoto { env, _, _ ->
        assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
        env.dir.fs.write(env.paths.photosJson) { writeUtf8("[{\"path\":") }

        assertEquals(1, assertIs<MigrationResult.Finished>(env.runner().run()).report.photosFound)

        env.dir.fs.write(env.paths.photosJson) { writeUtf8("[{\"path\":") }
        assertFalse(env.runner().keepsPhotoCopies())
    }

    /** 앞당겼던 기기 시각을 되돌려도 그날까지 기다리지 않음 */
    @Test
    fun a_clock_set_back_does_not_stop_the_photo_recheck() = withPhoto { env, picture, _ ->
        env.dir.fs.delete(picture)
        assertIs<MigrationResult.Finished>(env.runner().run())
        val today = env.clock.now()

        env.withDiary { db ->
            env.clock.setWallClock(today + 300.days)
            assertEquals(0, env.runner().recheckMissingPhotos(db))
            env.clock.setWallClock(today)
            env.photo("a.jpg", jpeg)
            assertEquals(1, env.runner().recheckMissingPhotos(db))
        }
    }

    /** 사진 한 장이 든 옛 일기. [check]에 원본 경로와 옮긴 사본 경로를 넘김 */
    private fun withPhoto(check: suspend (MigrationEnv, Path, Path) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = "$picture,"))).close()
            check(env, picture, env.paths.mediaDir / "${env.sha(picture)}.jpg")
        }
    }

    private suspend fun MigrationEnv.withDiary(block: suspend (DiaryDatabase) -> Unit) {
        val db = open(paths.databasePath.toString())
        try {
            block(db)
        } finally {
            db.close()
        }
    }

    /** 공간은 비우면 되는 일이라 다음 업데이트까지 기다리지 않고 앱을 다시 열 때 옮김 */
    @Test
    fun a_deferred_retry_without_space_runs_again_at_the_next_start() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00"))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.free = 0
                val full = assertIs<MigrationResult.Failed>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))
                assertEquals(MigrationFailureKind.NO_SPACE, full.kind)

                env.free = Long.MAX_VALUE
                assertIs<MigrationResult.Finished>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))
            } finally {
                db.close()
            }
        }
    }

    /**
     * 사본을 뜨다 공간이 바닥나도 "공간이 부족했다"는 적어야 함
     * 적지 못하면 공간을 비워도 앱을 업데이트할 때까지 옮기지 않음
     */
    @Test
    fun a_disk_filled_by_the_snapshot_still_remembers_to_try_again() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00"))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            dir.fs.delete(env.paths.snapshotDir / env.legacy.noteDb.name)
            env.withDiary { db ->
                val disk = NearlyFullDisk(dir.fs, room = 4_096L) { env.free = 0 }
                val full = env.runner(versionCode = 38, fileSystem = disk)
                assertEquals(MigrationFailureKind.NO_SPACE, assertIs<MigrationResult.Failed>(full.retryDeferred(db, true)).kind)

                env.free = Long.MAX_VALUE
                assertIs<MigrationResult.Finished>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))
            }
        }
    }

    /** 공간이 모자라면 사본부터 떠서 남은 자리를 더 채우지 않음 */
    @Test
    fun a_deferred_retry_checks_the_space_before_copying() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00"))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            val copy = env.paths.snapshotDir / env.legacy.noteDb.name
            dir.fs.delete(copy)
            env.withDiary { db ->
                env.free = 1
                val failed = assertIs<MigrationResult.Failed>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))

                assertEquals(MigrationFailureKind.NO_SPACE, failed.kind)
                assertFalse(dir.fs.exists(copy))
            }
        }
    }

    /** 원본을 복사할 자리만 알리면, 그만큼 비운 뒤에 사진 때문에 또 모자란다고 알리게 됨 */
    @Test
    fun a_deferred_retry_counts_the_photos_it_already_knows() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("a.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1))
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = photo.toString()))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.runner().defer()
            env.withDiary { db ->
                env.free = 1
                val first = assertIs<MigrationResult.Failed>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))
                env.free += assertNotNull(first.neededBytes)
                assertIs<MigrationResult.Finished>(env.runner(versionCode = 38).retryDeferred(db, onlyAfterUpdate = true))
            }
        }
    }

    /** 앞선 시도의 사본이 있으면 사진까지 한 번에 알림. 원본만 셈하면 비운 뒤에 또 모자란다고 하게 됨 */
    @Test
    fun a_second_try_asks_for_all_the_space_at_once() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val photo = env.photo("a.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1))
            LegacyFixtures.create(env.legacy.noteDb, listOf(LegacyFixtures.Row("2024-01-01 10:00:00", picture = "$photo,"))).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            env.free = 1

            env.free += assertNotNull(assertIs<MigrationResult.Failed>(env.runner().run()).neededBytes)

            assertIs<MigrationResult.Finished>(env.runner().run())
        }
    }

    /** 임시 파일이 [room]바이트를 넘으면 공간 부족. 지운 만큼은 다시 쓸 수 있음 */
    private class NearlyFullDisk(real: FileSystem, private val room: Long, private val onFull: () -> Unit) :
        ForwardingFileSystem(real) {
        private val sizes = HashMap<Path, Long>()

        override fun sink(file: Path, mustCreate: Boolean): Sink {
            sizes[file] = 0
            val real = super.sink(file, mustCreate)
            return object : Sink by real {
                override fun write(source: Buffer, byteCount: Long) {
                    val left = room - sizes.values.sum()
                    val fits = minOf(byteCount, left)
                    real.write(source, fits)
                    sizes[file] = sizes.getValue(file) + fits
                    if (fits < byteCount) {
                        onFull()
                        throw IOException("ENOSPC")
                    }
                }
            }
        }

        override fun atomicMove(source: Path, target: Path) {
            super.atomicMove(source, target)
            sizes.remove(source)
        }

        override fun delete(path: Path, mustExist: Boolean) {
            super.delete(path, mustExist)
            sizes.remove(path)
        }
    }
}
