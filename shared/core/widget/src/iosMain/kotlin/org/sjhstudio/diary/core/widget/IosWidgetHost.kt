package org.sjhstudio.diary.core.widget

import kotlin.concurrent.Volatile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.sjhstudio.diary.core.platform.ImageDecoder
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey

/**
 * 위젯 확장이 읽는 요약을 App Group 폴더에 적고 다시 그리게 함
 * 폴더를 못 쓰는 빌드(서명 없는 시험 앱)는 아무것도 하지 않음
 */
class IosWidgetHost(
    private val repository: WidgetRepository,
    private val reload: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    folder: () -> Path? = ::sharedDirectory
) : WidgetHost {
    private val directory: Path? by lazy(folder)

    @Volatile
    override var missed = false
        private set

    override suspend fun refresh() {
        val folder = directory ?: return
        missed = true
        try {
            withContext(io) {
                WidgetSnapshotWriter(FileSystem.SYSTEM, folder, IosWidgetFaces(FileSystem.SYSTEM), ImageDecoder::writeThumbnail)
                    .write(repository.setup.first().locked) { repository.read(DAYS) }
            }
            missed = false
        } finally {
            withContext(Dispatchers.Main) { reload() }
        }
    }

    private companion object {
        /** 앱을 열지 않아도 한 달은 맞게 보임. 서쪽 나라로 가면 날짜가 되돌아가 어제도 둠 */
        val DAYS = -1..30
    }
}

/** 다시 만들 수 있는 일기 사본이라 iCloud·기기 백업에서 뺌 */
@OptIn(ExperimentalForeignApi::class)
private fun sharedDirectory(): Path? {
    val group = NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(APP_GROUP)?.path ?: return null
    // 폴더를 지웠다 다시 만들어도 백업에서 빠지게 바깥 폴더에 표시
    val parent = "$group/$BACKUP_EXCLUDED"
    NSFileManager.defaultManager.createDirectoryAtPath(parent, withIntermediateDirectories = true, attributes = null, error = null)
    NSURL.fileURLWithPath(parent, isDirectory = true)
        .setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
    return parent.toPath() / "widget"
}

/** `iosApp/project.yml`, `iosApp/DiaryWidgets`와 같은 값 */
private const val APP_GROUP = "group.org.sjhstudio.diary"
private const val BACKUP_EXCLUDED = "nobackup"
