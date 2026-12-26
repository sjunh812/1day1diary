package org.sjhstudio.diary.core.platform

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.sink
import kotlinx.io.RawSink
import okio.Buffer
import okio.Sink
import okio.Timeout

actual fun PlatformFile.saveTarget() = SaveTarget(
    open = { OkioSink(sink()) },
    // 창이 만든 빈 파일은 FileKit이 이미 지움
    isEmpty = { false },
    // 저장 장치가 빠져 파일이 보이지 않으면 지우지 못한 것
    delete = { delete(mustExist = true) }
)

/** FileKit은 kotlinx-io, 백업·내보내기 코드는 Okio를 씀 */
private class OkioSink(private val raw: RawSink) : Sink {
    override fun write(source: Buffer, byteCount: Long) {
        val chunk = kotlinx.io.Buffer()
        var left = byteCount
        while (left > 0) {
            val size = minOf(left, CHUNK)
            chunk.write(source.readByteArray(size))
            raw.write(chunk, size)
            left -= size
        }
    }

    override fun flush() = raw.flush()

    override fun timeout() = Timeout.NONE

    override fun close() = raw.close()

    private companion object {
        const val CHUNK = 64 * 1024L
    }
}
