package org.sjhstudio.diary.feature.export

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

internal actual fun ImageBitmap.encodePng(): ByteArray? = ByteArrayOutputStream().use { out ->
    if (asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, out)) out.toByteArray() else null
}

private const val FULL_QUALITY = 100
