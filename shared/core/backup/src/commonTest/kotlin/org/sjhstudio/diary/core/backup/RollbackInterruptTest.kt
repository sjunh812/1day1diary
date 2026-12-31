package org.sjhstudio.diary.core.backup

import androidx.room3.withWriteTransaction
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.Sink
import org.sjhstudio.diary.core.database.Arrival
import org.sjhstudio.diary.core.database.turnOf
import org.sjhstudio.diary.core.testing.FakeDrive

/** 바꾸기와 되돌리기가 도중에 끊겨도 되돌릴 사본을 바르게 가리키는지 확인 */
class RollbackInterruptTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var phone: TestPhone

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "rollback-cut-${Random.nextLong()}"
        phone = TestPhone(dir / "phone", FakeDrive(fs))
    }

    @AfterTest
    fun tearDown() {
        phone.close()
        fs.deleteRecursively(dir)
    }

    private val rollbackDir get() = phone.work / "rollback"

    private fun slotOf(until: Instant) = rollbackDir / until.toEpochMilliseconds().toString()

    private fun copyFolder() = fs.list(rollbackDir).single()

    private suspend fun replace(id: String) = phone.manager().replace(listOf(MergeEntry(TestPhone.entry(id), emptyList())), "drive")

    private suspend fun replaced() {
        phone.write("before")
        replace("first")
    }

    /** 사본과 시각까지 적고 일기를 바꾸기 전에 앱이 꺼짐 */
    private suspend fun cutBeforeCommit(until: Instant): Path {
        val slot = slotOf(until)
        val earlier = phone.store.current().rollbackUntil?.toEpochMilliseconds()
        SnapshotWriter(phone.db, fs).copyInto(slot / "diary.db")
        fs.write(slot / "settings.json") { writeUtf8("{}") }
        fs.write(slot / "versions.json") { writeUtf8("""{"second":10}""") }
        fs.write(slot / "start.json") { writeUtf8("""{"turn":${phone.db.turnOf(Arrival.REPLACE)},"earlier":$earlier}""") }
        phone.store.update { it.copy(rollbackUntil = until) }
        return slot
    }

    /** 실제 바꾸기가 남기는 파일로도 끊김을 알아봄 */
    @Test
    fun the_copy_of_a_real_replace_says_when_it_started() = runTest {
        replaced()
        phone.clock.advance(1.days)
        replace("second")

        assertEquals(
            """{"turn":1,"earlier":${phone.clock.now().plus(6.days).toEpochMilliseconds()}}""",
            fs.read(copyFolder() / "start.json") {
                readUtf8()
            }
        )
        assertEquals(2, phone.db.turnOf(Arrival.REPLACE))
    }

    /** 일기를 비운 뒤에는 하나뿐인 사본. 갑자기 꺼져도 남게 비우기 전에 모두 디스크까지 씀 */
    @Test
    fun the_whole_copy_reaches_the_disk_before_the_diary_is_cleared() = runTest {
        phone.write("before")
        val synced = mutableListOf<String>()
        val manager = phone.manager(sync = {
            synced += it.substringAfterLast('/')
            if (it == rollbackDir.toString()) throw IOException("쓰지 못함")
        })

        assertFailsWith<IOException> { manager.replace(listOf(MergeEntry(TestPhone.entry("first"), emptyList())), "drive") }

        assertTrue(synced.containsAll(listOf("diary.db", "settings.json", "versions.json", "start.json")))
        assertEquals(setOf("before"), phone.ids())
        assertNull(phone.store.current().rollbackUntil)
    }

    /** 2.8.1의 사본. 앞선 시도가 시작 파일을 적었어도 디스크까지 쓰지 못했으면 다시 씀 */
    @Test
    fun an_older_copy_is_not_used_until_it_reaches_the_disk() = runTest {
        replaced()
        fs.delete(copyFolder() / "start.json")
        val stuck = phone.manager(sync = { throw IOException("쓰지 못함") })

        repeat(2) { assertFailsWith<IOException> { stuck.rollBack() } }
        assertEquals(setOf("first"), phone.ids())

        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    @Test
    fun a_first_replace_cut_before_commit_is_not_offered() = runTest {
        phone.write("before")
        cutBeforeCommit(phone.clock.now() + 7.days)

        phone.manager().expire()

        assertNull(phone.store.current().rollbackUntil)
        assertEquals(emptyList(), fs.listOrNull(rollbackDir).orEmpty())
        assertFalse(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    /** 시계를 뒤로 맞췄으면 앞선 사본의 시각이 더 늦음 */
    @Test
    fun a_second_replace_cut_before_commit_leaves_the_first_rollback() = runTest {
        for (moved in listOf(1.days, (-1).days)) {
            val one = TestPhone(dir / "$moved", FakeDrive(fs))
            phone.close()
            phone = one
            replaced()
            val slot = cutBeforeCommit(phone.clock.now() + moved + 7.days)

            phone.manager().expire()

            assertFalse(fs.exists(slot))
            assertTrue(phone.manager().rollBack())
            assertEquals(setOf("before"), phone.ids())
        }
    }

    /** 끊긴 바꾸기의 사본이 깨져 있어도 앞선 사본을 가리킴 */
    @Test
    fun a_damaged_second_copy_does_not_lose_the_first() = runTest {
        replaced()
        val slot = cutBeforeCommit(phone.clock.now() + 8.days)
        fs.write(slot / "diary.db") { writeUtf8("깨진 파일") }

        phone.manager().expire()

        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    /** 잠깐 읽지 못했으면 어느 사본도 지우지 않음 */
    @Test
    fun nothing_is_cleared_while_the_start_cannot_be_read() = runTest {
        replaced()
        val first = copyFolder()
        cutBeforeCommit(phone.clock.now() + 8.days)
        val unreadable = object : ForwardingFileSystem(fs) {
            override fun source(file: Path) = if (file.name == "start.json") throw IOException("읽을 수 없음") else super.source(file)
        }

        assertFalse(phone.manager(unreadable).expire())
        assertFails { phone.manager(unreadable).rollBack() }
        assertTrue(fs.exists(first / "diary.db"))

        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    /** 시계를 뒤로 맞추고 바꾸다 끊기면 끊긴 쪽의 기한이 먼저 지남. 읽지 못한 동안 그 기한으로 지우면 안 됨 */
    @Test
    fun an_unreadable_start_does_not_expire_the_first_copy() = runTest {
        replaced()
        cutBeforeCommit(phone.clock.now() + 6.days)
        phone.clock.advance(6.days)
        val unreadable = object : ForwardingFileSystem(fs) {
            override fun source(file: Path) = if (file.name == "start.json") throw IOException("읽을 수 없음") else super.source(file)
        }

        assertFalse(phone.manager(unreadable).expire())

        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    /** 앞선 시각을 다시 적지 못했으면, 앞선 사본을 알려 주는 끊긴 사본도 남겨야 함 */
    @Test
    fun both_copies_stay_while_the_earlier_time_cannot_be_saved() = runTest {
        replaced()
        val slot = cutBeforeCommit(phone.clock.now() + 8.days)
        phone.storeFull = true
        phone.manager().expire()
        assertTrue(fs.exists(slot / "start.json"))
        phone.storeFull = false

        assertTrue(phone.manager().rollBack())

        assertEquals(setOf("before"), phone.ids())
    }

    /** 바꾸기를 마쳤는데 앞선 사본을 지우지 못함. 바꾼 내용이 바꾸기 전과 똑같아도 끝난 바꾸기 */
    @Test
    fun a_finished_replace_keeps_the_latest_copy() = runTest {
        replaced()
        val old = copyFolder()
        val saved = dir / "saved"
        fs.atomicMove(old, saved)
        phone.clock.advance(1.days)
        replace("first")
        fs.atomicMove(saved, old)

        phone.manager().expire()

        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("first"), phone.ids())
    }

    /** 사본만 만들고 끊긴 폴더가 있어도, 다음 바꾸기가 실패하면 앞선 사본을 가리킴 */
    @Test
    fun a_half_made_copy_is_never_the_earlier_one() = runTest {
        replaced()
        val whole = copyFolder()
        SnapshotWriter(phone.db, fs).copyInto(slotOf(phone.clock.now() + 8.days) / "diary.db")
        phone.clock.advance(2.days)
        val full = object : ForwardingFileSystem(fs) {
            override fun sink(file: Path, mustCreate: Boolean): Sink =
                if (file.name == "settings.json") throw IOException("저장 공간이 없다") else super.sink(file, mustCreate)
        }
        assertFailsWith<IOException> { phone.manager(full).replace(emptyList(), "drive") }

        assertEquals(listOf(whole), fs.list(rollbackDir))
        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    /** 일기는 되돌렸는데 안내를 거두지 못함. 다시 되돌리면 그 뒤에 삭제한 일기가 돌아옴 */
    @Test
    fun a_finished_rollback_is_not_offered_again() = runTest {
        replaced()
        phone.storeFull = true
        assertTrue(phone.manager().rollBack())
        phone.storeFull = false
        phone.db.entryDao().deletePermanently("before")

        assertFalse(phone.manager().rollBack())

        assertTrue(phone.ids().isEmpty())
        assertNull(phone.manager().info.first())
        assertEquals(emptyList(), fs.listOrNull(rollbackDir).orEmpty())
    }

    /** 2.8.1은 차례를 세지 않고, 사본 곁에 시작한 때도 적지 않음 */
    private suspend fun replacedByPreviousApp() {
        phone.write("before")
        val until = phone.clock.now() + 9.days
        SnapshotWriter(phone.db, fs).copyInto(slotOf(until) / "diary.db")
        fs.write(slotOf(until) / "settings.json") { writeUtf8("{}") }
        fs.write(slotOf(until) / "versions.json") { writeUtf8("""{"old":10}""") }
        phone.db.withWriteTransaction {
            phone.db.backupDao().clearEntries()
            phone.write("old")
        }
        phone.store.update { it.copy(rollbackUntil = until) }
    }

    @Test
    fun a_copy_made_by_the_previous_app_can_be_rolled_back() = runTest {
        replacedByPreviousApp()

        phone.manager().expire()

        assertNotNull(phone.manager().info.first())
        assertTrue(phone.manager().rollBack())
        assertEquals(setOf("before"), phone.ids())
    }

    @Test
    fun a_copy_made_by_the_previous_app_is_not_rolled_back_twice() = runTest {
        replacedByPreviousApp()
        phone.storeFull = true
        assertTrue(phone.manager().rollBack())
        phone.storeFull = false
        phone.db.entryDao().deletePermanently("before")

        assertFalse(phone.manager().rollBack())

        assertTrue(phone.ids().isEmpty())
    }
}
