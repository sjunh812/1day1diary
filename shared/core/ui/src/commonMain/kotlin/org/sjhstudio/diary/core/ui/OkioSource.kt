package org.sjhstudio.diary.core.ui

import kotlinx.io.RawSource
import kotlinx.io.readByteArray
import okio.Buffer
import okio.Source
import okio.Timeout

/**
 * FileKit은 kotlinx-io, 백업·내보내기 코드는 Okio를 씀
 * 파일을 통째로 메모리에 올리지 않고 스트리밍으로 보냄
 */
class OkioSource(private val raw: RawSource) : Source {
    override fun read(sink: Buffer, byteCount: Long): Long {
        val chunk = kotlinx.io.Buffer()
        val read = raw.readAtMostTo(chunk, minOf(byteCount, CHUNK))
        if (read > 0) sink.write(chunk.readByteArray())
        return read
    }

    override fun timeout() = Timeout.NONE

    override fun close() = raw.close()
}

private const val CHUNK = 64 * 1024L
