package org.sjhstudio.diary.core.data.badge

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.diary.entry
import org.sjhstudio.diary.core.data.diary.memoryDatabase
import org.sjhstudio.diary.core.data.diary.seed
import org.sjhstudio.diary.core.datastore.BadgeStore
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.TestClock

// 받은 배지는 줄지 않고, 업데이트 첫 세기·복원은 조건을 채운 날로 조용히 적음
@OptIn(ExperimentalCoroutinesApi::class)
class BadgeRepositoryTest {
    private val today = LocalDate(2026, 12, 13)
    private val clock = TestClock(today.atStartOfDayIn(TimeZone.UTC) + 12.hours)

    // DB도 시험 시계 위에서. 실제 스레드에 두면 느린 CI에서 지켜보기의 첫 읽기가 누르기보다 늦음
    private val dispatcher = StandardTestDispatcher()
    private val db = memoryDatabase(dispatcher)
    private val prefs = InMemoryDataStore(emptyPreferences())
    private val hints = InMemoryDataStore(emptyPreferences())
    private val store = BadgeStore(prefs, hints)

    private val inUse = MutableStateFlow(emptySet<Badge>())

    // 세는 일도 시험 시계 위에서. 실제 스레드에 두면 바쁜 CI에서 가상 시간과 어긋남
    private fun TestScope.repo(region: String? = "KR") = DefaultBadgeRepository(
        db = lazy { db },
        store = store,
        today = Today(clock, { TimeZone.UTC }) { awaitCancellation() },
        timeZone = { TimeZone.UTC },
        region = { region },
        inUse = inUse,
        scope = backgroundScope,
        compute = StandardTestDispatcher(testScheduler),
        clock = clock
    )

    @Test
    fun failed_hint_write_is_remembered_until_next_launch_and_does_not_change_backup() = runTest(dispatcher) {
        val repo = repo()
        write(0, 1, 2, 3, 4, 5, 6, 7)
        repo.recount()
        val before = repo.backup()
        val entry = repo.book.filterNotNull().first().nearby.single()
        assertEquals(entry, repo.eligibleHint(listOf(entry)))
        hints.failWrites = true
        repo.hintShown(entry)
        assertNull(repo.eligibleHint(listOf(entry)))
        assertEquals(before, repo.backup())
    }

    @Test
    fun a_third_hint_waits_until_the_first_is_exactly_a_week_old() = runTest(dispatcher) {
        db.seed(*Array(9) { entry("d$it", favorite = true, placeName = "장소 $it") })
        val repo = repo()
        repo.recount()
        val candidates = repo.book.filterNotNull().first().nearby
        assertEquals(listOf(Badge.FAVORITES, Badge.PLACES, Badge.ENTRY_COUNT), candidates.map { it.badge })
        val before = repo.backup()
        repo.hintShown(candidates.first())
        repo.hintShown(candidates[1])
        clock.advance(168.hours - 1.seconds)
        assertNull(repo.eligibleHint(candidates))
        clock.advance(1.seconds)
        assertEquals(candidates.last(), repo.eligibleHint(candidates))
        assertEquals(before, repo.backup())
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun day(back: Int) = today.minus(DatePeriod(days = back))

    private suspend fun write(vararg back: Int) = db.seed(
        *back.map {
            entry("d$it", date = day(it).toString(), createdAt = day(it).atTime(LocalTime(20, 30)).toInstant(TimeZone.UTC))
        }.toTypedArray()
    )

    @Test
    fun first_count_after_update_backdates_and_stays_quiet() = runTest(dispatcher) {
        write(10)
        val repo = repo()
        assertEquals(emptyList(), repo.recount())
        val state = store.current()
        assertEquals(listOf(day(10)), state.earned[Badge.FIRST_ENTRY.id])
        assertTrue(Badge.FIRST_ENTRY.id in state.fresh)
        assertTrue(state.retroDone)
    }

    @Test
    fun later_badges_are_announced_and_dated_today() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        write(0)
        val news = repo.recount()
        assertEquals(listOf(Badge.FIRST_ENTRY), news.map { it.badge })
        assertEquals(today, news.single().day)
        assertEquals(emptyList(), repo.recount())
    }

