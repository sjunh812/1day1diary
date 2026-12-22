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
import java.util.concurrent.TimeUnit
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
                        writeShareImage(shareDirectory(context), image)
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

/** 앞서 공유한 주소를 다시 열어도 다른 그림이 나오지 않도록 매번 새 파일 사용 */
private fun writeShareImage(directory: File, image: ImageBitmap): File {
    directory.mkdirs()
    val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
    directory.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
    val file = File.createTempFile("diary-", ".png", directory)
    try {
        val written = file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
        if (!written || file.length() == 0L) throw IOException("PNG compression failed")
        return file
    } catch (error: IOException) {
        file.delete()
        throw error
    }
}

private const val PNG = "image/png"
private const val FULL_QUALITY = 100
