package org.sjhstudio.diary.core.data

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.testing.InMemoryDataStore

// 업데이트 뒤 한 번 띄우는 새 기능 안내(스펙 014)
class FeatureIntroTest {
    private val store = WelcomeStore(InMemoryDataStore(emptyPreferences()))

    private fun TestScope.welcome() = DefaultWelcomeRepository(store, this) { null }

    /** 실행 하나. [welcome]은 그 실행의 시작 흐름 */
    private fun TestScope.repository(
        known: Boolean = false,
        welcome: WelcomeRepository = welcome(),
        widgetsPlaced: suspend () -> Boolean = { false }
    ) = FeatureIntros(
        store,
        { welcome.walkedThrough },
        flowOf(AppSettings(moodLook = MoodLook(themeId = if (known) MoodTheme.DOT.id else null))),
        widgetsPlaced
    )

    /** 전부터 쓰던 사람: 온보딩을 지난 실행에 마침 */
    private suspend fun TestScope.existingUser() = welcome().onboardingFinished()

    @Test
    fun an_existing_user_gets_the_newest_intro_once() = runTest {
        existingUser()
        val run = repository()

        assertEquals(FeatureIntro.WIDGETS, run.due())
        run.shown(FeatureIntro.WIDGETS)

        assertNull(repository().due())
    }

    @Test
    fun the_run_that_walked_through_the_onboarding_waits_for_the_next_run() = runTest {
        val first = welcome()
        first.onboardingFinished()

        assertNull(repository(welcome = first).due())
        assertEquals(FeatureIntro.WIDGETS, repository().due())
    }

    @Test
    fun the_letter_alone_also_holds_the_intro_until_the_next_run() = runTest {
        val first = welcome()
        first.letterRead()

        assertNull(repository(welcome = first).due())
    }

    @Test
    fun someone_already_using_the_feature_never_gets_it() = runTest {
        existingUser()

        // 기분 테마 안내만 조용히 본 것으로 적고, 새 안내는 그대로 띄움
        assertEquals(FeatureIntro.WIDGETS, repository(known = true).due())
        assertTrue(FeatureIntro.MOOD_THEMES.id in store.current().introsSeen)
    }

    /** 위젯을 이미 놓은 사람에게는 위젯 안내만 건너뜀 */
    @Test
    fun someone_with_a_widget_on_the_home_screen_skips_the_widget_intro() = runTest {
        existingUser()

        assertEquals(FeatureIntro.BADGES, repository(widgetsPlaced = { true }).due())
        assertTrue(FeatureIntro.WIDGETS.id in store.current().introsSeen)
    }

    @Test
    fun not_knowing_the_placed_widgets_still_shows_the_intro() = runTest {
        existingUser()

        assertEquals(FeatureIntro.WIDGETS, repository(widgetsPlaced = { error("홈 화면 앱이 답하지 않음") }).due())
    }

    @Test
    fun showing_an_intro_also_marks_older_ones_seen() = runTest {
        existingUser()
        repository().shown(FeatureIntro.entries.last())

        assertEquals(FeatureIntro.entries.map { it.id }.toSet(), store.current().introsSeen)
    }

    @Test
    fun only_a_changed_mood_theme_counts_as_known() {
        assertFalse(FeatureIntro.MOOD_THEMES.isKnown(AppSettings()))
        assertTrue(FeatureIntro.MOOD_THEMES.isKnown(AppSettings(moodLook = MoodLook(themeId = MoodTheme.DOT.id))))
    }

    @Test
    fun export_is_always_new() {
        assertFalse(FeatureIntro.EXPORT.isKnown(AppSettings(moodLook = MoodLook(themeId = MoodTheme.DOT.id))))
        assertFalse(FeatureIntro.BADGES.isKnown(AppSettings(moodLook = MoodLook(themeId = MoodTheme.DOT.id))))
        assertFalse(FeatureIntro.WIDGETS.isKnown(AppSettings(moodLook = MoodLook(themeId = MoodTheme.DOT.id))))
    }
}
