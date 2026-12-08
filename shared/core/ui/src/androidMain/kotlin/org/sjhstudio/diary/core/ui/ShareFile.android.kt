package org.sjhstudio.diary.core.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

@Composable
actual fun rememberShareFile(): (path: String, mimeType: String) -> Unit {
    val context = LocalContext.current
    return remember(context) { { path, mimeType -> sendFile(context, File(path), mimeType) } }
}

/** 공유 폴더의 파일을 FileProvider 주소로 넘김(res/xml/support_paths.xml) */
internal fun sendFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.support", file)
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(send, null))
}
