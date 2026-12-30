package org.sjhstudio.diary.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 입력칸과 iOS 키보드의 연결을 Compose의 작업 처리와 분리해 메인 큐에서 실행
 * 작업 처리 중에 커서 이동을 알리면, iOS가 외부 키보드의 밀린 입력을 바로 실행해 작업 처리를 다시 부름
 * Compose 1.13은 겹친 작업 처리를 막지 않아 앱이 꺼짐. 고쳐진 1.14(CMP-10674)로 올리면 제거
 */
@Composable
internal fun KeyboardOnMainQueue(content: @Composable () -> Unit) = InterceptPlatformTextInput(MainQueueInput, content)

private val MainQueueInput = PlatformTextInputInterceptor { request, nextHandler ->
    withContext(Dispatchers.Main) { nextHandler.startInputMethod(request) }
}
