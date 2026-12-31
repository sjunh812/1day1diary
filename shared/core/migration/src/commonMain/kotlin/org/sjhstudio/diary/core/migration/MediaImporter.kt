package org.sjhstudio.diary.core.migration

import kotlin.time.Clock
import kotlinx.serialization.Serializable
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.data.photo.PhotoStore
import org.sjhstudio.diary.core.data.photo.ThumbnailEncoder
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus

/**
 * EXIF 방향을 반영한 사진 가로세로
 * 읽지 못하면 null(Android `BitmapFactory` + `ExifInterface`)
 */
fun interface ImageSizeReader {
    fun read(path: String): Pair<Int, Int>?
}

/**
 * `photos.json` 한 줄: 레거시 경로 → 해시
 * 사진 자체는 `media/`에 있음
 */
@Serializable
data class PhotoRecord(
    val path: String,
    val sha256: String?,
    val size: Long?,
    /** 읽지 못해 빠진 사본의 해시. 사본은 멀쩡할 수 있어 다시 찾을 때 씀 */
    val rejectedSha256: String? = null
) {
    /** 이미 옮겨 둔 사본이 있다면 그 해시 */
    val copySha256: String? get() = sha256 ?: rejectedSha256

    fun rejected() = copy(sha256 = null, size = null, rejectedSha256 = copySha256)
}

/** 사진 조각 하나를 옮긴 결과 */
data class ImportedPhoto(val media: Media, val record: PhotoRecord) {
    val found: Boolean get() = media.status == MediaStatus.NORMAL
}

/**
 * 옛 앱 사진을 `media/<sha256>.<ext>`로 한 번만 복사(contracts/legacy-mapping.md "사진")
 * 원본(캐시 사진)은 읽기만 함
 * 긴 변이 [PhotoStore.MAX_SIDE]를 넘는 사진은 새로 붙인 사진처럼 줄인 사본을 둠. 백업이 드라이브를 덜 씀
 * 줄이지 못하면 원본 그대로 복사해 사진을 잃지 않음
 * 이전이 실패해도 `media/`의 사본은 지우지 않음
 */
class MediaImporter(
    fileSystem: FileSystem,
    mediaDir: Path,
    imageSize: ImageSizeReader,
    private val clock: Clock,
    private val newId: () -> String,
    /** 큰 사진을 줄이는 인코더. 없으면 모두 그대로 복사 */
    shrink: ThumbnailEncoder? = null
) {
    private val files = PhotoCopier(fileSystem, mediaDir, imageSize, newId, shrink)

    /** [known]은 앞선 시도가 적어 둔 목록. 캐시가 바뀌어도 검증한 사본을 먼저 씀 */
    fun import(entryId: String, fragments: List<String>, known: Map<String, PhotoRecord> = emptyMap()): List<ImportedPhoto> =
        fragments.mapIndexed { order, fragment -> importOne(entryId, order, fragment, known[fragment]?.copySha256) }

    /**
     * 조각 하나
     * 찾지 못하거나 읽다 실패하면 `missing` 줄
     */
    fun importOne(entryId: String, sortOrder: Int, fragment: String, knownSha256: String? = null): ImportedPhoto {
        val now = clock.now()
        val earlier = knownSha256?.let { runCatching { files.earlierCopy(it, fragment) } }
        val saved = earlier?.getOrNull()
        val copied = saved?.takeIf { it.size != null }
            ?: PhotoPaths.candidates(fragment).firstNotNullOfOrNull { runCatching { files.copy(it.toPath()) }.getOrNull() }
                ?.takeIf { saved == null || it.size != null }
            ?: saved
        val media =
            Media(
                id = newId(),
                entryId = entryId,
                sortOrder = sortOrder,
                status = if (copied != null) MediaStatus.NORMAL else MediaStatus.MISSING,
                fileName = copied?.fileName,
                sha256 = copied?.sha256,
                width = copied?.size?.first,
                height = copied?.size?.second,
                byteSize = copied?.bytes,
                legacyPath = fragment,
                createdAt = now
            )
        // 이번에도 읽지 못한 사본은 잊지 않고 다음에 다시 봄
        val unread = knownSha256.takeIf { copied == null && earlier?.isFailure == true }
        return ImportedPhoto(media, PhotoRecord(fragment, copied?.sha256, copied?.bytes, unread))
    }

    /** 백업에서 [fileName]으로 기다리는 사진의 원본을 그 이름 그대로 둠. 있으면 다시 두지 않음 */
    fun bringExact(fragment: String, fileName: String) {
        for (source in PhotoPaths.candidates(fragment)) {
            if (files.verify(fileName)) return
            files.bringExact(source.toPath(), fileName)
        }
    }

    /** 다시 잰 해시가 파일 이름과 같은지(검증 단계) */
    fun verify(fileName: String): Boolean = files.verify(fileName)
}
