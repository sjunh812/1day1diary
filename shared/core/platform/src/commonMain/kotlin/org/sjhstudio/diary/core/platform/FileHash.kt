package org.sjhstudio.diary.core.platform

import okio.FileSystem
import okio.HashingSink
import okio.IOException
import okio.Path
import okio.blackholeSink
import okio.buffer
import okio.use

/** 파일을 스트림으로 읽어 잰 SHA-256(소문자 hex). 큰 사진도 메모리에 다 올리지 않음 */
fun FileSystem.sha256Hex(path: Path): String {
    val sink = HashingSink.sha256(blackholeSink())
    sink.buffer().use { out -> source(path).use { out.writeAll(it) } }
    return sink.hash.hex()
}

/**
 * 파일이 내용 확인값 [sha256]과 같은지
 * 없거나 읽지 못하면 온전하지 않음. 사진 한 장 때문에 백업·복원·이전 전체가 멈추지 않게 함
 */
fun FileSystem.isIntact(path: Path, sha256: String): Boolean = try {
    sha256Hex(path) == sha256
} catch (_: IOException) {
    false
}