    @Test
    fun deleting_entries_keeps_earned_badges() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        write(0)
        repo.recount()
        db.entryDao().setDeletedAt("d0", deletedAt = 1L, now = 1L)
        repo.recount()
        val book = repo.book.filterNotNull().first()
        assertTrue(book[Badge.FIRST_ENTRY].earned)
        assertEquals(1, book.earnedCount)
    }

    /** 일기를 지워 다시 센 수가 줄어도 다음 목표는 받은 단계 다음 */
    @Test
    fun the_next_goal_follows_the_kept_tier() = runTest(dispatcher) {
        val repo = repo()
        write(*IntArray(10) { it })
        repo.recount()
        db.entryDao().setDeletedAt("d0", deletedAt = 1L, now = 1L)
        repo.recount()
        val view = repo.book.filterNotNull().first()[Badge.ENTRY_COUNT]
        assertEquals(1, view.tier)
        assertEquals(9, view.status.progress)
        assertEquals(50, view.goal)
    }

    /** 첫 해 첫눈이 빠져 있어도 카드 햇수는 모은 해 수 */
    @Test
    fun a_repeating_badge_is_announced_with_every_kept_year() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        repo.mergeBackup(BadgeBackup(earned = mapOf(Badge.FIRST_SNOW.id to listOf(LocalDate(2025, 12, 1))), progress = BadgeProgress()))
        db.seed(entry("snow", date = today.toString(), createdAt = clock.now()).copy(weather = Weather.SNOW))
        val news = repo.recount().single { it.badge == Badge.FIRST_SNOW }
        assertEquals(2, news.tier)
        assertEquals(today, news.day)
    }

    @Test
    fun seasons_flip_in_southern_countries() = runTest(dispatcher) {
        val repo = repo(region = "PE")
        repo.recount()
        write(*IntArray(10) { it })
        val news = repo.recount()
        assertTrue(news.single { it.badge == Badge.SUMMER }.flipped)
        val earned = store.current().earned
        assertTrue(Badge.SUMMER.id in earned)
        assertFalse(Badge.WINTER.id in earned)
    }

    /** 예전 앱을 쓰지 않은 사람에게 받을 수 없는 배지를 세지 않음 */
    @Test
    fun the_legacy_badge_shows_only_after_it_is_earned() = runTest(dispatcher) {
        write(0)
        val repo = repo()
        repo.recount()
        val fresh = repo.book.filterNotNull().first().badges
        assertEquals(Badge.entries - Badge.LEGACY, fresh.map { it.badge })
        db.seed(entry("old").copy(legacyId = 1))
        repo.recount()
        assertEquals(Badge.entries.size, repo.book.filterNotNull().first { it.badges.size > fresh.size }.badges.size)
    }

    @Test
    fun seen_clears_the_new_dot() = runTest(dispatcher) {
        write(3)
        val repo = repo()
        repo.recount()
        repo.seen(Badge.FIRST_ENTRY)
        assertTrue(Badge.FIRST_ENTRY.id !in store.current().fresh)
    }

    /** 모음을 열면 칩과 탭에는 그만 알리고, 배지마다의 새 표시는 남김 */
    @Test
    fun opening_the_collection_clears_the_news_but_keeps_each_new_badge() = runTest(dispatcher) {
        write(3)
        val repo = repo()
        repo.recount()
        assertTrue(repo.book.filterNotNull().first().hasNews)
        repo.collectionOpened()
        val book = repo.book.filterNotNull().first { !it.hasNews }
        assertTrue(book[Badge.FIRST_ENTRY].fresh)

        store.earn(mapOf(Badge.DAILY_STREAK.id to listOf(day(5))), fresh = setOf(Badge.DAILY_STREAK.id))
        assertTrue(repo.book.filterNotNull().first { it.hasNews }[Badge.FIRST_ENTRY].fresh)
    }

    /** 다음 버전의 배지는 모음에 없어 눌러 지울 수 없음 */
    @Test
    fun an_unknown_badge_from_a_backup_is_not_news() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        repo.mergeBackup(BadgeBackup(earned = mapOf("future_badge" to listOf(day(1))), progress = BadgeProgress()))
        assertTrue("future_badge" in store.current().fresh)
        assertFalse(repo.book.filterNotNull().first().hasNews)
    }

    @Test
    fun backup_merge_keeps_higher_tier_and_earlier_day() = runTest(dispatcher) {
        val repo = repo()
        store.earn(mapOf(Badge.DAILY_STREAK.id to listOf(day(5))), fresh = emptySet())
        repo.mergeBackup(
            BadgeBackup(
                earned = mapOf(Badge.DAILY_STREAK.id to listOf(day(40), day(10)), "future_badge" to listOf(day(1))),
                progress = BadgeProgress(editSaves = 4, themeColorsUsed = setOf("rose"))
            )
        )
        val state = store.current()
        assertEquals(listOf(day(40), day(10)), state.earned[Badge.DAILY_STREAK.id])
        assertEquals(listOf(day(1)), state.earned["future_badge"])
        assertEquals(4, state.progress.editSaves)
        assertTrue(Badge.DAILY_STREAK.id in state.fresh)
    }

    @Test
    fun tiers_from_a_later_version_stay_stored_but_show_only_known_ones() = runTest(dispatcher) {
        val repo = repo()
        val sixTiers = (60 downTo 10 step 10).map(::day)
        repo.mergeBackup(BadgeBackup(earned = mapOf(Badge.DAILY_STREAK.id to sixTiers), progress = BadgeProgress()))
        repo.recount()
        val view = repo.book.filterNotNull().first()[Badge.DAILY_STREAK]
        assertEquals(Badge.DAILY_STREAK.tiers.size, view.tier)
        assertEquals(sixTiers, store.current().earned[Badge.DAILY_STREAK.id])
    }

    @Test
    fun the_book_waits_for_the_first_count_over_past_entries() = runTest(dispatcher) {
        write(10)
        val repo = repo()
        val shown = mutableListOf<BadgeBook?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.book.collect(shown::add) }
        delay(1.seconds)
        // 받은 배지 없음(0개)으로 먼저 보이지 않음
        assertEquals(listOf<BadgeBook?>(null), shown)
        repo.recount()
        assertTrue(repo.book.filterNotNull().first().earnedCount > 0)
        assertTrue(shown.filterNotNull().all { it.earnedCount > 0 })
    }

    /** 탭을 다시 열 때 빈 값부터 시작하면 칩이 늦게 나타남 */
    @Test
    fun a_watched_book_is_there_for_the_next_screen_at_once() = runTest(dispatcher) {
        write(10)
        val repo = repo()
        repo.recount()
        backgroundScope.launch { repo.book.collect {} }
        val first = repo.book.filterNotNull().first()
        assertSame(first, repo.book.value)
    }

    @Test
    fun an_earlier_year_from_a_restore_joins_a_repeating_badge_by_year() = runTest(dispatcher) {
        val repo = repo()
        val thisYear = LocalDate(2025, 12, 1)
        val earlier = LocalDate(2024, 12, 3)
        repo.mergeBackup(BadgeBackup(earned = mapOf(Badge.FIRST_SNOW.id to listOf(thisYear)), progress = BadgeProgress()))
        repo.mergeBackup(BadgeBackup(earned = mapOf(Badge.FIRST_SNOW.id to listOf(earlier)), progress = BadgeProgress()))
        assertEquals(listOf(earlier, thisYear), store.current().earned[Badge.FIRST_SNOW.id])
    }

    @Test
    fun badges_from_a_restore_keep_the_day_they_were_earned() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        repo.restoring { write(30) }
        assertEquals(listOf(day(30)), store.current().earned[Badge.FIRST_ENTRY.id])
        write(1)
        assertEquals(emptyList(), repo.recount().filter { it.badge == Badge.FIRST_ENTRY })
    }

    @Test
    fun older_entries_from_a_restore_move_the_earned_day_earlier() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        write(0)
        assertEquals(today, repo.recount().single { it.badge == Badge.FIRST_ENTRY }.day)
        repo.restoring { write(400) }
        assertEquals(listOf(day(400)), store.current().earned[Badge.FIRST_ENTRY.id])
        // 날만 바로잡아 새 배지 점은 다시 켜지 않음
        assertEquals(emptyList(), repo.recount())
    }

    @Test
    fun a_restore_of_newer_entries_keeps_the_earned_day() = runTest(dispatcher) {
        val repo = repo()
        write(10)
        repo.recount()
        repo.restoring { write(3) }
        assertEquals(listOf(day(10)), store.current().earned[Badge.FIRST_ENTRY.id])
    }

    @Test
    fun a_count_while_restoring_waits_and_keeps_the_past_day() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        lateinit var during: Deferred<List<NewBadge>>
        repo.restoring {
            write(30)
            // 합치는 사이 앱 복귀·설정 켜기로 도는 세기
            during = async { repo.recount() }
            testScheduler.advanceUntilIdle()
            assertFalse(during.isCompleted)
        }
        assertEquals(emptyList(), during.await())
        assertEquals(listOf(day(30)), store.current().earned[Badge.FIRST_ENTRY.id])
    }

    @Test
    fun a_restore_marks_the_past_entries_before_writing() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        repo.book.filterNotNull().first()
        val shown = mutableListOf<BadgeBook?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.book.collect(shown::add) }
        repo.restoring {
            write(30)
            // 여기서 앱이 꺼져도 다음 실행의 세기가 지난 일기로 셈
            assertTrue(store.current().pastPending)
            // 들어오는 동안에도 받은 배지는 그대로 보임
            delay(1.seconds)
            assertTrue(shown.isNotEmpty() && null !in shown)
        }
        assertFalse(store.current().pastPending)
        assertEquals(listOf(day(30)), store.current().earned[Badge.FIRST_ENTRY.id])
    }

    @Test
    fun a_full_disk_for_badges_does_not_stop_the_restore() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        prefs.failWrites = true
        var restored = false
        repo.restoring {
            write(30)
            restored = true
        }
        assertTrue(restored)
    }

    @Test
    fun a_restore_that_fails_partway_counts_what_arrived_quietly() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        assertFailsWith<IllegalStateException> {
            repo.restoring {
                write(30)
                error("복원 끊김")
            }
        }
        testScheduler.advanceUntilIdle()
        assertFalse(store.current().pastPending)
        assertEquals(listOf(day(30)), store.current().earned[Badge.FIRST_ENTRY.id])
        // 조용히 적었으니 다음 세기도 새로 받았다고 알리지 않음
        assertEquals(emptyList(), repo.recount())
    }

    @Test
    fun repeating_an_action_already_counted_does_not_announce_again() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        repo.used(Badge.EXPORTED)
        repo.used(Badge.EXPORTED)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(Badge.EXPORTED), news.receive().map { it.badge })
        assertTrue(news.tryReceive().isFailure)
    }

    @Test
    fun passport_only_when_country_differs_from_device_region() = runTest(dispatcher) {
        val repo = repo(region = "KR")
        repo.placeCountry("KR")
        repo.placeCountry(null)
        assertEquals(false, store.current().progress.abroad)
        repo.placeCountry("JP")
        assertEquals(true, store.current().progress.abroad)
    }

    @Test
    fun settings_on_before_update_are_backdated_quietly() = runTest(dispatcher) {
        inUse.value = setOf(Badge.AUTO_BACKUP, Badge.APP_LOCK)
        assertEquals(emptyList(), repo().recount())
        val earned = store.current().earned
        assertTrue(Badge.AUTO_BACKUP.id in earned && Badge.APP_LOCK.id in earned)
    }

    @Test
    fun turning_a_setting_on_is_announced_once() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.watchOutsideSave() }
        testScheduler.advanceUntilIdle()
        inUse.value = setOf(Badge.REMINDER_ON)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(Badge.REMINDER_ON), news.receive().map { it.badge })
        // 껐다 다시 켜도 다시 알리지 않고 배지는 남음
        inUse.value = emptySet()
        inUse.value = setOf(Badge.REMINDER_ON)
        testScheduler.advanceUntilIdle()
        assertTrue(news.tryReceive().isFailure)
        assertTrue(Badge.REMINDER_ON.id in store.current().earned)
    }

    /** 홈·달력·상세 어디서 즐겨찾기를 눌러도 채우는 순간 토스트 */
    @Test
    fun the_tenth_favorite_is_announced() = runTest(dispatcher) {
        val days = (1..10).toList().toIntArray()
        write(*days)
        val repo = repo()
        repo.recount()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.watchOutsideSave() }
        testScheduler.advanceUntilIdle()
        days.forEach {
            db.entryDao().toggleFavorite("d$it", 0L)
            testScheduler.advanceUntilIdle()
        }
        assertEquals(listOf(Badge.FAVORITES), news.receive().map { it.badge })
        assertTrue(news.tryReceive().isFailure)
    }

    /** 복원으로 즐겨찾기가 늘어 받은 배지는 토스트 없이 조용히 */
    @Test
    fun favorites_arriving_with_a_restore_are_not_toasted() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.watchOutsideSave() }
        testScheduler.advanceUntilIdle()
        val days = (1..10).toList().toIntArray()
        repo.restoring {
            write(*days)
            days.forEach { db.entryDao().toggleFavorite("d$it", 0L) }
        }
        testScheduler.advanceUntilIdle()
        assertTrue(Badge.FAVORITES.id in store.current().earned)
        assertTrue(news.tryReceive().isFailure)
    }

    @Test
    fun settings_already_on_when_the_app_opens_are_not_toasted() = runTest(dispatcher) {
        inUse.value = setOf(Badge.REMINDER_ON)
        val repo = repo()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.watchOutsideSave() }
        testScheduler.advanceUntilIdle()
        assertTrue(news.tryReceive().isFailure)
    }

    @Test
    fun export_is_announced() = runTest(dispatcher) {
        val repo = repo()
        repo.recount()
        val news = Channel<List<NewBadge>>(Channel.UNLIMITED)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repo.earnedOutsideSave.collect { news.send(it) } }
        testScheduler.advanceUntilIdle()
        repo.used(Badge.EXPORTED)
        assertEquals(listOf(Badge.EXPORTED), news.receive().map { it.badge })
    }
}
