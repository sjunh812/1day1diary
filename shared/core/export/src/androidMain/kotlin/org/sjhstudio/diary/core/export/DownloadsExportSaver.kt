package org.sjhstudio.diary.core.export

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import okio.IOException
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.openToSave

/**
 * 다운로드/[folder]에 MediaStore로 둠(Android 10 이상은 권한 없음)
 * 같은 이름이 있으면 MediaStore가 이름 뒤에 번호를 붙임
 */
class DownloadsExportSaver(private val context: Context, private val freeSpace: FreeSpace) : ExportSaver {
    override suspend fun save(source: String, name: String, mimeType: String, folder: String): ExportPlace? {
        // 9 이하는 저장 권한이 있어야 해서 저장 창으로 고름
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$folder")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        // 다 쓰기 전에는 다른 앱에 보이지 않고, 어느 단계든 실패하면 만든 줄을 지움
        var uri: Uri? = null
        @Suppress("SwallowedException", "TooGenericExceptionCaught")
        try {
            val created = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("MediaStore insert")
            uri = created
            resolver.write(created, source)
            resolver.publish(created)
        } catch (e: Exception) {
            val reason = freeSpace.writeFailure()
            quietly { uri?.let { resolver.delete(it, null, null) } }
            throw ExportSaveException(reason)
        }
        return ExportPlace.Downloads
    }

    // 숨긴 채 남으면 시스템이 나중에 지움
    private fun ContentResolver.publish(uri: Uri) {
        val published = update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        if (published == 0) throw IOException("MediaStore publish")
    }

    private fun ContentResolver.write(uri: Uri, source: String) =
        openToSave(uri).use { out -> File(source).inputStream().use { it.copyTo(out) } }
}
