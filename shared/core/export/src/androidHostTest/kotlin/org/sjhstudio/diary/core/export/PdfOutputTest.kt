package org.sjhstudio.diary.core.export

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PdfOutputTest {
    /** 공간이 [room]바이트 남은 기기 */
    private class FullDisk(private val room: Int) : OutputStream() {
        var written = 0
        override fun write(b: Int) {
            if (written >= room) throw IOException("ENOSPC")
            written++
        }
    }

    /** `PdfDocument.writeTo`처럼 실패를 삼키고 끝까지 씀 */
    private fun swallowing(out: OutputStream) {
        var lost = 0
        repeat(3) {
            try {
                out.write(ByteArray(4))
            } catch (_: IOException) {
                lost++
            }
        }
    }

    @Test
    fun aCutFileIsAFailure() {
        val disk = FullDisk(room = 6)

        val failure = assertFailsWith<IOException> { writeOrThrow(disk, ::swallowing) }

        assertEquals("ENOSPC", failure.message)
        assertEquals(6, disk.written)
    }

    @Test
    fun aWholeFileIsWrittenAsIs() {
        val out = ByteArrayOutputStream()

        writeOrThrow(out) { it.write(byteArrayOf(1, 2, 3)) }

        assertContentEquals(byteArrayOf(1, 2, 3), out.toByteArray())
    }
}
