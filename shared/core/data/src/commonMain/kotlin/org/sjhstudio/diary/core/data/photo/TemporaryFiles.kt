package org.sjhstudio.diary.core.data.photo

import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path

/** 다 쓴 뒤에도 시스템 임시 폴더에 남는 사본 */
fun interface TemporaryFiles {
    suspend fun clean(now: Instant)
}

/**
 * FileKit은 찍은 사진을 `<UUID>.jpg`로, iOS에서 고른 사진을 `<UUID>/<순서>/<이름>`으로 복사해 두고 지우지 않음
 * 찍는 동안 앱이 꺼졌다가 이어질 수 있어 하루 지난 것만 지움
 * 안드로이드 캐시 폴더에는 옛 앱의 사진 원본(`temp_file_…`)도 있어 이름이 UUID인 것만 지움(헌법 I)
 */
class DefaultTemporaryFiles(
    private val fileSystem: FileSystem,
    private val directories: List<Path>,
    /** 예전 버전이 디스크에 남긴 네트워크 캐시 비우기 */
    private val clearNetworkCache: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : TemporaryFiles {
    override suspend fun clean(now: Instant) = withContext(io) {
        clearNetworkCache()
        directories.flatMap { fileSystem.listOrNull(it).orEmpty() }
            .filter { PICKED_COPY.matches(it.name) && fileSystem.isOlderThan(it, now - 1.days) }
            .forEach { fileSystem.deleteRecursively(it) }
    }

    private companion object {
        val PICKED_COPY = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}(\\.jpg)?")
    }
}

/** 시각을 읽지 못하면 거짓. 지워도 되는지 모르는 파일은 남김 */
internal fun FileSystem.isOlderThan(file: Path, before: Instant): Boolean =
    metadataOrNull(file)?.lastModifiedAtMillis?.let { it < before.toEpochMilliseconds() } == true
