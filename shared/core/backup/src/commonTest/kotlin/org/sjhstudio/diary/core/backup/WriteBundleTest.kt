package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.Sink
import okio.Timeout
import okio.blackholeSink
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeDrive

/** 파일로 백업하기. 쓰다 만 파일과 덮어쓰려던 예전 백업의 뒤 */
class WriteBundleTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var a: TestPhone

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "write-bundle-${Random.nextLong()}"
        a = TestPhone(dir / "a", FakeDrive(fs), name = "A")
    }

    @AfterTest
    fun tearDown() {
        a.close()
        fs.deleteRecursively(dir)
    }

    @Test
    fun a_finished_file_leaves_no_mark() = runTest {
        a.write("one")
        val controller = a.controller(backgroundScope)

        controller.writeBundle(nowhere()) { _, _ -> }

        assertNull(controller.takeStoppedBundle())
    }

    /** 다 쓴 파일을 지우고 실패라고 하면 온전한 백업을 잃음 */
    @Test
    fun a_file_stays_saved_when_only_the_work_after_it_fails() = runTest {
        a.write("one")
        val zip = a.work.parent!! / "a.zip"
        // 다 쓰고 닫는 순간 합치기 기준값을 읽을 사본이 사라짐
        val target =
            SaveTarget({
                val file = a.fs.sink(zip)
                object : Sink by file {
                    override fun close() {
                        file.close()
                        a.fs.deleteRecursively(a.work / "bundle")
                    }
                }
            }, { true }, { a.fs.delete(zip) })
        val controller = a.controller(backgroundScope)

        controller.saveBundle(target) { _, _ -> }

        assertTrue(target.saved)
        assertTrue(a.fs.exists(zip))
        assertNull(controller.takeStoppedBundle())
    }

    @Test
    fun a_file_cut_by_the_app_closing_is_told_once_next_time() = runTest {
        a.write("one")
        for (step in BundleStep.entries) {
            a.store.update { it.copy(bundleStep = step) }
            val next = a.controller(backgroundScope)

            assertEquals(step, next.takeStoppedBundle())
            assertNull(next.takeStoppedBundle())
        }
    }

    @Test
    fun a_file_being_written_right_now_is_not_called_stopped() = runTest {
        a.write("one")
        a.photo("one", 0, "첫째 사진")
        val controller = a.controller(backgroundScope)
        val told = mutableListOf<BundleStep?>()

        controller.writeBundle(nowhere()) { _, _ -> told += runBlocking { controller.takeStoppedBundle() } }

        assertTrue(told.isNotEmpty())
        assertTrue(told.all { it == null })
        assertNull(controller.takeStoppedBundle())
    }

    @Test
    fun a_file_that_fails_while_writing_leaves_no_mark_because_the_screen_says_it() = runTest {
        a.write("one")
        val controller = a.controller(backgroundScope)
        val failing = SaveTarget({ FailingSink() }, { true }, {})

        assertFailsWith<IOException> { controller.writeBundle(failing) { _, _ -> } }

        assertNull(controller.takeStoppedBundle())
    }

    /** 글은 담기지만 사진까지는 담기지 않는 자리. 덮어쓰려던 예전 백업을 비우지 않고 끝냄 */
    @Test
    fun a_file_that_will_not_fit_is_not_opened() = runTest {
        a.write("one")
        a.photo("one", 0, "사진".repeat(1024 * 1024))
        val controller = a.controller(backgroundScope)
        val estimate = a.exporter().estimate().bytes
        val steps = mutableListOf<BundleStep?>()
        val target =
            SaveTarget({ error("열지 않음") }, { false }, { error("지우지 않음") }, {
                steps += a.store.current().bundleStep
                // 여유 4MB에서 100바이트가 모자람
                estimate + 4 * 1024 * 1024 - 100
            })

        assertFailsWith<IOException> { controller.writeBundle(target) { _, _ -> } }

        assertTrue(target.noRoom)
        assertFalse(target.opened)
        assertEquals(listOf(null, BundleStep.PREPARING), steps)
        assertNull(controller.takeStoppedBundle())
    }

    /** 사진을 살피는 동안 앱이 꺼져도 알릴 수 있게 처음부터 표시함 */
    @Test
    fun the_mark_is_on_before_the_file_is_opened() = runTest {
        a.write("one")
        var marked: BundleStep? = null
        val noSpace =
            object : ForwardingFileSystem(a.fs) {
                override fun sink(file: Path, mustCreate: Boolean): Sink = throw IOException("공간 부족")
            }
        val target = SaveTarget({ blackholeSink() }, { true.also { marked = a.store.current().bundleStep } }, {})

        val controller = a.controller(backgroundScope, files = noSpace)

        assertFailsWith<IOException> { controller.writeBundle(target) { _, _ -> } }

        assertFalse(target.opened)
        assertEquals(BundleStep.PREPARING, marked)
        assertNull(controller.takeStoppedBundle())
    }

    @Test
    fun stopping_a_file_stops_at_the_next_item_and_removes_it() = runTest {
        a.write("one")
        repeat(3) { a.photo("one", it, "사진 $it") }
        val controller = a.controller(backgroundScope)
        var items = 0
        var marked: BundleStep? = null
        var held = false
        // 지우기 전에 앱이 꺼져도 다음에 알리게 표시와 시간을 그때까지 쥠
        val target =
            SaveTarget({ blackholeSink() }, { true }, {
                marked = a.store.current().bundleStep
                held = a.gate.longWork.running.first()
            })

        val job =
            launch(Dispatchers.Default) {
                controller.writeBundle(target) { _, _ ->
                    items++
                    if (items == 1) this.cancel()
                }
            }
        job.join()

        assertTrue(items < 6, "멈추라는데 끝까지 썼다")
        assertEquals(BundleStep.WRITING, marked)
        assertTrue(held)
        assertNull(controller.takeStoppedBundle())
        assertEquals(emptyList(), fs.listOrNull(a.work / "bundle").orEmpty())
    }

    /** 앱 안에 만든 파일을 고른 곳에 두기 전에는 내보냈다고 적지 않음 */
    @Test
    fun a_file_made_first_is_whole_when_the_place_is_chosen() = runTest {
        a.write("one", updated = 7)
        a.photo("one", 0, "첫째 사진")
        val controller = a.controller(backgroundScope)
        val saved = dir / "saved.zip"
        val target = controller.stagedTarget("a.zip")

        controller.writeBundle(target) { _, _ -> }

        // 고르는 동안 앱이 꺼지면 다음에 저장하지 못했다고 알림
        assertEquals(BundleStep.PREPARING, a.store.current().bundleStep)
        assertNull(controller.takeStoppedBundle())
        assertEquals(emptyList(), a.db.backupDao().bases())
        fs.copy(target.stagedPath!!.toPath(), saved)
        controller.stagedPlaced()

        assertEquals(7, a.db.backupDao().bases().single().baseUpdatedAt)
        assertEquals(target.written, fs.metadata(saved).size)
        assertNull(a.store.current().bundleStep)
        assertFalse(fs.exists(a.work / "bundle"))
        val b = TestPhone(dir / "b", FakeDrive(fs), name = "B")
        val restore = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(restore.prepareFile(fs.source(saved)))
        b.close()
    }

    /** 고르지 않고 나가면 앱 안의 파일을 지우고 내보냈다고 적지 않음 */
    @Test
    fun a_file_made_first_but_never_placed_is_removed() = runTest {
        a.write("one")
        val controller = a.controller(backgroundScope)
        val target = controller.stagedTarget("a.zip")
        controller.saveBundle(target) { _, _ -> }
        assertTrue(fs.exists(target.stagedPath!!.toPath()))

        controller.dropStaged()

        assertFalse(fs.exists(a.work / "bundle"))
        assertEquals(emptyList(), a.db.backupDao().bases())
        assertNothingLeft(controller)
    }

    /** 둔 뒤의 곁일이 실패해도 끝내지 않으면 다음 만들기가 0%에서 멈춤 */
    @Test
    fun a_placed_file_is_finished_even_when_the_work_after_it_fails() = runTest {
        a.write("one")
        val controller = a.controller(backgroundScope)
        controller.writeBundle(controller.stagedTarget("a.zip")) { _, _ -> }
        // 합치기 기준값을 읽을 사본이 사라짐
        fs.deleteRecursively(a.work / "bundle")

        assertFails { controller.stagedPlaced() }

        assertNothingLeft(controller)
    }

    /** 고르기를 기다리는 동안 백그라운드 시간을 쥐면 그 뒤에 시작한 드라이브 백업이 시간을 받지 못함 */
    @Test
    fun choosing_a_place_does_not_hold_background_time() = runTest {
        a.write("one")
        val work = a.gate.longWork
        val controller = a.controller(backgroundScope)
        var whileMaking = false

        controller.writeBundle(controller.stagedTarget("a.zip")) { _, _ -> whileMaking = runBlocking { work.running.first() } }

        assertTrue(whileMaking)
        assertFalse(work.running.first())
    }

    /** 작업 폴더가 하나라 앞 파일의 마무리가 새 파일을 지우면 안 됨 */
    @Test
    fun a_new_file_waits_until_the_last_one_is_finished() = runTest {
        a.write("one")
        val controller = a.controller(backgroundScope)
        controller.writeBundle(controller.stagedTarget("a.zip")) { _, _ -> }
        val next = controller.stagedTarget("b.zip")

        val making = launch(Dispatchers.Default) { controller.writeBundle(next) { _, _ -> } }
        withContext(Dispatchers.Default) { delay(100) }
        assertFalse(next.opened)
        controller.dropStaged()
        making.join()

        assertTrue(fs.exists(next.stagedPath!!.toPath()))
    }

    @Test
    fun a_file_made_first_is_not_started_without_space_on_this_device() = runTest {
        a.write("one")
        a.freeBytes = 0
        val controller = a.controller(backgroundScope)
        val target = controller.stagedTarget("a.zip")

        controller.saveBundle(target) { _, _ -> }

        assertTrue(target.noRoom)
        assertFalse(target.opened)
        assertNothingLeft(controller)
    }

    /** 앞 파일을 끝내지 않으면 다시 만들기가 0%에서 멈춤 */
    @Test
    fun a_file_made_first_can_be_made_again_after_failing_or_stopping() = runTest {
        a.write("one")
        a.photo("one", 0, "첫째 사진")
        val controller = a.controller(backgroundScope)

        val failed = controller.stagedTarget("a.zip")
        assertFailsWith<IOException> { controller.writeBundle(failed) { _, _ -> throw IOException("쓰기 실패") } }
        assertTrue(failed.opened)
        assertFalse(failed.left)
        assertNothingLeft(controller)

        val stopped = controller.stagedTarget("a.zip")
        launch(Dispatchers.Default) { controller.writeBundle(stopped) { _, _ -> this.cancel() } }.join()
        assertTrue(stopped.opened)
        assertFalse(stopped.saved)
        assertNothingLeft(controller)

        val again = controller.stagedTarget("a.zip")
        controller.writeBundle(again) { _, _ -> }
        assertEquals(again.written, fs.metadata(again.stagedPath!!.toPath()).size)
    }

    private suspend fun assertNothingLeft(controller: RestoreController) {
        assertFalse(fs.exists(a.work / "bundle"))
        assertNull(a.store.current().bundleStep)
        // 앞 파일을 아직 쥐고 있으면 표시를 꺼내지 못함
        a.store.update { it.copy(bundleStep = BundleStep.PREPARING) }
        assertEquals(BundleStep.PREPARING, controller.takeStoppedBundle())
    }

    /** 만드는 중에 앱이 꺼지면 큰 파일이 앱 안에 남음 */
    @Test
    fun leftovers_of_a_stopped_file_are_cleared_next_time() = runTest {
        val leftover = leftover()
        a.store.update { it.copy(bundleStep = BundleStep.PREPARING) }

        a.controller(backgroundScope).takeStoppedBundle()

        assertFalse(fs.exists(leftover))
    }

    /** 저장했다고 적고 지우기 전에 앱이 꺼지면 표시 없이 파일만 남음 */
    @Test
    fun leftovers_of_a_placed_file_are_cleared_without_a_notice() = runTest {
        val leftover = leftover()

        assertNull(a.controller(backgroundScope).takeStoppedBundle())

        assertFalse(fs.exists(leftover))
    }

    /** 남은 파일이 공간을 다 차지하면 새로 만들 수 없음 */
    @Test
    fun leftovers_are_cleared_before_measuring_space() = runTest {
        a.write("one")
        val leftover = leftover()
        val target = SaveTarget({ blackholeSink() }, { true }, {}, room = { if (fs.exists(leftover)) 0L else Long.MAX_VALUE })

        a.controller(backgroundScope).writeBundle(target) { _, _ -> }

        assertTrue(target.saved)
    }

    private fun leftover() = (a.work / "bundle" / "a.zip").also {
        fs.createDirectories(it.parent!!)
        fs.write(it) { writeUtf8("남은 파일") }
    }
}

/** 첫 글자부터 쓰지 못하는 저장 위치 */
private class FailingSink : Sink {
    override fun write(source: Buffer, byteCount: Long) = throw IOException("저장 공간이 없다")

    override fun flush() = Unit

    override fun timeout() = Timeout.NONE

    override fun close() = Unit
}
