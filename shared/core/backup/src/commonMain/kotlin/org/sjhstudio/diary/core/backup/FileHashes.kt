package org.sjhstudio.diary.core.backup

import okio.Buffer
import okio.FileSystem
import okio.HashingSink
import okio.IOException
import okio.Path
import okio.blackholeSink
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.platform.sha256Hex

/**
 * 파일 내용 확인값
 * 소문자 hex
 * 드라이브의 `sha256Checksum`, `md5Checksum`과 그대로 견줌
 */
data class FileHashes(val sha256: String, val md5: String, val byteSize: Long)

/**
 * 파일을 스트리밍으로 읽으며 계산
 * 사진 하나를 통째로 메모리에 올리지 않음
 */
fun FileSystem.hashes(path: Path): FileHashes {
    val sha256 = HashingSink.sha256(blackholeSink())
    val md5 = HashingSink.md5(blackholeSink())
    var size = 0L
    source(path).use { raw ->
        raw.buffer().use { source ->
            val buffer = Buffer()
            while (true) {
                val read = source.read(buffer, CHUNK)
                if (read < 0) break
                size += read
                val copy = buffer.copy()
                sha256.write(buffer, read)
                md5.write(copy, read)
            }
        }
    }
    return FileHashes(sha256.hash.hex(), md5.hash.hex(), size)
}

/**
 * 사진 파일이 내용 확인값 [sha256]과 같은지
 * 없거나 읽지 못하면 온전하지 않음. 한 장 때문에 복원·백업 전체가 멈추지 않게 함
 */
fun FileSystem.isIntact(path: Path, sha256: String): Boolean = try {
    sha256Hex(path) == sha256
} catch (_: IOException) {
    false
}

private const val CHUNK = 64L * 1024
