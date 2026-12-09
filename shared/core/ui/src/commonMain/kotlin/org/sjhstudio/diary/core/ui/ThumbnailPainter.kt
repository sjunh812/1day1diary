package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import coil3.compose.rememberAsyncImagePainter

/** 사진 원본 대신 목록용 줄임 사진을 읽는 그림(ThumbnailFetcher) */
@Composable
fun rememberThumbnailPainter(mediaPath: String): Painter = rememberAsyncImagePainter(Thumbnail(mediaPath))
