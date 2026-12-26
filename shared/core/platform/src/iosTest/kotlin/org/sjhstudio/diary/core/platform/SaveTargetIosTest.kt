package org.sjhstudio.diary.core.platform

import io.github.vinceglb.filekit.PlatformFile
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.SYSTEM
import platform.Foundation.NSURL

class SaveTargetIosTest {
    private val files = FileSystem.SYSTEM
    private val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "save-target-${Random.nextLong()}.zip"
    private val target = PlatformFile(NSURL.fileURLWithPath(path.toString())).saveTarget()

    @AfterTest
    fun remove() = files.delete(path)

    @Test
    fun a_finished_file_stays() = runTest {
        target.write { it.writeUtf8("다 쓴 파일") }
        target.discard()

        assertTrue(target.saved)
        assertEquals("다 쓴 파일", files.read(path) { readUtf8() })
    }

    @Test
    fun a_half_written_file_is_removed() = runTest {
        stopWhileWriting()
        target.discard()

        assertFalse(files.exists(path))
        assertFalse(target.left)
    }

    /** 저장 장치가 빠지면 파일이 보이지 않아 지울 수 없음. 지웠다고 하지 않음 */
    @Test
    fun a_file_out_of_reach_is_told_as_left() = runTest {
        stopWhileWriting()
        files.delete(path)
        target.discard()

        assertTrue(target.left)
    }

    private suspend fun stopWhileWriting() {
        assertFailsWith<IOException> {
            target.write {
                it.writeUtf8("쓰다 만 파일")
                throw IOException("멈춤")
            }
        }
    }
}
