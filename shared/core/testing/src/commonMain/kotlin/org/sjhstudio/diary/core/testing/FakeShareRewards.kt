package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.CompletableDeferred
import org.sjhstudio.diary.core.data.ReadyReward
import org.sjhstudio.diary.core.data.ShareRewards

/**
 * 화면 시험용 공유 앞 보상 영상
 * [freeUser]가 거짓이면 광고 없는 사용자, [available]이 거짓이면 광고를 못 받음, [shows]가 거짓이면 받은 광고를 못 띄움
 * [loading]이 있으면 끝날 때까지 받는 중
 */
class FakeShareRewards(var freeUser: Boolean = true, var available: Boolean = true, var earns: Boolean = true, var shows: Boolean = true) :
    ShareRewards {
    var loads = 0
    var watched = 0
    var loading: CompletableDeferred<Unit>? = null

    override suspend fun load(): ReadyReward? {
        loads++
        loading?.await()
        return if (freeUser && available) {
            ReadyReward { onEarned ->
                if (shows && earns) onEarned()
                shows
            }
        } else {
            null
        }
    }

    // 광고 저장소와 같음(ShareRewardAds). 못 띄운 광고는 공유를 막지 않음
    override suspend fun watch(reward: ReadyReward): Boolean {
        watched++
        var earned = false
        val shown = reward.show { earned = true }
        return earned || !shown
    }

    override suspend fun adFree(): Boolean = !freeUser
}
