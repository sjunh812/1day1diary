package org.sjhstudio.diary.app.ads

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** 로더를 만들 때 Google Play 서비스가 모듈을 조회함. 요청 직전에 광고 동의를 다시 확인 */
internal suspend fun <T> loadNativeAd(
    io: CoroutineDispatcher,
    build: () -> T,
    canRequest: () -> Boolean,
    load: (T) -> Unit,
    onSkipped: () -> Unit
) {
    var requested = false
    try {
        val loader = withContext(io) { build() }
        if (!canRequest()) return
        load(loader)
        requested = true
    } finally {
        // 요청을 넘긴 뒤에는 SDK의 성공·실패 콜백이 자리를 정리
        if (!requested) onSkipped()
    }
}
