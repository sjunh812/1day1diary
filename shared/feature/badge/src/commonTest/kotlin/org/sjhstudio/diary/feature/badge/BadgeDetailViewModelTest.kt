package org.sjhstudio.diary.feature.badge

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.fakeEntryRow

// 배지 상세: 새 점 지우기와 작년 같은 날 일기
@OptIn(ExperimentalCoroutinesApi::class)
class BadgeDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val earnedOn = LocalDate(2026, 12, 14)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun book(vararg earned: Pair<Badge, List<LocalDate>>) = BadgeBook(
        Badge.entries.map { badge ->
            val days = earned.toMap()[badge].orEmpty()
            BadgeView(BadgeStatus(badge, days, progress = days.size, goal = 1), days, fresh = days.isNotEmpty())
        }
    )

    @Test
    fun opening_clears_the_new_dot_once() = runTest(dispatcher) {
        val badges = FakeBadgeRepository(book(Badge.FIRST_ENTRY to listOf(earnedOn)))
        BadgeDetailViewModel(Badge.FIRST_ENTRY, badges, FakeEntryRepository())
        advanceUntilIdle()
        assertEquals(listOf(Badge.FIRST_ENTRY), badges.seen)
    }

    @Test
    fun same_day_last_year_shows_last_years_entry() = runTest(dispatcher) {
        val lastYear = fakeEntryRow("a", LocalDate(2025, 12, 14))
        val other = fakeEntryRow("b", LocalDate(2025, 12, 13))
        val badges = FakeBadgeRepository(book(Badge.SAME_DAY_LAST_YEAR to listOf(earnedOn)))
        val viewModel = BadgeDetailViewModel(Badge.SAME_DAY_LAST_YEAR, badges, FakeEntryRepository(rows = listOf(other, lastYear)))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        advanceUntilIdle()
        assertEquals(lastYear, viewModel.state.value?.lastYear)
    }

    /** 작년 일기를 읽지 못해도 배지까지 빈 화면이 되지 않음 */
    @Test
    fun an_unreadable_last_year_still_shows_the_badge() = runTest(dispatcher) {
        val badges = FakeBadgeRepository(book(Badge.SAME_DAY_LAST_YEAR to listOf(earnedOn)))
        val unreadable = object : EntryRepository by FakeEntryRepository() {
            override fun day(date: LocalDate) = flow<List<EntryRow>> { error("읽기 실패") }
        }
        val viewModel = BadgeDetailViewModel(Badge.SAME_DAY_LAST_YEAR, badges, unreadable)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        advanceUntilIdle()
        assertEquals(Badge.SAME_DAY_LAST_YEAR, viewModel.state.value?.badge)
        assertNull(viewModel.state.value?.lastYear)
    }

    @Test
    fun other_badges_do_not_look_up_last_year() = runTest(dispatcher) {
        val badges = FakeBadgeRepository(book(Badge.FIRST_ENTRY to listOf(earnedOn)))
        val viewModel =
            BadgeDetailViewModel(Badge.FIRST_ENTRY, badges, FakeEntryRepository(rows = listOf(fakeEntryRow("a", LocalDate(2025, 12, 14)))))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        advanceUntilIdle()
        assertNull(viewModel.state.value?.lastYear)
    }
}
