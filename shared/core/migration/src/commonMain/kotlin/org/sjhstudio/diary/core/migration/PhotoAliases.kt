package org.sjhstudio.diary.core.migration

import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.Path

/** 내용이 같은 사진을 한 장으로 합치며 일기에서 사라진 옛 경로. 경로 원문은 남기지 않음 */
internal class PhotoAliases(private val fileSystem: FileSystem, workDir: Path) {
    private val directory = workDir / "legacy-photo-aliases"

    private fun file(entryId: String, path: String) = directory / "$entryId\u0000$path".encodeUtf8().sha256().hex()

    fun hashOf(entryId: String, path: String): String? {
        val file = file(entryId, path)
        return if (fileSystem.exists(file)) fileSystem.read(file) { readUtf8() } else null
    }

    fun remember(entryId: String, path: String, hash: String) {
        if (hashOf(entryId, path) == hash) return
        fileSystem.createDirectories(directory)
        val target = file(entryId, path)
        val temp = directory / "${target.name}.tmp"
        fileSystem.write(temp) { writeUtf8(hash) }
        fileSystem.atomicMove(temp, target)
    }
}
