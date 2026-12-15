package org.sjhstudio.diary.core.ui.share

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.testing.FakeShareRewards

// 무료 사용자만 공유 앞에 광고. 광고 없는 사용자와 광고를 못 받은 때는 바로 공유
@OptIn(ExperimentalCoroutinesApi::class)
class ShareGateTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val rewards = FakeShareRewards()

    /** 화면처럼 공유 창을 연 뒤 알림. [opens]가 거짓이면 창을 여는 중에 머묾 */
    private fun TestScope.model(opens: Boolean = true): Pair<ShareGate, MutableList<Unit>> {
        // 화면 모델 범위처럼 바로 실행
        val gate = ShareGate(backgroundScope + UnconfinedTestDispatcher(testScheduler), rewards)
        val shared = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            gate.state.map { it.sharing }.distinctUntilChanged().filter { it }.collect {
                shared += Unit
                if (opens) gate.shareOpened(opened = true)
            }
        }
        return gate to shared
    }

    /** 공유 창을 여는 동안 다시 눌러도 한 번. 연 뒤에는 다시 공유 */
    @Test
    fun tapping_again_while_opening_shares_once() = runTest {
        rewards.freeUser = false
        val (gate, shared) = model(opens = false)
        gate.share()
        gate.share()
        assertEquals(1, shared.size)
        assertTrue(gate.state.value.sharing)

        gate.shareOpened(opened = true)
        gate.share()
        assertEquals(2, shared.size)
    }

    /** 무료: 누르면 안내 시트, 끝까지 보면 공유. 다시 누르면 광고 없이 */
    @Test
    fun free_user_watches_once_then_shares_again_without_ads() = runTest {
        val (gate, shared) = model()
        gate.share()
        assertTrue(gate.state.value.rewardSheet)
        assertTrue(shared.isEmpty())

        gate.watch()
        assertFalse(gate.state.value.rewardSheet)
        assertEquals(1, shared.size)

        gate.share()
        assertEquals(2, shared.size)
        assertEquals(1, rewards.loads)
    }

    @Test
    fun closing_the_ad_early_does_not_share() = runTest {
        rewards.earns = false
        val (gate, shared) = model()
        gate.share()
        gate.watch()
        assertTrue(shared.isEmpty())
        assertFalse(gate.state.value.rewardSheet)
    }

    /** 받은 광고를 띄우지 못하면 못 받은 때처럼 공유 */
    @Test
    fun an_ad_that_cannot_be_shown_still_shares() = runTest {
        rewards.shows = false
        val (gate, shared) = model()
        gate.share()
        gate.watch()
        assertEquals(1, shared.size)
        assertFalse(gate.state.value.rewardSheet)
    }

    @Test
    fun cancel_closes_the_sheet_without_sharing() = runTest {
        val (gate, shared) = model()
        gate.share()
        gate.cancelReward()
        assertFalse(gate.state.value.rewardSheet)
        assertTrue(shared.isEmpty())
        assertEquals(0, rewards.watched)
    }

    @Test
    fun ad_free_user_shares_right_away() = runTest {
        rewards.freeUser = false
        val (gate, shared) = model()
        gate.share()
        assertFalse(gate.state.value.rewardSheet)
        assertEquals(1, shared.size)
    }

    /** 광고 없는 사용자는 광고를 받지 않아 받는 중(동의 창 자리)이 되지 않음 */
    @Test
    fun ad_free_user_never_waits_for_an_ad() = runTest {
        rewards.freeUser = false
        rewards.loading = CompletableDeferred()
        val (gate, shared) = model()
        gate.share()
        assertFalse(gate.state.value.preparing)
        assertEquals(1, shared.size)
        assertEquals(0, rewards.loads)
    }

    /** 오프라인·채울 광고 없음 */
    @Test
    fun no_ad_shares_without_the_sheet() = runTest {
        rewards.available = false
        val (gate, shared) = model()
        gate.share()
        assertFalse(gate.state.value.rewardSheet)
        assertEquals(1, shared.size)
    }

    /** "광고 없애기": 안내 시트를 내리고 광고 제거 시트. 사면 바로 공유, 취소면 머묾 */
    @Test
    fun remove_ads_then_buying_shares() = runTest {
        val (gate, shared) = model()
        gate.share()
        gate.removeAds()
        assertFalse(gate.state.value.rewardSheet)
        assertTrue(gate.state.value.adFreeSheet)

        rewards.freeUser = false
        gate.adFreeClosed()
        assertFalse(gate.state.value.adFreeSheet)
        assertEquals(1, shared.size)
    }
}
