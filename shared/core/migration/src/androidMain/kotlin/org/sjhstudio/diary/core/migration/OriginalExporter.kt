package org.sjhstudio.diary.core.migration

import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import okio.FileSystem
import okio.Path
import okio.blackholeSink
import okio.buffer
import okio.sink
import okio.use
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.platform.SaveTarget

/**
 * 원본 파일 내보내기(contracts/migration-flow.md "원본 내보내기")
 * 사용자가 저장 창에서 고른 곳에 zip을 씀
 * 담는 것: `legacy-snapshot/`의 파일 전부(설정은 비밀번호 줄을 뺀 사본),
 * `media/`의 이전 사진, `README.txt`
 * 사본에 없거나 사본을 읽을 수 없는 파일은 원본에서 읽어 같은 자리에 담음
 * 원본은 읽기만 하고 SQLite 연결은 열지 않음
 * 담을 것을 모두 읽어본 뒤에 자리를 엶. 이미 내용이 있는 파일에는 쓰지 않음
 * 일기 파일(`note.db`)을 읽을 수 없으면 실패. 일기 없는 묶음을 내보냈다고 하지 않기 위함
 */
class OriginalExporter(private val fileSystem: FileSystem, private val paths: MigrationPaths) {
    /** 읽을 수 없는 파일은 빼고 씀. 빠진 파일이 없으면 true */
    suspend fun write(target: SaveTarget, readme: String): Boolean {
        val records = records()
        val diary = paths.legacy.noteDb.name
        check(records.values.any { it != null } && (diary !in records || records[diary] != null)) { "담을 파일이 없다" }
        val (photos, unreadable) = legacyPhotos().partition(::isReadable)
        target.requireEmpty()
        // 압축하기 전 크기
        target.requireRoom((records.values.filterNotNull() + photos).sumOf { fileSystem.metadata(it).size ?: 0 })
        target.write { sink ->
            ZipOutputStream(sink.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("README.txt"))
                zip.write(readme.encodeToByteArray())
                zip.closeEntry()
                for (file in records.values.filterNotNull()) addOriginal(zip, file)
                for (photo in photos) add(zip, "media/${photo.name}", photo)
            }
        }
        // 목록에만 있고 파일이 없는 사진은 옮긴 뒤 삭제한 사진과 가를 수 없어 빠진 파일로 세지 않음
        return unreadable.isEmpty() && null !in records.values
    }

    /** 이름마다 담을 파일. 사본이 먼저이고 읽을 수 있는 것이 없으면 null */
    private fun records(): Map<String, Path?> =
        (copies() + originals()).groupBy { it.name }.mapValues { (_, files) -> files.firstOrNull(::isReadable) }

    private fun copies(): List<Path> = if (fileSystem.exists(paths.snapshotDir)) {
        fileSystem.list(paths.snapshotDir).filter { fileSystem.metadataOrNull(it)?.isRegularFile == true && !it.name.endsWith(".tmp") }
    } else {
        emptyList()
    }

    private fun originals(): List<Path> = with(paths.legacy) {
        listOf(noteDb, noteDbWal, noteDbShm, prefXml, pref2Xml).filter(fileSystem::exists)
    }

    /** 사본처럼 설정에서 비밀번호 줄 제외 */
    private fun addOriginal(zip: ZipOutputStream, file: Path) {
        if (file.name != paths.legacy.prefXml.name) {
            add(zip, "$FOLDER/${file.name}", file)
            return
        }
        zip.putNextEntry(ZipEntry("$FOLDER/${file.name}"))
        zip.write(LegacyPrefs.withoutPassword(fileSystem.read(file) { readUtf8() }).encodeToByteArray())
        zip.closeEntry()
    }

    /**
     * `photos.json`에 적힌 이전 사진만 담음. 새로 붙인 사진은 이전과 무관
     * 목록을 읽을 수 없으면 가릴 길이 없어 모두 담음
     */
    private fun legacyPhotos(): List<Path> {
        if (!fileSystem.exists(paths.photosJson) || !fileSystem.exists(paths.mediaDir)) return emptyList()
        val moved = orElseOnFailure(null) { PhotoRecordFile(fileSystem, paths).read().mapNotNull { it.copySha256 }.toSet() }
        return fileSystem.list(paths.mediaDir).filter { moved == null || it.name.substringBefore('.') in moved }.sorted()
    }

    /** 끝까지 읽어봄. 파일 하나 때문에 일기까지 내보내지 못하는 일이 없게 함 */
    private fun isReadable(file: Path): Boolean = orElseOnFailure(false) {
        val bytes = fileSystem.read(file) { readAll(blackholeSink()) }
        bytes > 0 || (file.name != paths.legacy.noteDb.name && file.parent != paths.mediaDir)
    }

    private fun add(zip: ZipOutputStream, name: String, file: Path) {
        zip.putNextEntry(ZipEntry(name))
        val sink = zip.sink().buffer()
        fileSystem.source(file).use { sink.writeAll(it) }
        sink.emit()
        zip.closeEntry()
    }

    private companion object {
        const val FOLDER = "legacy-snapshot"
    }
}
