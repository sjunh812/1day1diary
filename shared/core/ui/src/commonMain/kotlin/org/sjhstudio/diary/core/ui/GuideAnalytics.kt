package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import org.koin.mp.KoinPlatform
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.platform.Telemetry

/** 화면에 들어온 안내만 집계. 목록이 미리 만든 칸과 같은 안내를 다시 그린 횟수는 제외 */
class GuideAnalytics internal constructor(private val telemetry: Telemetry?, private val event: String, private val tip: ContextTip?) {
    val impression = Modifier.onVisibilityChanged(minFractionVisible = 0f) { visible ->
        if (visible) report("shown")
    }

    /** 안내 종류와 누른 버튼만 기록 */
    fun report(action: String) {
        val params = if (tip == null) mapOf("action" to action) else mapOf("tip" to tip.id, "action" to action)
        telemetry?.log(event, params)
    }
}

/** 상황별 도움말과 홈 카드에 공통으로 쓰는 노출·반응 기록 */
@Composable
fun rememberGuideAnalytics(event: String, tip: ContextTip? = null): GuideAnalytics = remember(event, tip) {
    GuideAnalytics(KoinPlatform.getKoinOrNull()?.getOrNull<Telemetry>(), event, tip)
}
