package org.sjhstudio.diary.core.export

import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.FreeSpace
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

/**
 * 앱의 Documents에 둠. 파일 앱 > 나의 iPhone > 앱 폴더로 보임
 * Info.plist `UIFileSharingEnabled`·`LSSupportsOpeningDocumentsInPlace`가 켜져 있어야 함
 * 일기 DB와 사진은 Application Support에 있어 여기에 보이지 않음
 */
class DocumentsExportSaver(
    private val freeSpace: FreeSpace,
    private val documents: String = documentsDirectory(),
    private val fileSystem: FileSystem = FileSystem.SYSTEM
) : ExportSaver {
    // 예외 글에 파일 이름(날짜)이 있어 남기지 않음
    @Suppress("SwallowedException")
    override suspend fun save(source: String, name: String, mimeType: String, folder: String): ExportPlace {
        val directory = documents.toPath()
        // 다 쓴 뒤에 옮김. 바로 쓰다 앱이 꺼지면 잘린 파일이 파일 앱에 온전한 이름으로 남음
        val copy = "$source.copy".toPath()
        try {
            fileSystem.createDirectories(directory)
            fileSystem.copy(source.toPath(), copy)
            fileSystem.atomicMove(copy, directory / freeName(name) { fileSystem.exists(directory / it) })
        } catch (e: IOException) {
            val reason = freeSpace.writeFailure()
            quietly { fileSystem.delete(copy) }
            throw ExportSaveException(reason)
        }
        return ExportPlace.AppFolder
    }
}

private fun documentsDirectory(): String =
    checkNotNull((NSFileManager.defaultManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask).firstOrNull() as? NSURL)?.path) {
        "Documents 폴더를 찾지 못했다"
    }
