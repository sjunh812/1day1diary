package org.sjhstudio.diary.core.ui.badge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import coil3.Image as CoilImage
import coil3.request.ImageRequest
import coil3.toBitmap

// Skia는 FilterQuality.Medium에서 밉맵을 알아서 만듦
internal actual fun CoilImage.toBadgeBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()

// iOS에는 하드웨어 비트맵이 없음
internal actual fun ImageRequest.Builder.readablePixels(): ImageRequest.Builder = this

// Coil의 Skia 디코더는 가장 가까운 화소로 줄여 테두리가 계단처럼 깨짐. 원본으로 풀고 그릴 때 밉맵으로 줄임
internal actual fun ImageRequest.Builder.decodeAt(px: Int): ImageRequest.Builder = this
