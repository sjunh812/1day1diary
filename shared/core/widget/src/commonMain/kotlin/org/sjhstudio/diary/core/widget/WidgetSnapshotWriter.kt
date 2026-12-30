package org.sjhstudio.diary.core.widget

import kotlin.coroutines.cancellation.CancellationException
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.data.photo.ThumbnailEncoder
import org.sjhstudio.diary.core.ui.ShownMoodLook

/** 고른 기분 테마의 얼굴을 [Path] 폴더에 그려 둠 */
internal fun interface WidgetFaceWriter {
    suspend fun write(look: ShownMoodLook, directory: Path)
}

/**
 * 위젯 확장과 함께 쓰는 폴더([directory])에 요약, 얼굴, 사진을 적음
 * 그림과 사진을 먼저 두고 요약은 이름 바꾸기로 바꿔, 중간에 멈춰도 요약이 가리키는 파일이 늘 있음
 */
internal class WidgetSnapshotWriter(
    private val fileSystem: FileSystem,
    private val directory: Path,
    private val faces: WidgetFaceWriter,
    private val shrink: ThumbnailEncoder,
    private val samplePhoto: suspend () -> ByteArray = ::widgetSamplePhoto
) {
    /**
     * 일기를 읽지 못하거나, 앱 잠금([locked])인데 쓰지 못하면 앞서 적은 일기 글과 사진이 남으므로 폴더째 지움
     * 요약이 없는 위젯은 "앱을 한 번 열어주세요"를 보임
     */
    suspend fun write(locked: Boolean, read: suspend () -> WidgetContent?) {
        val content = orClear(clear = true, read) ?: return
        orClear(clear = locked) { replace(content) }
    }

    @Suppress("TooGenericExceptionCaught") // 무엇으로 실패하든 지우고 다시 던짐
    private suspend fun <T> orClear(clear: Boolean, block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (clear) fileSystem.deleteRecursively(directory, mustExist = false)
            throw e
        }

    private suspend fun replace(content: WidgetContent) {
        fileSystem.createDirectories(directory)
        val faceFolder = writeFaces(content.setup.look)
        val photos = mutableSetOf<Path>()
        val days = content.days.map { day -> day.copy(memory = day.memory.withPhoto(photos)) }
        val sample = content.sample.copy(memory = content.sample.memory.withSamplePhoto(photos))
        val summary = directory / SUMMARY
        val temporary = directory / "$SUMMARY.tmp"
        fileSystem.write(temporary) {
            writeUtf8(
                SnapshotJson.encodeToString(
                    WidgetSnapshot.serializer(),
                    WidgetSnapshot.of(content.copy(days = days, sample = sample), faceFolder.toString())
                )
            )
        }
        fileSystem.atomicMove(temporary, summary)
        keepOnly(directory / PHOTOS, photos)
        keepOnly(directory / FACES, setOf(faceFolder))
    }

    /** 테마마다 폴더 하나. 다 그린 폴더만 제 이름을 가짐 */
    private suspend fun writeFaces(look: ShownMoodLook): Path {
        val folder = FACES.toPath() / look.folderName()
        val target = directory / folder
        if (fileSystem.exists(target)) return folder
        val temporary = directory / FACES / "$TEMPORARY${look.folderName()}"
        fileSystem.deleteRecursively(temporary, mustExist = false)
        fileSystem.createDirectories(temporary)
        faces.write(look, temporary)
        fileSystem.atomicMove(temporary, target)
        return folder
    }

    private fun WidgetMemory.withPhoto(kept: MutableSet<Path>): WidgetMemory =
        if (this is WidgetMemory.Entry) copy(photo = photo?.let { copyPhoto(it.toPath(), kept) }) else this

    private suspend fun WidgetMemory.withSamplePhoto(kept: MutableSet<Path>): WidgetMemory {
        if (this !is WidgetMemory.Entry) return this
        val relative = PHOTOS.toPath() / SAMPLE_PHOTO
        val target = directory / relative
        if (!fileSystem.exists(target)) {
            val bytes = samplePhoto()
            val temporary = directory / PHOTOS / "$TEMPORARY$SAMPLE_PHOTO"
            fileSystem.createDirectories(directory / PHOTOS)
            fileSystem.write(temporary) { write(bytes) }
            fileSystem.atomicMove(temporary, target)
        }
        kept += relative
        return copy(photo = relative.toString())
    }

    /** 사진 이름이 내용 해시라 이미 있으면 그대로 씀. 사진 하나를 못 옮겨도 글과 기분은 보임 */
    private fun copyPhoto(source: Path, kept: MutableSet<Path>): String? {
        val relative = PHOTOS.toPath() / "${source.name.substringBefore('.')}.jpg"
        val target = directory / relative
        if (!fileSystem.exists(target) && !shrinkPhoto(source, target)) return null
        kept += relative
        return relative.toString()
    }

    private fun shrinkPhoto(source: Path, target: Path): Boolean {
        val temporary = directory / PHOTOS / "$TEMPORARY${target.name}"
        return try {
            fileSystem.createDirectories(directory / PHOTOS)
            shrink.encode(source.toString(), temporary.toString(), WIDGET_PHOTO_SIDE, PHOTO_QUALITY).also {
                if (it) fileSystem.atomicMove(temporary, target)
            }
        } catch (_: IOException) {
            false
        } finally {
            fileSystem.delete(temporary, mustExist = false)
        }
    }

    private fun keepOnly(folder: Path, kept: Set<Path>) {
        val names = kept.mapTo(HashSet()) { it.name }
        fileSystem.listOrNull(folder).orEmpty().filter { it.name !in names }.forEach { fileSystem.deleteRecursively(it) }
    }

    private companion object {
        const val SUMMARY = "snapshot.json"
        const val FACES = "faces"
        const val PHOTOS = "photos"
        const val SAMPLE_PHOTO = "sample.jpg"
        const val PHOTO_QUALITY = 85
        const val TEMPORARY = "tmp-"
    }
}

/** 얼굴 그림을 바꾸면 끝 번호를 올려 다시 그리게 함 */
private fun ShownMoodLook.folderName(): String =
    listOf(theme.name, sticker, hair.name, skin.name, glasses, FACES_VERSION).joinToString("-").lowercase()

/** 그림이나 폴더 꼴을 바꾸면 올림. 그러지 않으면 업데이트해도 옛 그림이 남음 */
private const val FACES_VERSION = 5
