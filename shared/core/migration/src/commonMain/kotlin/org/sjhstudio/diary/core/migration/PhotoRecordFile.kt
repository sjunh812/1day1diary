package org.sjhstudio.diary.core.migration

import kotlinx.serialization.builtins.ListSerializer
import okio.FileSystem

/** 옮긴 사진 목록(`photos.json`). 다시 시작할 때 이미 옮긴 사진은 건너뜀 */
internal class PhotoRecordFile(private val fileSystem: FileSystem, private val paths: MigrationPaths) {
    fun read(): List<PhotoRecord> = text()?.let(::decode).orEmpty()

    /**
     * 내용이 깨진 목록은 어느 사본인지 알 길이 없어 빈 목록과 같음
     * 읽기 오류는 그대로 던짐. 빈 목록으로 보고 덮어쓰면 멀쩡한 사본을 잊음
     */
    fun readUnlessBroken(): List<PhotoRecord> = text()?.let { runCatching { decode(it) }.getOrNull() }.orEmpty()

    private fun text(): String? = if (fileSystem.exists(paths.photosJson)) fileSystem.read(paths.photosJson) { readUtf8() } else null

    private fun decode(text: String): List<PhotoRecord> =
        LegacySnapshotter.JSON.decodeFromString(ListSerializer(PhotoRecord.serializer()), text)

    fun write(records: List<PhotoRecord>) {
        fileSystem.createDirectories(paths.snapshotDir)
        val temp = paths.snapshotDir / "photos.json.tmp"
        fileSystem.write(temp) { writeUtf8(LegacySnapshotter.JSON.encodeToString(ListSerializer(PhotoRecord.serializer()), records)) }
        fileSystem.atomicMove(temp, paths.photosJson)
    }
}
