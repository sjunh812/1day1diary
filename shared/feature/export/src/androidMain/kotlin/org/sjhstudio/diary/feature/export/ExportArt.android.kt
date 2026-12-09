package org.sjhstudio.diary.feature.export

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import java.io.ByteArrayOutputStream
import java.io.IOException

// 메모리 부족은 Error라 바깥 안전망이 못 잡아 내보내기 실패로 바꿈. Android 7 이하는 그림 픽셀이 자바 힙에 있음
internal actual suspend fun GraphicsLayer.snapshot(): ImageBitmap = try {
    toImageBitmap()
} catch (_: OutOfMemoryError) {
    throw IOException("그림을 찍을 메모리가 모자람")
}

// 메모리 부족은 Error라 바깥 안전망이 못 잡아 여기서 받음
internal actual fun ImageBitmap.encodePng(): ByteArray? = try {
    ByteArrayOutputStream().use { out ->
        if (asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, out)) out.toByteArray() else null
    }
} catch (_: OutOfMemoryError) {
    null
}

private const val FULL_QUALITY = 100
