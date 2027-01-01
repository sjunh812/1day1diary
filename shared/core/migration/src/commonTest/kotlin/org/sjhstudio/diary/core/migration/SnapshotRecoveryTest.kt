package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import okio.IOException
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.testing.TestClock

/** 다시 읽기 전에 사본이 온전한지 확인하고 되찾기 */
class SnapshotRecoveryTest {
    private fun legacy(dir: TempDir) = LegacyFiles(
        noteDb = dir.root / "databases" / "note.db",
        prefXml = dir.root / "shared_prefs" / "pref.xml",
        pref2Xml = dir.root / "shared_prefs" / "pref2.xml"
    )

    /** 읽으면서 WAL이 합쳐진 사본은 깨진 것이 아님. 원본에서 다시 떠도 처음 뜬 때는 그대로 */
    @Test
    fun a_copy_changed_by_reading_is_taken_again_with_its_first_time() {
        TempDir().use { dir ->
            val files = legacy(dir)
            val open = LegacyFixtures.create(files.noteDb, LegacyFixtures.manyRows(3), wal = true)
            val clock = TestClock()
            val snapshotter = LegacySnapshotter(dir.fs, clock)
            val target = dir.root / "legacy-snapshot"
            val first = snapshotter.snapshot(files, target)
            LegacyDbReader.open((target / "note.db").toString()).use { reader -> reader.readAll { } }
            assertNotEquals(snapshotter.sha256(files.noteDb), snapshotter.sha256(target / "note.db"))
            clock.advance(1.minutes)

            assertTrue(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))

            assertEquals(snapshotter.sha256(files.noteDb), snapshotter.sha256(target / "note.db"))
            assertEquals(snapshotter.sha256(files.noteDbWal), snapshotter.sha256(target / "note.db-wal"))
            assertEquals(first, snapshotter.readManifest(target / LegacySnapshotter.MANIFEST))
            val rows = mutableListOf<LegacyNote>()
            LegacyDbReader.open((target / "note.db").toString()).use { reader -> reader.readAll { rows += it } }
            assertEquals(3, rows.size)
            open.close()
        }
    }

    /** 원본까지 처음과 다르면 어느 쪽에 일기가 더 남았는지 몰라 사본을 덮지 않음 */
    @Test
    fun a_changed_copy_is_kept_when_the_original_changed_or_is_gone() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "v1")
            val files = legacy(dir)
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"
            snapshotter.snapshot(files, target)
            dir.write("databases/note.db", "v2")
            assertTrue(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))

            dir.write("legacy-snapshot/note.db", "읽힌 사본")
            assertFalse(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))
            dir.fs.delete(files.noteDb)
            dir.write("shared_prefs/pref.xml", "<map/>")
            assertFalse(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))

            assertEquals("읽힌 사본", dir.fs.read(target / "note.db") { readUtf8() })
        }
    }

    @Test
    fun a_damaged_copy_is_taken_again_even_if_its_size_matches() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "abcd")
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"
            snapshotter.snapshot(legacy(dir), target)
            for (damage in listOf("", "dcba")) {
                dir.write("legacy-snapshot/note.db", damage)
                assertTrue(SnapshotRecovery(dir.fs, snapshotter, legacy(dir), target).restore(copiedBefore = true))
                assertEquals("abcd", dir.fs.read(target / "note.db") { readUtf8() })
            }
        }
    }

    /** 원본은 WAL을, 사본은 DB 파일을 잃음. 파일마다 온전한 쪽을 모으고, 모을 수 없으면 남은 WAL을 지우지 않음 */
    @Test
    fun sound_files_are_gathered_from_both_sides_and_a_lone_wal_is_kept() {
        TempDir().use { dir ->
            val files = legacy(dir)
            dir.write("databases/note.db", "db")
            dir.write("databases/note.db-wal", "wal")
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"
            snapshotter.snapshot(files, target)
            dir.fs.delete(files.noteDbWal)
            dir.fs.delete(target / "note.db")

            assertTrue(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))
            assertEquals("db", dir.fs.read(target / "note.db") { readUtf8() })
            assertEquals("wal", dir.fs.read(target / "note.db-wal") { readUtf8() })

            dir.fs.delete(target / "note.db")
            dir.write("databases/note.db", "바뀐 원본")
            assertFalse(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))
            assertEquals("wal", dir.fs.read(target / "note.db-wal") { readUtf8() })
        }
    }

    /** 설정만 있고 일기 DB가 없던 기기는 빠진 일기가 없음 */
    @Test
    fun without_an_old_database_nothing_is_missing() {
        TempDir().use { dir ->
            dir.write("shared_prefs/pref.xml", "<map/>")
            val files = legacy(dir)
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"
            assertTrue(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = false))
            assertTrue(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))

            // 설정만 적힌 목록으로는 나중에 나타난 사본이 온전한지 모름
            dir.write("legacy-snapshot/note.db", "목록에 없는 사본")
            assertFalse(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore = true))
        }
    }

    /** 근거를 잃은 사본은 몇 번을 다시 시도해도 온전하다고 하지 않음. 남은 설정만으로 새 목록을 만들지 않음 */
    @Test
    fun a_copy_without_proof_never_becomes_whole() {
        for (broken in listOf(
            null,
            "{",
            """{"createdAtMillis":1,"files":[]}""",
            """{"createdAtMillis":1,"files":[{"name":"note.db-shm","size":1,"sha256":"a"}]}"""
        )) {
            TempDir().use { dir ->
                dir.write("shared_prefs/pref.xml", "<map/>")
                dir.write("legacy-snapshot/note.db", "줄어든 사본")
                broken?.let { dir.write("legacy-snapshot/snapshot.json", it) }
                val snapshotter = LegacySnapshotter(dir.fs, TestClock())
                for (copiedBefore in listOf(true, false, true)) {
                    assertFalse(SnapshotRecovery(dir.fs, snapshotter, legacy(dir), dir.root / "legacy-snapshot").restore(copiedBefore))
                }
                assertEquals("줄어든 사본", dir.fs.read(dir.root / "legacy-snapshot" / "note.db") { readUtf8() })
            }
        }
    }

    /** 목록이 깨졌을 때 원본이 WAL을 잃었을 수 있음. 더 온전한 사본을 덮지 않음 */
    @Test
    fun a_fuller_copy_is_not_replaced_when_the_manifest_is_broken() {
        for (copiedBefore in listOf(true, false)) {
            TempDir().use { dir ->
                val files = legacy(dir)
                dir.write("databases/note.db", "db")
                dir.write("databases/note.db-wal", "wal")
                val snapshotter = LegacySnapshotter(dir.fs, TestClock())
                val target = dir.root / "legacy-snapshot"
                snapshotter.snapshot(files, target)
                dir.write("legacy-snapshot/snapshot.json", "{")
                dir.fs.delete(files.noteDbWal)

                repeat(2) { assertFalse(SnapshotRecovery(dir.fs, snapshotter, files, target).restore(copiedBefore)) }

                assertEquals("wal", dir.fs.read(target / "note.db-wal") { readUtf8() })
            }
        }
    }

    /** 처음 뜨다 끊겨 목록을 적지 못한 사본은 이어 떠서 온전해짐 */
    @Test
    fun an_interrupted_first_copy_is_finished() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "db")
            dir.write("databases/note.db-wal", "wal")
            dir.write("legacy-snapshot/note.db", "db")
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"

            assertTrue(SnapshotRecovery(dir.fs, snapshotter, legacy(dir), target).restore(copiedBefore = false))

            assertEquals("wal", dir.fs.read(target / "note.db-wal") { readUtf8() })
            assertTrue(SnapshotRecovery(dir.fs, snapshotter, legacy(dir), target).restore(copiedBefore = true))
        }
    }

    /** 사본과 목록을 모두 잃었으면 남은 원본을 떠서 읽게 하되, 온전하다고는 하지 않음 */
    @Test
    fun a_lost_copy_is_taken_again_without_claiming_it_is_whole() {
        TempDir().use { dir ->
            dir.write("databases/note.db", "db")
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val target = dir.root / "legacy-snapshot"

            repeat(2) { assertFalse(SnapshotRecovery(dir.fs, snapshotter, legacy(dir), target).restore(copiedBefore = true)) }

            assertEquals("db", dir.fs.read(target / "note.db") { readUtf8() })
        }
    }

    /** 잠깐 읽지 못한 목록은 깨진 목록과 다름 */
    @Test
    fun a_manifest_that_cannot_be_read_now_is_not_replaced() {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            dir.write("databases/note.db", "db")
            LegacySnapshotter(dir.fs, TestClock()).snapshot(env.legacy, env.paths.snapshotDir)
            val manifest = env.paths.snapshotDir / LegacySnapshotter.MANIFEST
            val before = dir.fs.read(manifest) { readUtf8() }

            val snapshotter = LegacySnapshotter(env.unreadable(manifest), TestClock())
            assertFailsWith<IOException> {
                SnapshotRecovery(dir.fs, snapshotter, env.legacy, env.paths.snapshotDir).restore(copiedBefore = true)
            }

            assertEquals(before, dir.fs.read(manifest) { readUtf8() })
        }
    }

    /** WAL까지 모두 복사한 뒤에 바꿈. 도중에 공간이 차면 앞선 사본이 그대로 남음 */
    @Test
    fun a_copy_that_runs_out_of_room_leaves_the_earlier_one() {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            dir.write("databases/note.db", "db")
            dir.write("databases/note.db-wal", "wal")
            val target = env.paths.snapshotDir
            LegacySnapshotter(dir.fs, TestClock()).snapshot(env.legacy, target)
            dir.fs.write(target / "note.db") { writeUtf8("읽힌 사본") }
            dir.fs.write(target / "note.db-wal") { writeUtf8("읽힌 WAL") }

            val disk = env.fullFor("note.db-wal.ready.tmp")
            assertFailsWith<IOException> {
                SnapshotRecovery(disk, LegacySnapshotter(disk, TestClock()), env.legacy, target).restore(copiedBefore = true)
            }

            assertEquals("읽힌 사본", dir.fs.read(target / "note.db") { readUtf8() })
            assertEquals("읽힌 WAL", dir.fs.read(target / "note.db-wal") { readUtf8() })
            assertEquals(setOf("note.db", "note.db-wal", "snapshot.json"), dir.fs.list(target).map { it.name }.toSet())
        }
    }

    /** 사본을 읽으면 WAL이 합쳐짐. 그 뒤 원본이 WAL을 잃어도, 다시 시도가 줄어든 원본으로 사본을 덮고 끝냈다고 하지 않음 */
    @Test
    fun trying_again_keeps_the_fuller_copy_when_the_original_lost_its_wal() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val open = LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3), wal = true)
            assertIs<MigrationResult.Failed>(env.runner(events = env.failAtVerifying()).run())
            val wal = dir.fs.list(env.legacy.noteDb.parent!!).single { it.name.endsWith("-wal") }
            dir.fs.delete(wal)

            val report = assertIs<MigrationResult.Finished>(env.runner().run()).report

            assertEquals(3, report.entriesMigrated)
            assertTrue(report.unsure)
            assertEquals(MigrationStep.PARTIAL, env.runner().state().step)
            quietly { open.close() }
        }
    }

    /** 목록을 적기 전에 꺼진 뒤 공간이 모자람. 용량을 재려고 사본을 열면 WAL이 합쳐져 원본과 달라짐 */
    @Test
    fun an_unfinished_copy_is_not_opened_while_waiting_for_room() = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val open = LegacyFixtures.create(env.legacy.noteDb, LegacyFixtures.manyRows(3), wal = true)
            LegacySnapshotter(dir.fs, env.clock).snapshot(env.legacy, env.paths.snapshotDir)
            dir.fs.delete(env.paths.snapshotDir / LegacySnapshotter.MANIFEST)
            env.free = 0
            assertIs<MigrationResult.Failed>(env.runner().run())
            assertFalse(env.runner().hasLegacyCopy())
            env.runner().supportSummary()
            env.free = Long.MAX_VALUE

            val report = assertIs<MigrationResult.Finished>(env.runner().run()).report

            assertEquals(3, report.entriesMigrated)
            assertFalse(report.unsure)
            assertTrue(env.runner().hasLegacyCopy())
            quietly { open.close() }
        }
    }

    /** 원본에 DB 파일 없이 WAL만 남음. 읽을 일기가 없다고 끝내지 않음 */
    @Test
    fun a_wal_without_its_database_is_not_an_empty_diary() {
        TempDir().use { dir ->
            dir.write("shared_prefs/pref.xml", "<map/>")
            dir.write("databases/note.db-wal", "wal")
            val files = legacy(dir)
            val snapshotter = LegacySnapshotter(dir.fs, TestClock())
            val recovery = SnapshotRecovery(dir.fs, snapshotter, files, dir.root / "legacy-snapshot")
            repeat(2) { assertFalse(recovery.restore(copiedBefore = false)) }
        }
    }
}
