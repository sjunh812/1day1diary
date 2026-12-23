package org.sjhstudio.diary.core.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.model.orElseOnFailure

@Composable
actual fun rememberShareFile(): suspend (path: String, mimeType: String) -> Boolean {
    val sheet = rememberShareSheet()
    return remember(sheet) { { path, mimeType -> sheet.send(File(path), mimeType) } }
}

/**
 * 공유 창은 한 번에 하나. 떠 있는 동안 다시 눌러도 겹쳐 띄우지 않음(iOS는 시스템이 막음)
 * 창이 닫혀 앱이 다시 앞에 오면 다음 공유를 받음
 */
@Composable
internal fun rememberShareSheet(): ShareSheet {
    val context = LocalContext.current
    val sheet = remember(context) { ShareSheet(context) }
    LifecycleResumeEffect(sheet) {
        sheet.closed()
        onPauseOrDispose {}
    }
    return sheet
}

internal class ShareSheet(private val context: Context) {
    /** 공유 창이 떠 있음. 그동안 보낸 파일을 받는 앱이 읽으므로 건드리지 않음 */
    var open = false
        private set

    /** 공유 폴더의 파일을 FileProvider 주소로 넘김(res/xml/support_paths.xml) */
    suspend fun send(file: File, mimeType: String): Boolean = orElseOnFailure(false) {
        if (open) return@orElseOnFailure true
        val uri = withContext(Dispatchers.IO) { FileProvider.getUriForFile(context, "${context.packageName}.support", file) }
        // 주소를 받는 사이 다른 공유 창이 열렸으면 그 창을 유지
        if (open) return@orElseOnFailure true
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, null))
        open = true
        true
    }

    fun closed() {
        open = false
    }
}
