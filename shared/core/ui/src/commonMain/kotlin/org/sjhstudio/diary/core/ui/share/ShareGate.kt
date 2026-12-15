package org.sjhstudio.diary.core.ui.share

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.data.ReadyReward
import org.sjhstudio.diary.core.data.ShareRewards
import org.sjhstudio.diary.core.ui.launchSafely

/**
 * 공유 차례 상태
 * [preparing]은 광고를 받는 중, [sharing]은 화면이 그림을 담아 공유 창을 열 차례. 연 뒤 [ShareGate.shareOpened]
 * [rewardSheet]는 광고 안내 시트, [watching]은 광고를 보는 중
 * [adFreeSheet]는 광고 안내 시트의 "광고 없애기"로 연 광고 제거 시트
 */
data class ShareGateState(
    val preparing: Boolean = false,
    val sharing: Boolean = false,
    val rewardSheet: Boolean = false,
    val watching: Boolean = false,
    val adFreeSheet: Boolean = false
) {
    /** [공유하기]에 도는 표시 */
    val busy: Boolean get() = preparing || sharing
}

/**
 * 공유 이미지 화면의 마지막 [공유하기](스펙 016 FR-007, 스펙 018 US6)
 * 무료 사용자는 광고를 받아 안내 시트를 띄우고, 끝까지 보면 공유
 * 광고 없는 사용자이거나 광고를 못 받으면 바로 공유
 * 본 광고는 이 화면의 공유에만. 공유 창을 닫고 다시 눌러도 광고 없이
 * [scope]는 화면 모델의 것. [onShared]는 공유 창을 연 뒤
 */
class ShareGate(private val scope: CoroutineScope, private val rewards: ShareRewards, private val onShared: suspend () -> Unit = {}) {
    private val _state = MutableStateFlow(ShareGateState())
    val state: StateFlow<ShareGateState> = _state.asStateFlow()

    /** 받아 둔 광고. 안내 시트가 떠 있는 동안만 */
    private var ready: ReadyReward? = null
    private var preparing: Job? = null

    /** 이 화면에서 광고를 끝까지 봄 */
    private var unlocked = false

    // 공유 창을 여는 동안 다시 누르면 무시. 창이 두 번 뜨지 않게
    private fun requestShare() = _state.update { it.copy(sharing = true) }

    /** 공유 창을 열었거나([opened]) 열지 못함 */
    fun shareOpened(opened: Boolean) {
        _state.update { it.copy(sharing = false) }
        if (opened) scope.launchSafely { onShared() }
    }

    /** 마지막 [공유하기]. 광고는 이때만 받음 */
    fun share() {
        val busy = _state.value.sharing || _state.value.rewardSheet || preparing?.isActive == true
        when {
            busy -> Unit
            unlocked -> requestShare()
            else -> prepareReward()
        }
    }

    private fun prepareReward() {
        preparing =
            scope.launchSafely(onFailure = { requestShare() }) {
                // 받는 중은 광고를 볼 사용자만. 화면이 그동안 동의 창 자리를 엶
                if (rewards.adFree()) return@launchSafely requestShare()
                _state.update { it.copy(preparing = true) }
                val reward = rewards.load()
                if (reward == null) {
                    requestShare()
                } else {
                    ready = reward
                    _state.update { it.copy(rewardSheet = true) }
                }
            }.also { job -> job.invokeOnCompletion { _state.update { it.copy(preparing = false) } } }
    }

    fun cancelReward() {
        ready = null
        _state.update { it.copy(rewardSheet = false) }
    }

    /** 끝까지 보거나 광고를 띄우지 못하면 공유, 일찍 닫으면 공유하지 않음 */
    fun watch() {
        val reward = ready ?: return
        if (_state.value.watching) return
        _state.update { it.copy(watching = true) }
        scope.launchSafely {
            val allowed = rewards.watch(reward)
            ready = null
            _state.update { it.copy(rewardSheet = false) }
            if (allowed) {
                unlocked = true
                requestShare()
            }
        }.invokeOnCompletion { _state.update { it.copy(watching = false) } }
    }

    /** 안내 시트를 내린 뒤 광고 제거 시트 */
    fun removeAds() {
        ready = null
        _state.update { it.copy(rewardSheet = false, adFreeSheet = true) }
    }

    /** 광고 제거 시트가 닫힘. 샀으면 바로 공유, 취소면 고른 것 그대로 이 화면 */
    fun adFreeClosed() {
        _state.update { it.copy(adFreeSheet = false) }
        scope.launchSafely {
            if (rewards.adFree()) {
                unlocked = true
                requestShare()
            }
        }
    }
}
