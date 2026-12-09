package org.sjhstudio.diary.core.export

import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

/**
 * 앱의 Documents에 둠. 파일 앱 > 나의 iPhone > 앱 폴더로 보임
 * Info.plist `UIFileSharingEnabled`·`LSSupportsOpeningDocumentsInPlace`가 켜져 있어야 함
 * 일기 DB와 사진은 Application Support에 있어 여기에 보이지 않음
 */
class DocumentsExportSaver(private val documents: String = documentsDirectory(), private val fileSystem: FileSystem = FileSystem.SYSTEM) :
    ExportSaver {
    override suspend fun save(source: String, name: String, mimeType: String, folder: String): ExportPlace {
        val directory = documents.toPath()
        fileSystem.createDirectories(directory)
        val target = directory / freeName(name) { fileSystem.exists(directory / it) }
        try {
            fileSystem.copy(source.toPath(), target)
        } catch (e: IOException) {
            fileSystem.delete(target)
            throw e
        }
        return ExportPlace.AppFolder
    }
}

private fun documentsDirectory(): String =
    checkNotNull((NSFileManager.defaultManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask).firstOrNull() as? NSURL)?.path) {
        "Documents 폴더를 찾지 못했다"
    }
