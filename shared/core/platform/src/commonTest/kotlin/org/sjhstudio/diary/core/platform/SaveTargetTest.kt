package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.IOException
import okio.Sink

private const val MEGABYTE = 1024 * 1024

class SaveTargetTest {
    private var deleted = false
    private val file = Buffer()

    private fun target(isEmpty: () -> Boolean = { true }, open: () -> Sink = { file }) = SaveTarget(open, { isEmpty() }, { deleted = true })

    @Test
    fun a_finished_file_is_never_removed() = runTest {
        val target = target()

        target.write { it.writeUtf8("일기") }
        target.discard()

        assertTrue(target.saved)
        assertEquals(6, target.written)
        assertEquals("일기", file.readUtf8())
        assertFalse(deleted)
    }

    @Test
    fun a_half_written_file_is_removed() = runTest {
        val target = target(isEmpty = { false })

        assertFailsWith<IOException> { target.write { throw IOException("쓰다 실패") } }
        target.discard()

        assertFalse(target.saved)
        assertTrue(deleted)
        assertFalse(target.left)
    }

    @Test
    fun a_file_that_fails_to_close_is_not_saved() = runTest {
        val target = target {
            object : Sink by file {
                override fun close() = throw IOException("다 적지 못함")
            }
        }

        assertFailsWith<IOException> { target.write { it.writeUtf8("일기") } }

        assertFalse(target.saved)
    }

    @Test
    fun a_file_with_something_in_it_is_refused_and_kept() = runTest {
        val old = target(isEmpty = { false })

        assertFailsWith<IOException> { old.requireEmpty() }
        old.discard()

        assertTrue(old.occupied)
        assertFalse(deleted)
    }

    /** 열어 보지 못하는 저장 앱에서 아예 저장하지 못하면 안 됨 */
    @Test
    fun a_file_that_cannot_be_looked_into_is_not_refused() = runTest {
        for (new in listOf(target(), target(isEmpty = { throw IOException("알 수 없음") }))) {
            new.requireEmpty()

            assertFalse(new.occupied)
        }
    }

    @Test
    fun an_old_file_is_kept_until_it_is_opened() = runTest {
        target(isEmpty = { false }).discard()

        assertFalse(deleted)
    }

    @Test
    fun an_old_file_is_kept_when_it_cannot_be_opened() = runTest {
        val target = target(isEmpty = { false }) { throw IOException("열 수 없음") }

        assertFailsWith<IOException> { target.write {} }
        target.discard()

        assertFalse(deleted)
        assertFalse(target.left)
    }

    /** 열고 나서 모자라면 옛 파일은 이미 비워짐 */
    @Test
    fun an_old_file_is_kept_when_there_is_no_room() = runTest {
        val target = SaveTarget({ file }, { false }, { deleted = true }, { 100L * MEGABYTE })

        assertFailsWith<IOException> { target.requireRoom(99L * MEGABYTE) }
        target.discard()

        assertTrue(target.noRoom)
        assertFalse(target.opened)
        assertFalse(deleted)
    }

    @Test
    fun enough_or_unknown_room_does_not_stop_saving() = runTest {
        listOf<suspend () -> Long?>({ 100L * MEGABYTE }, { null }, { throw IOException("잴 수 없음") }).forEach { room ->
            val target = SaveTarget({ file }, { false }, { deleted = true }, room)

            target.requireRoom(90L * MEGABYTE)

            assertFalse(target.noRoom)
        }
    }

    @Test
    fun an_empty_file_made_by_the_picker_is_removed() = runTest {
        target().discard()

        assertTrue(deleted)
    }

    /** 비어 있는지 모르면 옛 파일일 수 있음 */
    @Test
    fun a_file_of_unknown_size_is_kept() = runTest {
        target(isEmpty = { throw IOException("저장소가 빠짐") }).discard()

        assertFalse(deleted)
    }

    @Test
    fun a_file_that_cannot_be_removed_is_left() = runTest {
        val target = SaveTarget({ file }, { true }, { throw IOException("지울 수 없음") })

        target.discard()

        assertTrue(target.left)
    }

    /** 이미 지운 파일을 다시 지우다 실패해 남았다고 하면 안 됨 */
    @Test
    fun discarding_twice_deletes_once() = runTest {
        var deletes = 0
        val target = SaveTarget({ file }, { true }, { if (deletes++ > 0) throw IOException("이미 없음") })

        target.discard()
        target.discard()

        assertEquals(1, deletes)
        assertFalse(target.left)
    }

    /** 마지막 조각을 적느라 닫기가 오래 걸리는 사이에 멈춘 때 */
    @Test
    fun stopping_while_closing_removes_the_file() = runTest {
        lateinit var target: SaveTarget
        val stopping =
            launch {
                val job = currentCoroutineContext()[Job]!!
                target =
                    target {
                        object : Sink by file {
                            override fun close() = job.cancel()
                        }
                    }
                try {
                    target.write { it.writeUtf8("일기") }
                } catch (stopped: CancellationException) {
                    target.discard()
                    throw stopped
                }
            }
        stopping.join()

        assertFalse(target.saved)
        assertTrue(deleted)
    }

    /** 앱 안의 파일은 사용자가 지울 수 없음 */
    @Test
    fun a_staged_file_never_asks_the_user_to_delete_it() = runTest {
        val target = SaveTarget({ file }, { false }, { throw IOException("지울 수 없음") }, stagedPath = "a.zip")

        assertFailsWith<IOException> { target.write { throw IOException("쓰다 실패") } }
        target.discard()

        assertFalse(target.left)
    }
}
