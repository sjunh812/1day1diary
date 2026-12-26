package org.sjhstudio.diary.feature.insight

import androidx.lifecycle.SavedStateHandle
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.data.diary.StatsRepository
import org.sjhstudio.diary.core.model.AdvancedPeriod
import org.sjhstudio.diary.core.model.AdvancedStats
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodCounts
import org.sjhstudio.diary.core.model.MoodTrend
import org.sjhstudio.diary.core.model.RecentMood
import org.sjhstudio.diary.core.model.StatsPeriod
import org.sjhstudio.diary.core.model.ToneShare
import org.sjhstudio.diary.core.model.advancedStats

@OptIn(ExperimentalCoroutinesApi::class)
class AdvancedStatsViewModelTest {
    private val today = LocalDate(2026, 11, 6)

    private class Stats : StatsRepository {
        val asked = ArrayList<AdvancedPeriod>()

        override fun moodCounts(period: StatsPeriod): Flow<MoodCounts> = emptyFlow()

        override fun moodFlow(period: StatsPeriod): Flow<List<DayMood>> = emptyFlow()

        override fun yearPixels(year: Int): Flow<Map<LocalDate, Mood?>> = emptyFlow()

        override fun advanced(period: AdvancedPeriod, today: LocalDate): Flow<AdvancedStats> {
            asked += period
            return flowOf(advancedStats(emptyList()))
        }

        override fun recentMood(today: LocalDate): Flow<RecentMood?> = flowOf(null)
    }

    private fun AdvancedStatsViewModel.shown(): AdvancedState = assertNotNull(state.value)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun starts_with_everything_because_gaps_need_many_entries() = runTest {
        val stats = Stats()
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }

        viewModel.state.first { it?.data != null }

        assertEquals(AdvancedPeriod.ALL, viewModel.shown().period)
        assertNull(viewModel.range())
    }

    /** 새 기간 이름 아래에 앞 기간 숫자가 보이지 않음 */
    @Test
    fun switching_hides_the_last_numbers_until_the_new_ones_arrive() = runTest {
        val slow = MutableSharedFlow<AdvancedStats>()
        val stats =
            object : StatsRepository by Stats() {
                override fun advanced(period: AdvancedPeriod, today: LocalDate): Flow<AdvancedStats> =
                    if (period == AdvancedPeriod.ALL) flowOf(advancedStats(emptyList())) else slow
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.shown().data)

        viewModel.select(AdvancedPeriod.THIS_YEAR)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.shown().data)
    }

    /** 읽기에 실패하면 읽는 중으로 남지 않고 다시 시도를 보이고, 다시 시도하면 읽음 */
    @Test
    fun a_failed_read_offers_a_retry() = runTest {
        var fail = true
        val stats =
            object : StatsRepository by Stats() {
                override fun advanced(period: AdvancedPeriod, today: LocalDate): Flow<AdvancedStats> =
                    if (fail) flow { throw IllegalStateException("읽지 못함") } else flowOf(advancedStats(emptyList()))
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.shown().failed)

        fail = false
        viewModel.retry()
        testScheduler.advanceUntilIdle()

        assertNotNull(viewModel.shown().data)
    }

    @Test
    fun tapping_the_same_period_keeps_the_numbers() = runTest {
        val viewModel = AdvancedStatsViewModel(Stats(), SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        val first = assertNotNull(viewModel.shown().data)

        viewModel.select(AdvancedPeriod.ALL)
        testScheduler.advanceUntilIdle()

        assertSame(first, viewModel.shown().data)
    }

    /** 켜 둔 채 날이 바뀌면 최근 기간을 새 오늘로 다시 계산 */
    @Test
    fun a_new_day_measures_the_period_again() = runTest {
        var date = today
        val days = ArrayList<LocalDate>()
        val stats =
            object : StatsRepository by Stats() {
                override fun advanced(period: AdvancedPeriod, today: LocalDate): Flow<AdvancedStats> {
                    days += today
                    return flowOf(advancedStats(emptyList()))
                }
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { date }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()

        date = LocalDate(2026, 11, 7)
        viewModel.refreshToday()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(today, date), days.distinct())
    }

    @Test
    fun the_picked_period_survives_the_app_being_killed() = runTest {
        val saved = SavedStateHandle()
        AdvancedStatsViewModel(Stats(), saved) { today }.select(AdvancedPeriod.THIS_YEAR)

        val again = AdvancedStatsViewModel(Stats(), saved) { today }

        assertEquals(AdvancedPeriod.THIS_YEAR.range(today), again.range())
    }

    @Test
    fun picking_a_period_recalculates_and_narrows_the_mood_list() = runTest {
        val stats = Stats()
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }

        viewModel.select(AdvancedPeriod.THIS_YEAR)
        viewModel.state.first { it?.data != null }

        assertEquals(AdvancedPeriod.THIS_YEAR, stats.asked.last())
        assertEquals(DateRange(LocalDate(2026, 1, 1), today), viewModel.range())
    }

    /** 요즘 기분은 고른 기간과 상관없어 탭을 바꿔도 그대로 */
    @Test
    fun switching_keeps_the_recent_mood() = runTest {
        val recent = RecentMood(MoodTrend.BETTER, ToneShare(3, 9), ToneShare(7, 9))
        val stats =
            object : StatsRepository by Stats() {
                override fun recentMood(today: LocalDate): Flow<RecentMood?> = flowOf(recent)
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        assertEquals(recent, viewModel.shown().recent)

        AdvancedPeriod.entries.forEach { period ->
            viewModel.select(period)
            testScheduler.advanceUntilIdle()
            assertEquals(period, viewModel.shown().period)
            assertEquals(recent, viewModel.shown().recent)
        }
    }

    /** 카드가 늦게 나타나 기간 탭을 밀지 않게 요즘 기분을 읽은 뒤에 그림 */
    @Test
    fun nothing_is_shown_until_the_recent_mood_is_read() = runTest {
        val slow = MutableSharedFlow<RecentMood?>()
        val stats =
            object : StatsRepository by Stats() {
                override fun recentMood(today: LocalDate): Flow<RecentMood?> = slow
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.state.value)

        slow.emit(null)
        testScheduler.advanceUntilIdle()

        assertNotNull(viewModel.shown().data)
    }

    @Test
    fun a_failed_recent_mood_offers_a_retry() = runTest {
        var fail = true
        val stats =
            object : StatsRepository by Stats() {
                override fun recentMood(today: LocalDate): Flow<RecentMood?> =
                    if (fail) flow { throw IllegalStateException("읽지 못함") } else flowOf(null)
            }
        val viewModel = AdvancedStatsViewModel(stats, SavedStateHandle()) { today }
        backgroundScope.launch { viewModel.state.collect {} }
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.shown().failed)

        fail = false
        viewModel.retry()
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.shown().failed)
        assertNotNull(viewModel.shown().data)
    }
}
