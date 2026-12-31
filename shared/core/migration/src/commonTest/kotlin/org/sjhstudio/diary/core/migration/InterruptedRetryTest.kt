package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.model.MediaStatus

/** 미룬 이전이 일기를 넣는 도중 끊긴 기기 */
class InterruptedRetryTest {
    /** 일기를 넣은 직후, 번호를 확정하기 전에 앱이 꺼짐 */
    private suspend fun MigrationEnv.cutBeforeSettling(db: DiaryDatabase) {
        var arriving = false
        val cut = object : ForwardingFileSystem(dir.fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (arriving && target.name == "moved-entries.txt") throw CancellationException("cut")
                super.atomicMove(source, target)
            }
        }
        val first = runner(fileSystem = cut, arriving = { write ->
            arriving = true
            write()
        })
        assertFailsWith<CancellationException> { first.retryDeferred(db) }
    }

    private fun deferred(check: suspend MigrationEnv.(DiaryDatabase) -> Unit) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            val db = env.open(env.paths.databasePath.toString())
            try {
                env.check(db)
            } finally {
                db.close()
            }
        }
    }

    /** 다시 연 뒤 지운 일기는 돌아오지 않음 */
    @Test
    fun an_entry_deleted_after_a_cut_deferred_retry_stays_deleted() = deferred { db ->
        cutBeforeSettling(db)
        runner().retryDeferred(db, onlyAfterUpdate = true)
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)

        runner(versionCode = 38).retryDeferred(db)

        assertNull(db.entryDao().getByLegacyId(2))
    }

    /** 번호 파일의 이름을 끝내 바꾸지 못해도 넣은 일기로 알아봄 */
    @Test
    fun an_entry_stays_deleted_when_the_numbers_never_settle() = deferred { db ->
        cutBeforeSettling(db)
        var failures = 2
        val jammed = object : ForwardingFileSystem(dir.fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target.name == "moved-entries.txt" && failures-- > 0) throw IOException("이름을 바꿀 수 없음")
                super.atomicMove(source, target)
            }
        }
        runner(fileSystem = jammed).retryDeferred(db, onlyAfterUpdate = true)
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)

        repeat(3) { runner(versionCode = 38 + it, fileSystem = jammed).retryDeferred(db) }

        assertNull(db.entryDao().getByLegacyId(2))
        assertEquals(1, db.entryDao().countAll())
    }

    /** 확정하지 못한 번호를 다시 적다 공간이 모자라도 번호를 잃지 않음 */
    @Test
    fun numbers_that_never_settled_survive_a_full_phone() = deferred { db ->
        cutBeforeSettling(db)
        db.entryDao().deletePermanently(assertNotNull(db.entryDao().getByLegacyId(2)).id)
        runner(fileSystem = fullFor("moved-entries.new")).retryDeferred(db)

        runner(versionCode = 38).retryDeferred(db)

        assertNull(db.entryDao().getByLegacyId(2))
        assertEquals(1, db.entryDao().countAll())
    }

    /** 같은 일기가 합쳐 와 있어 사진 줄만 갱신함. 새로 넣은 줄이 없어도 끝난 것으로 알아봄 */
    @Test
    fun an_entry_that_only_got_its_photo_back_stays_deleted() = deferred { db ->
        val merged = mergedFromOtherPhone(1, "2024-01-01 10:00:00", "첫째")
        val second = mergedFromOtherPhone(2, "2024-01-02 10:00:00", "둘째")
        db.entryDao().insertAll(listOf(merged.asEntity(), second.asEntity()))
        val path = (dir.root / "cache" / "a.jpg").toString()
        db.mediaDao().insertAll(listOf(MediaEntity("lost", merged.id, 0, MediaStatus.MISSING.id, null, null, null, null, null, path, 1)))
        cutBeforeSettling(db)
        assertEquals(MediaStatus.NORMAL.id, db.mediaDao().forEntry(merged.id).single().status)
        runner().retryDeferred(db, onlyAfterUpdate = true)
        db.entryDao().deletePermanently(merged.id)

        runner(versionCode = 38).retryDeferred(db)

        assertEquals(listOf("둘째"), db.backupDao().allEntries().map { it.plainText })
    }

    /** 2.8.1은 번호만 적어 두어 들어갔는지 알 수 없음. 일기 DB에 있는 것만 옮긴 일기로 봄 */
    @Test
    fun numbers_the_previous_app_left_unsettled_are_checked_against_the_diary() = deferred { db ->
        cutBeforeSettling(db)
        dir.fs.write(paths.migrationDir / "moved-entries.tmp") { writeUtf8("1,2") }
        val first = assertNotNull(db.entryDao().getByLegacyId(1))
        clock.advance(1.minutes)
        val now = clock.now().toEpochMilliseconds()
        db.backupDao().updateEntry(first.copy(plainText = "고친 글", bodyHtml = "<p>고친 글</p>", updatedAt = now))
        clock.advance(1.minutes)

        runner(versionCode = 38).retryDeferred(db)

        assertEquals(2, db.entryDao().countAll())
        assertEquals("고친 글", db.entryDao().getByLegacyId(1)?.plainText)
    }

    /** 일기를 넣기 전에 앱이 꺼짐. 다른 기기에서 고쳐 합쳐 온 일기를 옮긴 일기로 보면 이 기기의 글이 빠짐 */
    @Test
    fun a_cut_before_adding_does_not_count_entries_from_another_phone() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            env.deferredWithTwoOldEntries()
            env.clock.advance(1.minutes)
            val db = env.open(env.paths.databasePath.toString())
            try {
                val first = env.mergedFromOtherPhone(1, "2024-01-01 10:00:00", "다른 글")
                val second = env.mergedFromOtherPhone(2, "2024-01-02 10:00:00", "둘째")
                db.entryDao().insertAll(listOf(first.asEntity(), second.asEntity()))
                val cut = env.runner(arriving = { throw CancellationException("cut") })
                assertFailsWith<CancellationException> { cut.retryDeferred(db) }

                env.runner().retryDeferred(db, onlyAfterUpdate = true)
                env.runner(versionCode = 38).retryDeferred(db)

                assertEquals("첫째", db.entryDao().getByLegacyId(1)?.plainText)
                assertEquals(3, db.entryDao().countAll())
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
        assertIs<MigrationResult.Failed>(runner(fileSystem = fullFor("moved-entries.new")).retryDeferred(db))

        assertIs<MigrationResult.Finished>(runner().retryDeferred(db))
    }

    /** 앞서 뜬 사본이 깨졌어도 원본에서 다시 떠 확인함 */
    @Test
    fun an_edited_entry_is_not_added_again_when_the_old_copy_is_broken() = afterAnInterruptedRetry { db ->
        dir.write("files/legacy-snapshot/note.db", "깨진 사본")

        assertIs<MigrationResult.Finished>(runner().retryDeferred(db))
    }
}
