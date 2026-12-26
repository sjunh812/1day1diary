package org.sjhstudio.diary.core.export

import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * `PdfDocument.writeTo`는 공간 부족 같은 쓰기 실패를 알리지 않음(AOSP `CreateJavaOutputStreamAdaptor.cpp`)
 * 첫 실패를 기억했다가 [write]가 끝나면 던짐
 */
internal fun writeOrThrow(out: OutputStream, write: (OutputStream) -> Unit) {
    val output = FailureKeepingOutput(out)
    write(output)
    output.failure?.let { throw it }
}

private class FailureKeepingOutput(out: OutputStream) : FilterOutputStream(out) {
    var failure: IOException? = null
        private set

    override fun write(b: Int) = keeping { out.write(b) }

    override fun write(b: ByteArray, off: Int, len: Int) = keeping { out.write(b, off, len) }

    override fun flush() = keeping { out.flush() }

    private inline fun keeping(block: () -> Unit) {
        failure?.let { throw it }
        try {
            block()
        } catch (e: IOException) {
            failure = e
            throw e
        }
    }
}
