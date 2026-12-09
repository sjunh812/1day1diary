package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository

/**
 * 사진 원본 대신 목록용 줄임 사진을 읽는 그림(ThumbnailFetcher)
 * 그림은 칸 크기를 모르므로 줄임 사진 크기로 읽음. 줄임 사진이 없는 원본도 이 크기로 줄임
 */
@Composable
fun rememberThumbnailPainter(mediaPath: String): Painter {
    val context = LocalPlatformContext.current
    val request = remember(context, mediaPath) {
        ImageRequest.Builder(context).data(Thumbnail(mediaPath)).size(ThumbnailRepository.MAX_SIDE).build()
    }
    return rememberAsyncImagePainter(request)
}
