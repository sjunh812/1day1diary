package org.sjhstudio.diary.core.migration

import okio.FileSystem
import okio.HashingSink
import okio.Path
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.data.photo.PhotoStore
import org.sjhstudio.diary.core.data.photo.ThumbnailEncoder
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.isIntact
import org.sjhstudio.diary.core.platform.sha256Hex

internal class CopiedPhoto(val fileName: String, val sha256: String, val bytes: Long, val size: Pair<Int, Int>?)

/**
 * 사진 파일을 내용 해시 이름으로 [mediaDir]에 둠
 * 임시 이름으로 쓰고 해시를 다시 잰 뒤 이름을 바꿈
 * 같은 해시가 이미 있으면 복사하지 않음(같은 파일 두 번, 다시 시도)
 */
internal class PhotoCopier(
    private val fileSystem: FileSystem,
    private val mediaDir: Path,
    private val imageSize: ImageSizeReader,
    private val newId: () -> String,
    private val shrink: ThumbnailEncoder?
) {
    fun verify(fileName: String): Boolean {
        val path = mediaDir / fileName
        return fileSystem.isIntact(path, fileName.substringBefore('.')) && hasContent(path)
    }

    /**
     * 앞선 시도가 옮겨 둔 사본. 캐시의 원본은 그사이 OS가 지울 수 있음(헌법 I)
     * 없거나 이름에 든 해시와 내용이 다르면 null, 읽지 못하면 던짐
     */
    fun earlierCopy(sha256: String, fragment: String): CopiedPhoto? {
        val names = PhotoPaths.extensions(fragment).map { PhotoPaths.fileName(sha256, it) }
        val name = names.firstOrNull { hasContent(mediaDir / it) && fileSystem.sha256Hex(mediaDir / it) == sha256 } ?: return null
        return placed(name, sha256)
    }

    fun copy(source: Path): CopiedPhoto? {
        val meta = fileSystem.metadataOrNull(source)?.takeIf { it.isRegularFile && it.size != 0L } ?: return null
        fileSystem.createDirectories(mediaDir)
        // 줄이다 예외가 나도 사진을 잃지 않게 원본 복사로 넘어감
        return runCatching { shrunk(source) }.getOrNull() ?: copyOriginal(source, meta.size)
    }

    /**
     * 내용이 [fileName]의 해시와 같은 파일을 그 이름으로 둠
     * 줄이면 해시가 달라지므로 원본과 줄인 사본 가운데 해시가 맞는 쪽을 씀
     */
    fun bringExact(source: Path, fileName: String) {
        if (fileSystem.metadataOrNull(source)?.isRegularFile != true) return
        fileSystem.createDirectories(mediaDir)
        val sha256 = fileName.substringBefore('.')
        if (fileSystem.sha256Hex(source) == sha256) {
            staged(".tmp") { temp ->
                fileSystem.copy(source, temp)
                place(temp, fileName, sha256)
            }
        } else {
            quietly { shrunk(source, wanted = sha256) }
        }
    }

    private fun hasContent(path: Path): Boolean = (fileSystem.metadataOrNull(path)?.size ?: 0L) > 0L

    private fun copyOriginal(source: Path, size: Long?): CopiedPhoto {
        val head = fileSystem.read(source) { readByteArray(minOf(HEAD_BYTES, size ?: HEAD_BYTES)) }
        return staged(".tmp") { temp ->
            val hashing = HashingSink.sha256(fileSystem.sink(temp))
            val bytes = hashing.buffer().use { sink -> fileSystem.source(source).use { sink.writeAll(it) } }
            check(bytes > 0 && (size == null || bytes == size)) { "사진을 끝까지 읽지 못함" }
            val sha256 = hashing.hash.hex()
            place(temp, PhotoPaths.fileName(sha256, PhotoPaths.extension(source.toString(), head)), sha256)
        }
    }

    /** 큰 사진이면 줄인 JPEG 사본. 작거나, 줄이지 못하거나, [wanted]와 내용이 다르면 null */
    private fun shrunk(source: Path, wanted: String? = null): CopiedPhoto? {
        val encoder = shrink?.takeIf { isLarge(source) } ?: return null
        return staged(".jpg") { temp ->
            val written = encoder.encode(source.toString(), temp.toString(), PhotoStore.MAX_SIDE, PhotoStore.QUALITY)
            val usable = written && hasContent(temp) && imageSize.read(temp.toString()) != null
            val sha256 = if (usable) fileSystem.sha256Hex(temp) else null
            sha256?.takeIf { wanted == null || it == wanted }?.let { place(temp, PhotoPaths.fileName(it, "jpg"), it) }
        }
    }

    private fun isLarge(source: Path): Boolean =
        imageSize.read(source.toString())?.let { (w, h) -> maxOf(w, h) > PhotoStore.MAX_SIDE } == true

    /** 임시 이름으로 쓰고, 옮기지 못한 것은 지움 */
    private inline fun <T> staged(suffix: String, write: (Path) -> T): T {
        val temp = mediaDir / ".import-${newId()}$suffix"
        try {
            return write(temp)
        } finally {
            fileSystem.delete(temp, mustExist = false)
        }
    }

    /** 다 쓴 사본을 해시 이름으로 둠. 같은 사진이 이미 있으면 그것을 씀 */
    private fun place(temp: Path, fileName: String, sha256: String): CopiedPhoto {
        if (!fileSystem.isIntact(mediaDir / fileName, sha256)) {
            check(fileSystem.sha256Hex(temp) == sha256) { "복사본 해시가 다르다" }
            fileSystem.atomicMove(temp, mediaDir / fileName)
        }
        return placed(fileName, sha256)
    }

    private fun placed(fileName: String, sha256: String): CopiedPhoto {
        val path = mediaDir / fileName
        return CopiedPhoto(fileName, sha256, fileSystem.metadata(path).size ?: 0, imageSize.read(path.toString()))
    }

    private companion object {
        const val HEAD_BYTES = 16L
    }
}
