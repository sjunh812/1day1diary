package org.sjhstudio.diary.app.scaffold

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.app.navigation.EntryDetailKey
import org.sjhstudio.diary.app.navigation.HomeKey
import org.sjhstudio.diary.app.navigation.SettingsKey
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeDraftRepository
import org.sjhstudio.diary.core.testing.FakeEntryRepository

@OptIn(ExperimentalCoroutinesApi::class)
class HomeBadgeHintsTest {
    private val dispatcher = StandardTestDispatcher()
    private val badges = FakeBadgeRepository(book(8))
    private val events = BadgeHintEvents(badges)
    private val drafts = events.drafts(FakeDraftRepository())

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun home_claims_a_shown_hint_once_and_dismisses_on_navigation() = runTest(dispatcher) {
        val shell = ShellFixture().shell(ads = FakeAds(due = false), badgeHintEvents = events)
        val id = drafts.commit(DraftKey.New())
        badges.book.value = book(9)
        shell.saved(id)
        shell.screenShown(EntryDetailKey(id))
        runCurrent()
        shell.screenShown(HomeKey)
        val hint = requireNotNull(shell.badgeHints.hint.value)
        assertEquals(Badge.PHOTO_ENTRIES, hint.badge)
        assertEquals(0, badges.hintsShown.size)
        repeat(2) { shell.badgeHints.shown(hint) }
        runCurrent()
        assertEquals(listOf(hint), badges.hintsShown)
        shell.screenShown(SettingsKey)
        assertNull(shell.badgeHints.hint.value)
    }

    @Test
    fun ad_or_review_takes_the_turn_even_when_a_badge_is_close() = runTest(dispatcher) {
        for (ad in listOf(false, true)) {
            val fixture = ShellFixture().apply { reviewDue = !ad }
            val shell = fixture.shell(ads = FakeAds(due = ad), badgeHintEvents = events)
            badges.book.value = book(8)
            val id = drafts.commit(DraftKey.New())
            badges.book.value = book(9)
            shell.saved(id)
            runCurrent()
            assertNull(shell.badgeHints.hint.value)
        }
    }

    @Test
    fun restoration_alone_never_triggers_and_favorite_requires_growth() = runTest(dispatcher) {
        val hints = HomeBadgeHints(backgroundScope, events)
        val entries = events.entries(FakeEntryRepository())
        runCurrent()
        badges.book.value = book(9)
        runCurrent()
        assertNull(hints.hint.value)
        entries.toggleFavorite("id")
        runCurrent()
        badges.book.value = book(9, favorites = 9)
        runCurrent()
        assertEquals(Badge.FAVORITES, hints.hint.value?.badge)
        entries.toggleFavorite("id")
        badges.book.value = book(9, favorites = 8)
        runCurrent()
        assertNull(hints.hint.value)
    }

    @Test
    fun locking_cancels_pending_and_visible_hints() = runTest(dispatcher) {
        val fixture = ShellFixture()
        val shell = fixture.shell(ads = FakeAds(due = false), badgeHintEvents = events)
        shell.saved(drafts.commit(DraftKey.New()))
        runCurrent()
        fixture.locked.value = true
        runCurrent()
        badges.book.value = book(9)
        fixture.locked.value = false
        runCurrent()
        assertNull(shell.badgeHints.hint.value)
    }

    @Test
    fun favorite_completed_after_lock_does_not_show_on_unlock() = runTest(dispatcher) {
        val fixture = ShellFixture()
        val shell = fixture.shell(ads = FakeAds(due = false), badgeHintEvents = events)
        val finish = CompletableDeferred<Unit>()
        val entries = events.entries(object : EntryRepository by FakeEntryRepository() {
            override suspend fun toggleFavorite(id: String) = finish.await()
        })
        launch { entries.toggleFavorite("id") }
        runCurrent()
        fixture.locked.value = true
        runCurrent()
        badges.book.value = book(8, favorites = 9)
        finish.complete(Unit)
        runCurrent()
        fixture.locked.value = false
        runCurrent()
        assertNull(shell.badgeHints.hint.value)
    }

    @Test
    fun intermediate_count_waits_for_photos_unless_interrupted() = runTest(dispatcher) {
        for (interrupted in listOf(true, false)) {
            val hints = HomeBadgeHints(backgroundScope, events)
            badges.book.value = book(8)
            drafts.commit(DraftKey.New())
            hints.saving()
            hints.savedWithoutPrompt()
            runCurrent()
            val entry = BadgeView(BadgeStatus(Badge.ENTRY_COUNT, emptyList(), 21, 50), emptyList(), false)
            badges.book.value = BadgeBook(book(8).badges + entry)
            runCurrent()
            assertNull(hints.hint.value)
            if (interrupted) hints.clear()
            badges.book.value = BadgeBook(book(9).badges + entry)
            runCurrent()
            assertEquals(if (interrupted) null else Badge.PHOTO_ENTRIES, hints.hint.value?.badge)
        }
    }

    private fun book(photos: Int, favorites: Int = 8): BadgeBook {
        fun view(badge: Badge, count: Int) = BadgeView(BadgeStatus(badge, emptyList(), count, 10), emptyList(), false)
        return BadgeBook(listOf(view(Badge.PHOTO_ENTRIES, photos), view(Badge.FAVORITES, favorites)))
    }
}
