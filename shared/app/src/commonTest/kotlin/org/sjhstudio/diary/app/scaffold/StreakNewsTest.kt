package org.sjhstudio.diary.app.scaffold

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.app.navigation.HomeKey
import org.sjhstudio.diary.core.data.AfterSaveTurn
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.NewBadge

// 저장 뒤 소식: 저장·연속 토스트, 기념일 카드, 기록 시트, 알림 허용 묻기
@OptIn(ExperimentalCoroutinesApi::class)
class StreakNewsTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val fixture = ShellFixture()

    private fun streakOf(days: Int) =
        Streak(days, writtenToday = true, start = LocalDate(2026, 12, 1), longest = days, daysWritten = days, brokenBefore = false)

    /** 앱이 [days] - 1일을 본 뒤 이번 저장으로 [days]일이 됨 */
    private fun TestScope.growingShell(days: Int, ads: AfterSaveAds): AppShellViewModel {
        fixture.streaks.streak.value = streakOf(days - 1)
        val shell = fixture.shell(ads = ads)
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(days)
        return shell
    }

    /** 앱 틀처럼 소식을 받아 적고 닫음. [close]가 거짓인 소식은 띄운 채로 둠 */
    private fun TestScope.newsOf(shell: AppShellViewModel, close: (SaveNews) -> Boolean = { true }): List<SaveNews> {
        val news = mutableListOf<SaveNews>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            shell.streakNews.news.filterNotNull().collect {
                news += it.news
                if (close(it.news)) shell.streakNews.newsClosed(it.id)
            }
        }
        return news
    }

    /**
     * 토스트가 떠 있는 동안 다시 저장해도 다음 토스트가 뜨고 막히지 않음
     * 화면 모델은 바로 이어 돌고(Main.immediate) 앱 틀은 따로 돌아, 앱 틀이 중간의 빈 값을 못 볼 수 있음
     */
    @Test
    fun saving_again_while_the_toast_shows_still_shows_the_next_toast() = runTest(dispatcher) {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val shell = fixture.shell(ads = FakeAds(due = false))
        val shown = mutableListOf<SaveNews>()
        backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
            // 앱 틀처럼 소식이 바뀌면 앞 토스트를 거두고 새로 띄움
            shell.streakNews.news.collectLatest { news ->
                if (news == null) return@collectLatest
                shown += news.news
                delay(3_000)
                shell.streakNews.newsClosed(news.id)
            }
        }
        shell.saved("e1")
        advanceTimeBy(1_000)
        shell.saved("e2")
        advanceTimeBy(1_000)
        shell.saved("e3")
        advanceTimeBy(4_000)
        assertEquals(listOf<SaveNews>(SaveNews.Saved, SaveNews.Saved, SaveNews.Saved), shown)
        assertNull(shell.streakNews.news.value)
    }

    /** 광고가 닫힌 뒤 토스트 */
    @Test
    fun streak_toast_comes_after_the_ad() = runTest(dispatcher) {
        val ads = FakeAds(due = true)
        val shell = growingShell(3, ads)
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(1, ads.shown)
        assertEquals(listOf<SaveNews>(SaveNews.Streak(3)), news)
    }

    /** 그날 힘든 기분이면 토스트와 카드가 그 사실을 들고 감 */
    @Test
    fun hard_day_is_carried_to_the_toast_and_the_card() = runTest(dispatcher) {
        fixture.streaks.hardDay = true
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Streak(3, hardDay = true)), news)

        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        fixture.streaks.streak.value = streakOf(7)
        shell.saved("e2")
        advanceUntilIdle()
        assertEquals(AnniversaryCardState(card, art = null, hardDay = true), shell.streakNews.card.value)
    }

    /** 광고가 떠 있는 동안은 소식을 띄우지 않고 닫힌 뒤에 띄움 */
    @Test
    fun toast_waits_until_the_ad_closes() = runTest(dispatcher) {
        val closed = CompletableDeferred<Unit>()
        val ads =
            object : AfterSaveAds {
                override suspend fun prepare() = Unit

                override suspend fun turn() = if (show()) AfterSaveTurn.Ad else AfterSaveTurn.None

                override suspend fun show(): Boolean {
                    closed.await()
                    return true
                }
            }
        val shell = growingShell(3, ads)
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(emptyList(), news)

        closed.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Streak(3)), news)
    }

    /** 기념일이면 토스트 대신 카드 */
    @Test
    fun anniversary_card_replaces_the_toast() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(AnniversaryCardState(card, art = null), shell.streakNews.card.value)
        assertTrue(news.isEmpty())
        assertEquals(listOf<Anniversary>(card), fixture.streaks.shown)
    }

    /** 리뷰 창을 띄운 저장은 카드를 홈으로 미룸. 두 안내가 겹치지 않게 */
    @Test
    fun review_defers_the_card_to_home() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        fixture.reviewDue = true
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.saved("e1")
        advanceUntilIdle()
        assertNull(shell.streakNews.card.value)
        assertTrue(fixture.streaks.shown.isEmpty())

        // 저장 뒤 토스트가 떠 있는 동안 홈 카드는 기다림. 한 번에 하나
        shell.homeClear(true)
        advanceUntilIdle()
        assertNull(shell.streakNews.card.value)
        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
    }

    /** 저장 뒤 차례가 끝나기 전에 홈을 떠나면 카드를 띄우지 않음 */
    @Test
    fun leaving_home_before_the_save_turn_ends_keeps_the_card_for_later() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        fixture.reviewDue = true
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.saved("e1")
        advanceUntilIdle()
        shell.homeClear(true)
        advanceUntilIdle()
        shell.homeClear(false)
        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()
        assertNull(shell.streakNews.card.value)
        assertTrue(fixture.streaks.shown.isEmpty())

        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
    }

    /** 카드를 닫은 뒤에 알림 허용을 물음 */
    @Test
    fun notification_is_asked_after_the_card_closes() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        fixture.streaks.nextAnniversary = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.askDue = true
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertTrue(news.isEmpty())
        shell.streakNews.cardClosed()
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.AskNotification), news)
        assertFalse(fixture.askDue)
    }

    /** [배지 보기]로 연 화면 위에 알림 허용 창이 뜨지 않음. 묻지 않았으니 다음 저장 소식 뒤에 물음 */
    @Test
    fun opening_the_badge_leaves_the_ask_for_the_next_save() = runTest(dispatcher) {
        fixture.askDue = true
        fixture.earnable = listOf(NewBadge(Badge.FIRST_ENTRY, 1, LocalDate(2026, 12, 1)))
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(1, shell.streakNews.badgeCard.value?.size)

        shell.badgesOpened()
        advanceUntilIdle()
        assertNull(shell.streakNews.badgeCard.value)
        assertEquals(emptyList(), news)
        assertTrue(fixture.askDue)

        fixture.earnable = emptyList()
        fixture.streaks.streak.value = streakOf(4)
        shell.saved("e2")
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(4), SaveNews.AskNotification), news)
    }

    /** 홈을 열 때도 카드. 저장 뒤 카드와 겹쳐도 한 번만 */
    @Test
    fun home_shows_the_card_once() = runTest(dispatcher) {
        val card = Anniversary.StreakDays(30, LocalDate(2026, 11, 6))
        fixture.streaks.nextAnniversary = card
        // 홈이 그림을 읽는 사이 저장 뒤 차례가 겹침
        val loading = CompletableDeferred<Unit>()
        fixture.streaks.artGate = loading
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.homeClear(true)
        shell.saved("e1")
        advanceUntilIdle()
        loading.complete(Unit)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        assertEquals(listOf<Anniversary>(card), fixture.streaks.shown)
        // 앱 틀처럼 카드가 떠 있는 동안은 홈이 가려짐
        shell.homeClear(false)
        advanceUntilIdle()
        shell.streakNews.cardClosed()
        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(null, shell.streakNews.card.value)
        assertEquals(listOf<Anniversary>(card), fixture.streaks.shown)
    }

    /** 홈에서 미룬 두 카드는 하나씩. 기념일 카드를 닫고 홈이 다시 보이면 배지 카드 */
    @Test
    fun home_shows_deferred_cards_one_at_a_time() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        val badge = NewBadge(Badge.FIRST_ENTRY, 1, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        fixture.earnable = listOf(badge)
        fixture.reviewDue = true
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.saved("e1")
        advanceUntilIdle()
        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()

        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        assertNull(shell.streakNews.badgeCard.value)

        // 앱 틀처럼 카드가 떠 있는 동안은 홈이 가려짐
        shell.homeClear(false)
        advanceUntilIdle()
        shell.streakNews.cardClosed()
        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(listOf(badge), shell.streakNews.badgeCard.value)
    }

    /** 카드와 시트를 연 채 위젯을 누르면 새로 열린 화면을 덮지 않고, 닫지 않은 카드는 홈에서 다시 뜸 */
    @Test
    fun cards_left_from_outside_wait_for_home() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(7)
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        val badge = NewBadge(Badge.FIRST_ENTRY, 1, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        fixture.earnable = listOf(badge)
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        shell.streakNews.openSheet()

        shell.leftFromOutside()
        advanceUntilIdle()
        assertNull(shell.streakNews.card.value)
        assertNull(shell.streakNews.badgeCard.value)
        assertFalse(shell.streakNews.sheet.value)

        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        shell.homeClear(false)
        advanceUntilIdle()
        shell.streakNews.cardClosed()
        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(listOf(badge), shell.streakNews.badgeCard.value)

        // 배지 카드도 같음
        shell.homeClear(false)
        advanceUntilIdle()
        shell.leftFromOutside()
        assertNull(shell.streakNews.badgeCard.value)
        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(listOf(badge), shell.streakNews.badgeCard.value)
    }

    /** 끊긴 뒤 처음 쓴 날은 다시 1일째 토스트, 처음 쓴 일기는 저장 토스트 */
    @Test
    fun restart_toast_only_after_a_break() = runTest(dispatcher) {
        val broken = Streak(0, writtenToday = false, start = null, longest = 5, daysWritten = 5, brokenBefore = true)
        fixture.streaks.streak.value = broken
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        advanceUntilIdle()
        fixture.streaks.streak.value =
            Streak(1, writtenToday = true, start = LocalDate(2026, 12, 6), longest = 5, daysWritten = 6, brokenBefore = true)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(SaveNews.Restart, news.first())
    }

    @Test
    fun first_ever_entry_gets_the_saved_toast() = runTest(dispatcher) {
        fixture.streaks.streak.value = Streak.NONE
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(1)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 1일째와 끊긴 뒤에는 연속 토스트 대신 저장 토스트 */
    @Test
    fun no_streak_toast_on_the_first_day() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(1)
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 앱을 열 때와 연속 기록이 바뀔 때마다 알림을 다시 맞춤. 같은 값이면 다시 하지 않음 */
    @Test
    fun reminders_follow_the_streak() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(1)
        fixture.shell()
        advanceUntilIdle()
        assertEquals(1, fixture.refreshed)
        fixture.streaks.streak.value = streakOf(2)
        advanceUntilIdle()
        assertEquals(2, fixture.refreshed)
        fixture.streaks.streak.value = streakOf(2)
        advanceUntilIdle()
        assertEquals(2, fixture.refreshed)
    }

    /** 토스트가 닫힌 뒤 알림 허용을 한 번만 물음 */
    @Test
    fun notification_is_asked_once_after_the_toast() = runTest(dispatcher) {
        fixture.askDue = true
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(4)
        shell.saved("e2")
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.AskNotification, SaveNews.Streak(4)), news)
    }

    /** 일수가 늘지 않는 저장(지난 일기 고치기, 같은 날 두 번째 일기)은 저장 토스트 */
    @Test
    fun saving_without_growth_shows_the_saved_toast() = runTest(dispatcher) {
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.Saved), news)
    }

    /** 카드로 알린 일수도 알린 것으로 봄. 고쳐 저장하면 저장 토스트 */
    @Test
    fun card_counts_as_announced() = runTest(dispatcher) {
        val shell = growingShell(7, FakeAds(due = false))
        fixture.streaks.nextAnniversary = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        shell.streakNews.cardClosed()
        advanceUntilIdle()
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 카드가 떠 있는 동안 잠겨 차례를 거둬도 그 일수는 알린 것. 고쳐 저장하면 저장 토스트 */
    @Test
    fun locking_while_the_card_shows_still_counts_as_announced() = runTest(dispatcher) {
        val shell = growingShell(7, FakeAds(due = false))
        fixture.streaks.nextAnniversary = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        fixture.locked.value = true
        advanceUntilIdle()
        fixture.locked.value = false
        shell.streakNews.cardClosed()
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 카드 그림을 읽는 사이 잠겨 차례를 거두면 본 것으로 적지 않음. 홈을 다시 열면 뜸 */
    @Test
    fun locking_while_the_card_art_loads_keeps_the_card_for_later() = runTest(dispatcher) {
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        val loading = CompletableDeferred<Unit>()
        val shell = growingShell(7, FakeAds(due = false))
        fixture.streaks.nextAnniversary = card
        fixture.streaks.artGate = loading
        shell.saved("e1")
        advanceUntilIdle()
        fixture.locked.value = true
        advanceUntilIdle()
        assertNull(shell.streakNews.card.value)
        assertEquals(emptyList(), fixture.streaks.shown)

        fixture.locked.value = false
        loading.complete(Unit)
        shell.homeClear(true)
        advanceUntilIdle()
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        assertEquals(listOf<Anniversary>(card), fixture.streaks.shown)
    }

    /** 지우기·자정으로 줄었다가 다시 늘면 토스트 */
    @Test
    fun toast_returns_after_the_streak_drops() = runTest(dispatcher) {
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(2)
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(3)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.Streak(3)), news)
    }

    /** 연속을 읽지 못하다 다시 읽은 값은 본 것으로 둠. 늘지 않은 저장에 연속 토스트가 뜨지 않음 */
    @Test
    fun streak_read_after_a_failed_read_is_not_announced_as_grown() = runTest(dispatcher) {
        fixture.streaks.streak.value = null
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        advanceUntilIdle()
        fixture.streaks.streak.value = streakOf(5)
        advanceUntilIdle()
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 연속을 읽지 못하면 연속 소식 없이 저장 토스트 */
    @Test
    fun saving_while_the_streak_cannot_be_read_shows_the_saved_toast() = runTest(dispatcher) {
        fixture.streaks.streak.value = null
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 연속이 없는 첫날에는 묻지 않음. 연속 알림이 쓸모 있는 때에 물음 */
    @Test
    fun notification_is_not_asked_without_a_streak() = runTest(dispatcher) {
        fixture.streaks.streak.value = streakOf(1)
        fixture.askDue = true
        val shell = fixture.shell(ads = FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
        assertTrue(fixture.askDue)
    }

    /** 첫 광고 안내에 답한 뒤 광고, 그 뒤 토스트 */
    @Test
    fun streak_toast_waits_for_the_first_ad_notice() = runTest(dispatcher) {
        val ads = FakeAds(notice = true)
        val shell = growingShell(2, ads)
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertTrue(news.isEmpty())
        shell.confirmAdNotice()
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Streak(2)), news)
    }

    /** 늘어난 저장은 저장 토스트 대신 연속 토스트 하나(광고 없는 Plus) */
    @Test
    fun streak_toast_replaces_the_saved_toast() = runTest(dispatcher) {
        val shell = growingShell(2, FakeAds(due = false))
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Streak(2)), news)
    }

    /** 광고 차례였던 저장도 광고가 닫힌 뒤 저장 토스트 */
    @Test
    fun saved_toast_comes_after_the_ad() = runTest(dispatcher) {
        val ads = FakeAds(due = true)
        fixture.streaks.streak.value = streakOf(1)
        val shell = fixture.shell(ads = ads)
        val news = newsOf(shell)
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(1, ads.shown)
        assertEquals(listOf<SaveNews>(SaveNews.Saved), news)
    }

    /** 토스트의 [기록 보기]로 연 시트가 닫힌 뒤에 알림 허용을 물음 */
    @Test
    fun notification_waits_for_the_sheet() = runTest(dispatcher) {
        // 화면 모델이 닫기 안에서 바로 이어 돌아도(Main.immediate) 시트가 먼저 열려 있음
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        fixture.askDue = true
        val shell = growingShell(3, FakeAds(due = false))
        val news = mutableListOf<SaveNews>()
        // 앱 틀은 따로 돎. 시험이 기다리게 배경이 아닌 곳에 두고 끝에 멈춤
        val host =
            launch(StandardTestDispatcher(testScheduler)) {
                shell.streakNews.news.filterNotNull().collect {
                    news += it.news
                    shell.streakNews.newsClosed(it.id, openSheet = it.news is SaveNews.Streak)
                }
            }
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf<SaveNews>(SaveNews.Streak(3)), news)
        assertTrue(shell.streakNews.sheet.value)
        assertTrue(fixture.askDue)

        shell.streakNews.sheetClosed()
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.AskNotification), news)
        assertFalse(fixture.askDue)
        host.cancel()
    }

    /** 알림 허용 창을 띄운 뒤에 물은 것으로 적음. 그 전에 앱이 꺼지면 다음에 다시 물음 */
    @Test
    fun notification_ask_is_recorded_after_it_is_shown() = runTest(dispatcher) {
        fixture.askDue = true
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell) { it !is SaveNews.AskNotification }
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.AskNotification), news)
        assertTrue(fixture.askDue)

        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()
        assertFalse(fixture.askDue)
    }

    /** 묻기 전에 잠기면 소식을 거두고 물은 것으로 적지 않음. 다음 늘어난 저장에 물음 */
    @Test
    fun locking_before_the_ask_keeps_it_for_the_next_save() = runTest(dispatcher) {
        fixture.askDue = true
        val shell = growingShell(3, FakeAds(due = false))
        val news = newsOf(shell) { false }
        shell.saved("e1")
        advanceUntilIdle()
        assertEquals(SaveNews.Streak(3), shell.streakNews.news.value?.news)

        fixture.locked.value = true
        advanceUntilIdle()
        assertNull(shell.streakNews.news.value)
        assertTrue(fixture.askDue)

        fixture.locked.value = false
        fixture.streaks.streak.value = streakOf(4)
        shell.saved("e2")
        advanceUntilIdle()
        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()
        assertEquals(SaveNews.AskNotification, shell.streakNews.news.value?.news)
        shell.streakNews.newsClosed(shell.streakNews.news.value!!.id)
        advanceUntilIdle()
        assertEquals(listOf(SaveNews.Streak(3), SaveNews.Streak(4), SaveNews.AskNotification), news)
        assertFalse(fixture.askDue)
    }

    /** 공유 화면에 다녀와도 시트와 카드는 닫을 때까지 남음 */
    @Test
    fun sheet_and_card_stay_until_closed() = runTest(dispatcher) {
        val card = Anniversary.StreakDays(7, LocalDate(2026, 12, 1))
        fixture.streaks.nextAnniversary = card
        val shell = fixture.shell(ads = FakeAds(due = false))
        shell.streakNews.openSheet()
        shell.homeClear(true)
        advanceUntilIdle()
        shell.screenShown(HomeKey)
        advanceUntilIdle()
        assertTrue(shell.streakNews.sheet.value)
        assertEquals(card, shell.streakNews.card.value?.anniversary)
        shell.streakNews.sheetClosed()
        shell.streakNews.cardClosed()
        assertFalse(shell.streakNews.sheet.value)
        assertNull(shell.streakNews.card.value)
    }
}
