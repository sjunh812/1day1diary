package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.asEntity
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.MigrationStep

/** 2.8.0까지는 공간이 차면 옮긴 번호를 적지 못한 채 일부만 옮긴 이전을 끝냄 */
class MissingNumbersRetryTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 9)

    /** 첫째만 옮기고 둘째는 못 옮겼으며, 옮긴 번호 파일이 없는 기기 */
    private fun onPhoneWithoutNumbers(check: suspend MigrationEnv.(DiaryDatabase) -> Unit) = runTest {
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

    private suspend fun DiaryDatabase.edit(legacyId: Int, text: String) {
        val moved = assertNotNull(entryDao().getByLegacyId(legacyId))
        backupDao().updateEntry(moved.copy(plainText = text, bodyHtml = "<p>$text</p>"))
    }

    @Test
    fun an_edited_entry_is_not_added_again() = onPhoneWithoutNumbers { db ->
        db.edit(1, "고친 글")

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

    /** 번호를 적지 못한 채 더하면 다음에 또 두 편이 됨. 적을 수 있을 때까지 미룸 */
    @Test
    fun nothing_is_added_until_the_numbers_can_be_written() = onPhoneWithoutNumbers { db ->
        db.edit(1, "고친 글")

        assertFailsWith<IOException> { runner(versionCode = 38, fileSystem = fullFor("moved-entries.tmp")).retryPartial(db) }
        assertEquals(1, db.entryDao().countAll())
        assertEquals(MigrationStep.PARTIAL, runner().state().step)

        assertEquals(PartialRetry.Added(1), runner(versionCode = 38).retryPartial(db))
        assertEquals(2, db.entryDao().countAll())
    }

    private fun MigrationEnv.fullFor(name: String): FileSystem = object : ForwardingFileSystem(dir.fs) {
        override fun sink(file: Path, mustCreate: Boolean): Sink {
            if (file.name == name) throw IOException("ENOSPC")
            return super.sink(file, mustCreate)
        }
    }
}
