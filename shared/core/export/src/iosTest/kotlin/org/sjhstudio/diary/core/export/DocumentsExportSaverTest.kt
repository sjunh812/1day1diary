package org.sjhstudio.diary.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.fakefilesystem.FakeFileSystem

class DocumentsExportSaverTest {
    private val files = FakeFileSystem()
    private val source = "/share/일기.pdf"
    private val target = "/documents/일기.pdf".toPath()

    init {
        files.createDirectories("/share".toPath())
        files.write(source.toPath()) { writeUtf8("일기") }
    }

    @Test
    fun a_file_is_put_in_documents() = runTest {
        val saver = DocumentsExportSaver({ Long.MAX_VALUE }, "/documents", files)

        assertEquals(ExportPlace.AppFolder, saver.save(source, "일기.pdf", "application/pdf", ""))

        assertEquals("일기", files.read(target) { readUtf8() })
        assertEquals("일기", files.read(source.toPath()) { readUtf8() })
        assertEquals(1, files.list("/share".toPath()).size)
    }

    /** 복사하다 앱이 꺼져도 파일 앱에 잘린 파일이 남지 않음 */
    @Test
    fun the_file_shows_up_only_when_it_is_whole() = runTest {
        var early = false
        val watching =
            object : ForwardingFileSystem(files) {
                override fun sink(file: Path, mustCreate: Boolean): Sink {
                    early = early || file.parent == target.parent
                    return super.sink(file, mustCreate)
                }
            }

        DocumentsExportSaver({ Long.MAX_VALUE }, "/documents", watching).save(source, "일기.pdf", "application/pdf", "")

        assertFalse(early)
        assertEquals("일기", files.read(target) { readUtf8() })
    }

    /** 쓰다 만 파일을 지우면 공간이 다시 생겨도 까닭은 공간 부족 */
    @Test
    fun a_disk_filled_by_the_copy_is_reported_as_no_space() = runTest {
        val full =
            object : ForwardingFileSystem(files) {
                override fun sink(file: Path, mustCreate: Boolean): Sink {
                    val real = super.sink(file, mustCreate)
                    return object : Sink by real {
                        override fun write(source: Buffer, byteCount: Long) = throw IOException("full")
                    }
                }
            }
        val copy = "$source.copy".toPath()
        val saver = DocumentsExportSaver({ if (files.exists(copy)) 0 else Long.MAX_VALUE }, "/documents", full)

        val error = assertFailsWith<ExportSaveException> { saver.save(source, "일기.pdf", "application/pdf", "") }

        assertEquals(ExportProgress.Reason.NoSpace, error.reason)
        assertFalse(files.exists(copy))
        assertFalse(files.exists(target))
    }
}
