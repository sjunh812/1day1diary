package org.sjhstudio.diary.core.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual class AppFiles {
    // Application Support는 사용자에게 보이지 않고 시스템이 비우지 않는 앱 전용 자리
    private val root: String = userDirectory(NSApplicationSupportDirectory)
    private val temporary: String = NSTemporaryDirectory().trimEnd('/')

    actual val databasePath: String = "$root/diary.db"
    actual val mediaDirectory: String = "$root/media"
    actual val thumbnailDirectory: String = "$root/thumbs"
    actual val fontDirectory: String = "$root/fonts"
    actual val dataStoreDirectory: String = "$root/datastore"
    actual val deviceDataStoreDirectory: String = "$root/device"
    actual val backupDirectory: String = "$root/backup"
    actual val migrationDirectory: String? = null
    actual val legacySnapshotDirectory: String? = null

    // 시스템이 비울 수 있는 임시 폴더라 백업에도 들지 않음
    actual val shareDirectory: String = "$temporary/share"

    // 찍은 사진은 Caches에, 고른 사진은 임시 폴더에 생김
    actual val pickedCopyDirectories: List<String> = listOf(userDirectory(NSCachesDirectory), temporary)

    actual fun ensureDirectories() {
        val manager = NSFileManager.defaultManager
        listOf(
            root,
            mediaDirectory,
            thumbnailDirectory,
            fontDirectory,
            dataStoreDirectory,
            deviceDataStoreDirectory,
            backupDirectory
        ).forEach { path ->
            manager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
        }
        // 썸네일과 받은 글꼴은 다시 만들거나 받을 수 있어 iCloud·기기 백업에서 뺌
        // 복원 전 사본과 묶음 작업 파일도 잠깐 쓰는 것이라 뺌
        // 백업 설정은 기기 ID가 새 아이폰으로 복사되면 두 기기가 하나로 보여서 뺌
        for (path in listOf(thumbnailDirectory, fontDirectory, backupDirectory, deviceDataStoreDirectory)) {
            NSURL.fileURLWithPath(path, isDirectory = true)
                .setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
        }
    }

    private fun userDirectory(directory: NSSearchPathDirectory): String =
        requireNotNull((NSFileManager.defaultManager.URLsForDirectory(directory, NSUserDomainMask).firstOrNull() as? NSURL)?.path) {
            "앱 전용 폴더를 찾지 못했다"
        }
}
