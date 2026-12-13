package org.sjhstudio.diary.core.ui.badge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.Image as CoilImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap

// Android는 비트맵에 밉맵을 알려야 줄여 그릴 때 씀
internal actual fun CoilImage.toBadgeBitmap(): ImageBitmap = toBitmap().apply { setHasMipMap(true) }.asImageBitmap()

internal actual fun ImageRequest.Builder.readablePixels(): ImageRequest.Builder = allowHardware(false)

// 운영체제가 부드럽게 줄여 풂. 작게 풀어 메모리를 아낌
internal actual fun ImageRequest.Builder.decodeAt(px: Int): ImageRequest.Builder = size(px).precision(Precision.EXACT)
