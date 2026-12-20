package org.sjhstudio.diary.core.drive

import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.content.ChannelWriterContent
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CancellationException
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use

internal const val TRANSFER_BUFFER = 64 * 1024

/**
 * 기기 파일을 흘려 보내는 요청
 * 본문 쓰는 쪽에서 던지면 엔진마다 끝나는 모양이 달라 적어 두고 본문을 짧게 끝냄
 */
internal suspend fun sendingFile(
    contentType: ContentType,
    length: Long,
    write: suspend ByteWriteChannel.() -> Unit,
    send: suspend (ChannelWriterContent) -> HttpResponse
): HttpResponse {
    var unreadable: DriveLocalFileFailure? = null
    val content =
        ChannelWriterContent(
            body = {
                try {
                    write()
                } catch (error: DriveLocalFileFailure) {
                    unreadable = error
                }
            },
            contentType = contentType,
            contentLength = length
        )
    // 파일을 읽지 못해 본문이 짧아지면 전송 오류보다 원래 원인을 먼저 알린다.
    val sent = runCatching { send(content) }.onFailure { error ->
        if (error is CancellationException || error !is Exception) throw error
    }
    unreadable?.let { throw it }
    return sent.getOrThrow()
}

/** 파일의 [from]부터 [length]바이트 */
internal suspend fun ByteWriteChannel.writeFile(fileSystem: FileSystem, path: Path, from: Long, length: Long) {
    onDevice { fileSystem.source(path) }.use { raw ->
        raw.buffer().use { source ->
            onDevice { source.skip(from) }
            val buffer = ByteArray(TRANSFER_BUFFER)
            var left = length
            while (left > 0) {
                val read = onDevice { source.read(buffer, 0, minOf(left, TRANSFER_BUFFER.toLong()).toInt()) }
                // 크기를 잰 뒤 파일이 짧아짐. 네트워크 실패로 다시 보내지 않고 기기 파일 문제로 알림
                if (read < 0) throw DriveLocalFileFailure()
                writeFully(buffer, 0, read)
                left -= read
            }
        }
    }
}

/**
 * 기기 파일을 다루는 일
 * 드라이브 호출과 달리 실패해도 재시도하지 않음
 */
internal inline fun <T> onDevice(block: () -> T): T = try {
    block()
} catch (_: IOException) {
    throw DriveLocalFileFailure()
}
