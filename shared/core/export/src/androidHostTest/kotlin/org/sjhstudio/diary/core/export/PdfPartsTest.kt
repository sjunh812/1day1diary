package org.sjhstudio.diary.core.export

import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.sjhstudio.diary.core.model.quietly

class PdfPartsTest {
    private val folder = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        folder.deleteRecursively()
    }

    /** 쓰다 실패해도 알리지 않는 `PdfDocument` */
    private class SilentDocument : PdfDocument() {
        override fun writeTo(out: OutputStream) {
            out.write(1)
            // 쓰는 도중 실패하도록 흐름을 닫음
            out.close()
            quietly { out.write(1) }
        }

        override fun close() = Unit
    }

    /** 끝이 잘린 PDF를 다 만들었다고 하지 않음 */
    @Test
    fun aCutPartIsAFailureAndLeavesNothing() {
        val parts = PdfParts(File(folder, "일기.pdf"), ::SilentDocument)

        assertFailsWith<IOException> { parts.finish() }

        assertEquals(emptyList(), folder.list().orEmpty().toList())
    }
}
