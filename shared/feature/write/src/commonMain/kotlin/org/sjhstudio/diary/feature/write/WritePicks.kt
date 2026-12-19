package org.sjhstudio.diary.feature.write

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.model.PhotoLimit
import org.sjhstudio.diary.core.ui.launchSafely

/** 요금제 확인이 끝나면 사진이나 체크리스트 선택을 이어 간다. */
internal class WritePicks(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<WriteUiState>,
    private val plans: PlanRepository,
    private val checklistOpen: StateFlow<Boolean>,
    private val leaving: () -> Boolean
) {
    private var photoWait: Job? = null

    private var checklistWait: Job? = null

    /**
     * 새 체크리스트를 지금 만들 수 있는지
     * 재설치 직후 요금제를 모르면 확정될 때까지 잠깐 기다림. Plus 사용자에게 Plus 권유가 스치지 않게
     */
    private suspend fun checklistAllowed(): Boolean = checklistOpen.value || plans.awaitConfirmed().checklist

    /**
     * 사진 추가를 누름. 칸이 남으면 고르기 화면을 열 단계로, 다 찼으면 한도부터 알림
     * 재설치 직후 요금제를 모르면 확정될 때까지 잠깐 기다림. Plus 사용자에게 Plus 권유가 스치지 않게
     * 기다리는 동안 다시 눌러도 한 번만 엶
     */
    fun requestPhotos(source: PhotoSource) {
        if (state.value.photoPick != null || leaving()) return
        state.update { it.copy(photoPick = PhotoPick.Waiting(source)) }
        photoWait = scope.launchSafely(onFailure = { state.update { it.copy(photoPick = null) } }) {
            val limit = plans.awaitConfirmed().photoLimit
            state.update {
                if (it.photos.size >= limit) {
                    it.copy(
                        photoPick = null,
                        photoNotice = PhotoNotice.Limit(limit, canUpgrade = limit < PhotoLimit.PLUS)
                    )
                } else {
                    it.copy(photoPick = PhotoPick.Open(source, limit))
                }
            }
        }
    }

    /** 고르기 화면을 열었음 */
    fun photoPickOpened() {
        state.update { it.copy(photoPick = null) }
    }

    /** 체크리스트 도구로 새 표시를 넣으려 함. 기다리는 동안 다시 눌러도 한 번만 */
    fun requestChecklist(target: ChecklistTarget) {
        if (state.value.checklistPick != null || leaving()) return
        state.update { it.copy(checklistPick = ChecklistPick.Waiting(target)) }
        checklistWait = scope.launchSafely(onFailure = { state.update { it.copy(checklistPick = null) } }) {
            val pick = if (checklistAllowed()) ChecklistPick.Allowed(target) else ChecklistPick.Locked(target)
            state.update { it.copy(checklistPick = pick) }
        }
    }

    /** 화면이 표시를 넣었거나 Plus 시트를 열었음 */
    fun checklistPickHandled() = state.update { it.copy(checklistPick = null) }

    fun dropWaitingPicks() {
        photoWait?.cancel()
        checklistWait?.cancel()
        state.update { it.copy(photoPick = null, checklistPick = null) }
    }

    /** iCloud에서 받지 못했거나 카메라를 열지 못함. 말없이 넘어가면 왜 사진이 없는지 모름 */
    fun photoPickFailed() = state.update { it.copy(photoNotice = PhotoNotice.Unreadable) }
}
