package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.Sink
import okio.Timeout
import okio.blackholeSink
import org.sjhstudio.diary.core.model.BundleStep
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
        var told = false

        controller.writeBundle(nowhere()) { _, _ -> told = controller.bundleBeingWritten }

        assertTrue(told)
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
}

/** 첫 글자부터 쓰지 못하는 저장 위치 */
private class FailingSink : Sink {
    override fun write(source: Buffer, byteCount: Long) = throw IOException("저장 공간이 없다")

    override fun flush() = Unit

    override fun timeout() = Timeout.NONE

    override fun close() = Unit
}
