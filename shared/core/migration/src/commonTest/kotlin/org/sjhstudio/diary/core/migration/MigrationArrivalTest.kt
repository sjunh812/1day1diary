package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

/** 지난 일기를 쓰는 중인 일기 DB에 넣는 순간만 배지 입구를 지나는지 */
class MigrationArrivalTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)

    /** 미룬 이전은 일기 DB에 넣는 순간만 입구를 지남. 배지가 받은 날을 실제 날로 세고, 옮기는 동안 저장을 막지 않음 */
    @Test
    fun deferred_migration_adds_old_entries_inside_the_arrival_gate_only() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val picture = env.photo("a.jpg", jpeg)
            LegacyFixtures.create(
                env.legacy.noteDb,
                listOf(LegacyFixtures.Row("2024-01-01 10:00:00", contents = "예전 일기", picture = picture.toString()))
            ).close()
            assertIs<MigrationResult.Failed>(env.runner(events = env.onVerifying(env::breakFingerprints)).run())
            env.runner().defer()
            val db = env.open(env.paths.databasePath.toString())
            try {
                val added = mutableListOf<Int>()
                val runner =
                    env.runner(arriving = { write ->
                        val before = db.entryDao().countAll()
                        write()
                        added += db.entryDao().countAll() - before
                    })
                assertIs<MigrationResult.Finished>(runner.retryDeferred(db))
                assertEquals(listOf(1), added)
                assertEquals(1, db.entryDao().countAll())
            } finally {
                db.close()
            }
        }
    }
}
