package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

/**
 * 앱 저장소의 사진. 파일은 있는데 손상돼 열지 못하면 빈칸 대신 [unreadable]을 보이고, 화면 읽기는 [unreadableText]까지 읽음
 * [path]는 사진 하나를 가리키는 경로. 읽는 크기가 바뀌면 [model]만 바뀜
 */
@Composable
fun StoredPhoto(
    path: String,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
    model: Any = path,
    unreadableText: String? = null,
    unreadable: @Composable () -> Unit
) {
    var broken by remember(path) { mutableStateOf(false) }
    if (broken) unreadable()
    AsyncImage(
        model = model,
        contentDescription = if (broken) listOfNotNull(contentDescription, unreadableText).joinToString() else contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        onSuccess = { broken = false },
        onError = { broken = true }
    )
}
