package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.CompletableDeferred
import org.sjhstudio.diary.core.data.ReadyReward
import org.sjhstudio.diary.core.data.ShareRewards

/**
 * 화면 시험용 공유 앞 보상 영상
 * [freeUser]가 거짓이면 광고 없는 사용자, [available]이 거짓이면 광고를 못 받음
 * [loading]이 있으면 끝날 때까지 받는 중
 */
class FakeShareRewards(var freeUser: Boolean = true, var available: Boolean = true, var earns: Boolean = true) : ShareRewards {
    var loads = 0
    var watched = 0
    var loading: CompletableDeferred<Unit>? = null

    override suspend fun load(): ReadyReward? {
        loads++
        loading?.await()
        return if (freeUser && available) {
            ReadyReward { onEarned ->
                if (earns) onEarned()
                true
            }
        } else {
            null
        }
    }

    override suspend fun watch(reward: ReadyReward): Boolean {
        watched++
        var earned = false
        reward.show { earned = true }
        return earned
    }

    override suspend fun adFree(): Boolean = !freeUser
}
