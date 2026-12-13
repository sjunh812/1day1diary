package org.sjhstudio.diary.feature.home

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryShareBackground
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeShareRewards
import org.sjhstudio.diary.core.testing.FakeStreakRepository
import org.sjhstudio.diary.core.ui.streak.ShareRatio

// 무료 사용자만 공유 앞에 광고. 광고 없는 사용자와 광고를 못 받은 때는 바로 공유
@OptIn(ExperimentalCoroutinesApi::class)
class StreakShareViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val start = LocalDate(2026, 11, 29)
    private val art = StreakArt.Days(List(7) { Mood.GOOD })
    private val streaks = FakeStreakRepository(streak = Streak(7, true, start, 7, 7, false), art = art)
    private val badges = FakeBadgeRepository()
    private val rewards = FakeShareRewards()

    /** 화면처럼 공유 창을 연 뒤 알림. [opens]가 거짓이면 창을 여는 중에 머묾 */
    private fun TestScope.model(
        target: StreakShareTarget = StreakShareTarget(7),
        opens: Boolean = true
    ): Pair<StreakShareViewModel, MutableList<Unit>> {
        val viewModel = StreakShareViewModel(target, streaks, rewards, badges)
        val shared = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.gate.state.map { it.sharing }.distinctUntilChanged().filter { it }.collect {
                shared += Unit
                if (opens) viewModel.gate.shareOpened(opened = true)
            }
        }
        return viewModel to shared
    }

    /** 기록 시트에서 오면 지금 연속의 첫날로 그림을 읽음 */
    @Test
    fun current_streak_reads_its_start_and_art() = runTest {
        val (viewModel, _) = model()
        assertEquals(Anniversary.StreakDays(7, start), viewModel.state.value.anniversary)
        assertEquals(art, viewModel.state.value.art)
    }

    @Test
    fun written_days_share_written_anniversary() = runTest {
        val (viewModel, _) = model(StreakShareTarget(1000, written = true))
        assertEquals(Anniversary.WrittenDays(1000), viewModel.state.value.anniversary)
    }

    @Test
    fun picks_background_and_ratio() = runTest {
        val (viewModel, _) = model()
        viewModel.pickBackground(DiaryShareBackground.Night)
        viewModel.pickRatio(ShareRatio.Square)
        assertEquals(DiaryShareBackground.Night, viewModel.state.value.background)
        assertEquals(ShareRatio.Square, viewModel.state.value.ratio)
    }

    /** 공유 창을 열면 자랑하기 배지. 열지 못하면 없음 */
    @Test
    fun opening_the_share_sheet_earns_streak_shared() = runTest {
        rewards.freeUser = false
        val (viewModel, _) = model(opens = false)
        viewModel.gate.share()
        viewModel.gate.shareOpened(opened = false)
        assertTrue(badges.used.isEmpty())

        viewModel.gate.share()
        viewModel.gate.shareOpened(opened = true)
        assertEquals(listOf(Badge.STREAK_SHARED), badges.used)
    }

    @Test
    fun remove_ads_then_cancel_stays() = runTest {
        val (viewModel, shared) = model()
        viewModel.pickBackground(DiaryShareBackground.Sage)
        viewModel.gate.share()
        viewModel.gate.removeAds()
        viewModel.gate.adFreeClosed()
        assertTrue(shared.isEmpty())
        assertEquals(DiaryShareBackground.Sage, viewModel.state.value.background)
    }
}
