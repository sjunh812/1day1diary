package org.sjhstudio.diary.feature.badge

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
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
