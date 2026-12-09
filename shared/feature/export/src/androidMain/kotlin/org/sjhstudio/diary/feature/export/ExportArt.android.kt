package org.sjhstudio.diary.feature.export

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

// 메모리 부족은 Error라 바깥 안전망이 못 잡아 여기서 받음
internal actual fun ImageBitmap.encodePng(): ByteArray? = try {
    ByteArrayOutputStream().use { out ->
        if (asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, out)) out.toByteArray() else null
    }
} catch (_: OutOfMemoryError) {
    null
}

private const val FULL_QUALITY = 100
