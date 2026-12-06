package org.sjhstudio.diary.feature.write

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.platform.PlaceFinder
import org.sjhstudio.diary.core.ui.launchSafely

/**
 * 장소 시트의 [내 위치 가져오기]
 * 찾는 일을 쥐고 진행은 화면 모델 상태([state])의 [WriteUiState.locating]에 씀
 */
internal class PlaceSearch(
    private val scope: CoroutineScope,
    private val finder: PlaceFinder,
    private val state: MutableStateFlow<WriteUiState>
) {
    private var job: Job? = null

    private val locating get() = state.value.locating

    /** 권한 창을 띄우기 전. 답이 오면 [answered]가 찾음 */
    fun asking() {
        if (locating != PlaceLocating.Finding) set(PlaceLocating.Asking)
    }

    /** 권한 창이 닫힘. 기다리던 찾기만 이어 감 */
    fun answered() {
        if (locating == PlaceLocating.Asking) find()
    }

    /** 찾은 이름은 시트 입력 칸에 넣음. 완료를 눌러야 일기에 들어감 */
    fun find() {
        if (locating == PlaceLocating.Finding) return
        set(PlaceLocating.Finding)
        job = scope.launchSafely { set(PlaceLocating.Done(finder.find())) }
    }

    /** 시트를 닫으면 찾던 일을 멈추고 안내도 지움 */
    fun stop() {
        job?.cancel()
        job = null
        set(PlaceLocating.Idle)
    }

    private fun set(value: PlaceLocating) = state.update { it.copy(locating = value) }
}
