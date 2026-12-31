package org.sjhstudio.diary.app.scaffold

import kotlinx.coroutines.flow.MutableStateFlow
import org.sjhstudio.diary.app.ads.AdRemovalFlow
import org.sjhstudio.diary.app.ads.AdRemovalSheet
import org.sjhstudio.diary.app.ads.AdRemovalState

/** 시험용 광고 제거 시트. [dismiss]는 사용자나 앱 틀이 시트를 닫은 것 */
internal class FakeAdRemoval : AdRemovalFlow {
    override val state = MutableStateFlow(AdRemovalState())
    var opened = 0
        private set

    override fun open() {
        opened++
        state.value = AdRemovalState(AdRemovalSheet.Remove)
    }

    override fun dismiss() {
        state.value = AdRemovalState()
    }
}
