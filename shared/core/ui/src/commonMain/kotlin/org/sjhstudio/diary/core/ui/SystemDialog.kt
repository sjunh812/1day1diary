package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import org.sjhstudio.diary.core.model.ExpectedLeave

/**
 * 앱 밖 시스템 창(사진·파일 고르기, 저장 위치, 카메라)을 여닫는 곳
 * 결과가 올 때까지 열린 것으로 보아 연타해도 창은 하나
 * 다녀오는 동안 잠금이 뜨지 않게 표시
 */
@Stable
class SystemDialog internal constructor() {
    private var open = false

    /** 열려 있지 않을 때만 [launch]로 창을 엶 */
    fun open(launch: () -> Unit) {
        if (open) return
        open = true
        ExpectedLeave.mark()
        launch()
    }

    /** 창이 결과를 돌려줌. 고르지 않고 닫거나 실패해도 부름 */
    fun closed() {
        open = false
        ExpectedLeave.clear()
    }
}

@Composable
fun rememberSystemDialog(): SystemDialog = remember { SystemDialog() }
