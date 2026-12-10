package org.sjhstudio.diary.core.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun rememberShareImage(): suspend (ImageBitmap) -> Boolean {
    val context = LocalContext.current
    val sheet = rememberShareSheet()
    return remember(context, sheet) {
        share@{ image ->
            // 떠 있는 창의 파일을 지우지 않게 새로 만들지 않음
            if (sheet.open) return@share true
            val file =
                withContext(Dispatchers.IO) {
                    try {
                        // 받는 앱이 다 읽었는지 알 수 없어 화면을 떠나도 두고 다음 공유 때 지움
                        val directory = shareDirectory(context).apply {
                            deleteRecursively()
                            mkdirs()
                        }
                        File(directory, FILE_NAME).apply {
                            outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
                        }
                    } catch (e: IOException) {
                        // 공간 부족 등. 화면이 실패를 알림
                        SafetyNet.report(e)
                        null
                    }
                }
            file?.let { sheet.send(it, PNG) }
            file != null
        }
    }
}

// 캐시의 share 폴더만 공유 창에 넘김(res/xml/support_paths.xml). 내보내기 폴더와 섞이지 않게 따로 둠
private fun shareDirectory(context: Context) = File(File(context.cacheDir, "share"), "image")

private const val FILE_NAME = "streak.png"
private const val PNG = "image/png"
private const val FULL_QUALITY = 100
