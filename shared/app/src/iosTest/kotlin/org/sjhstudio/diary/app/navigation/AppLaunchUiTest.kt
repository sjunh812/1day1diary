package org.sjhstudio.diary.app.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetLink
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetEntries

// 알림을 눌러 들어온 길
// 앱 틀은 잠금과 이전 관문을 지난 뒤에만 그려져 요청은 그때까지 기다림
@OptIn(ExperimentalTestApi::class)
class AppLaunchUiTest {
    private fun navigation(vararg keys: NavKey) = TabNavigation(
        selected = mutableStateOf(HomeKey),
        stacks = TABS.associateWith { tab -> if (tab == HomeKey) mutableListOf(HomeKey, *keys) else mutableListOf<NavKey>(tab) }
    )

    @Test
    fun a_request_made_before_the_app_is_drawn_opens_write_once_it_is() = runComposeUiTest {
        val launch = AppLaunch()
        val nav = navigation()
        launch.requestWrite()

        setContent { OpenRequestedScreens(launch, FakeWidgetEntries(), nav) }
        waitForIdle()

        assertWriting(nav, entryId = null)
        assertNull(launch.request.value)
    }

    @Test
    fun a_request_made_while_the_app_is_open_opens_write() = runComposeUiTest {
        val launch = AppLaunch()
        val nav = navigation()
        setContent { OpenRequestedScreens(launch, FakeWidgetEntries(), nav) }
        waitForIdle()

        launch.requestWrite()
        waitForIdle()

        assertWriting(nav, entryId = null)
    }

    /** 잠금을 풀고 앱 틀이 다시 그려져도 쓰기가 또 열리지 않음 */
    @Test
    fun one_request_opens_write_only_once() = runComposeUiTest {
        val launch = AppLaunch()
        val nav = navigation()
        launch.requestWrite()
        setContent { OpenRequestedScreens(launch, FakeWidgetEntries(), nav) }
        waitForIdle()
        nav.back()

        waitForIdle()

        assertEquals(HomeKey, nav.top)
    }

    /** 수정하던 글 위에 새 글이 열리면 어느 글을 쓰는지 헷갈림 */
    @Test
    fun writing_stays_as_it_is() = runComposeUiTest {
        val launch = AppLaunch()
        val nav = navigation(WriteKey(entryId = "a"))
        launch.requestWrite()

        setContent { OpenRequestedScreens(launch, FakeWidgetEntries(), nav) }
        waitForIdle()

        assertWriting(nav, entryId = "a")
        assertNull(launch.request.value)
    }

    @Test
    fun a_mood_on_the_widget_opens_write_with_that_mood() = opened(WidgetTarget.Today(Mood.COOL)) { nav ->
        val key = assertIs<WriteKey>(nav.top)
        assertEquals(Mood.COOL.id to Today().read().toString(), key.mood to key.moodDay)
    }

    /** 다른 기기에서 복원했거나 위젯이 늦게 그려져 오늘 일기가 이미 있음 */
    @Test
    fun a_mood_opens_todays_entry_when_there_is_one() = opened(WidgetTarget.Today(Mood.COOL), FakeWidgetEntries(today = "a")) { nav ->
        assertEquals("a", assertIs<EntryDetailKey>(nav.top).entryId)
    }

    @Test
    fun an_entry_on_the_widget_opens_it() = opened(WidgetTarget.Entry("a"), FakeWidgetEntries(left = setOf("a"))) { nav ->
        assertEquals("a", assertIs<EntryDetailKey>(nav.top).entryId)
    }

    /** 설정 목록 옆에 일기가 붙지 않음. 보던 설정은 그 탭에 남음 */
    @Test
    fun an_entry_opens_in_the_home_tab() {
        val nav = navigation().apply {
            selectTab(SettingsKey)
            push(WidgetSettingsKey)
        }
        opened(WidgetTarget.Entry("a"), FakeWidgetEntries(left = setOf("a")), nav) {
            assertEquals(listOf<NavKey>(HomeKey, EntryDetailKey("a")), it.current)
            assertEquals(listOf<NavKey>(SettingsKey, WidgetSettingsKey), it.stacks.getValue(SettingsKey))
        }
    }

    /** 사진을 크게 보다가 위젯으로 같은 일기를 엶. 뒤로 가면 사진이 아니라 홈 */
    @Test
    fun the_same_entry_opened_again_takes_its_photo_away() {
        val nav = navigation(EntryDetailKey("a"), PhotoViewerKey("a", 0))
        opened(WidgetTarget.Entry("a"), FakeWidgetEntries(left = setOf("a")), nav) {
            assertEquals(listOf<NavKey>(HomeKey, EntryDetailKey("a")), it.current)
        }
    }

    /** 위젯이 그려진 뒤 지운 일기 */
    @Test
    fun a_deleted_entry_opens_home() = opened(WidgetTarget.Entry("a")) { nav -> assertEquals(HomeKey, nav.top) }

    @Test
    fun a_locked_memory_is_found_after_unlocking() = opened(WidgetTarget.Memory, FakeWidgetEntries(memory = "b")) { nav ->
        assertEquals("b", assertIs<EntryDetailKey>(nav.top).entryId)
    }

    @Test
    fun the_month_opens_the_calendar() = opened(WidgetTarget.ThisMonth) { nav -> assertEquals(CalendarKey, nav.top) }

    /** 쓰던 글의 기분을 위젯이 바꾸면 안 됨 */
    @Test
    fun a_mood_does_not_touch_what_is_being_written() =
        opened(WidgetTarget.Today(Mood.COOL), nav = navigation(WriteKey(entryId = "a"))) { nav ->
            assertWriting(nav, entryId = "a")
            assertNull(assertIs<WriteKey>(nav.top).mood)
        }

    /** 위젯이 오늘 일기를 찾는 사이 홈에서 수정을 엶. 그 화면을 걷지 않음 */
    @Test
    fun writing_opened_while_looking_for_the_entry_stays() {
        val nav = navigation()
        val entries = FakeWidgetEntries(today = "a", whileLooking = { nav.push(WriteKey(entryId = "b")) })
        opened(WidgetTarget.Today(), entries, nav) { assertWriting(it, entryId = "b") }
    }

    /** 떠나는 화면의 시트를 닫을 차례를 알림. 앱만 여는 요청에는 보던 시트를 그대로 둠 */
    @Test
    fun leaving_is_told_before_the_new_screen_opens() = runComposeUiTest {
        val launch = AppLaunch()
        val nav = navigation()
        val left = mutableListOf<NavKey?>()
        setContent { OpenRequestedScreens(launch, FakeWidgetEntries(), nav, onLeave = { left += nav.top }) }

        launch.requestWidget(WidgetLink(WidgetKind.TODAY, WidgetSize.MEDIUM, WidgetTarget.App).toUri())
        waitForIdle()
        assertTrue(left.isEmpty())
        launch.requestWrite()
        waitForIdle()

        assertEquals(listOf<NavKey?>(HomeKey), left)
        assertWriting(nav, entryId = null)
    }

    @Test
    fun other_addresses_are_not_ours() {
        val launch = AppLaunch()

        assertFalse(launch.requestWidget("https://example.com"))
        assertNull(launch.request.value)
    }

    private fun opened(
        target: WidgetTarget,
        entries: WidgetEntries = FakeWidgetEntries(),
        nav: TabNavigation = navigation(),
        check: (TabNavigation) -> Unit
    ) = runComposeUiTest {
        val launch = AppLaunch()
        assertTrue(launch.requestWidget(WidgetLink(WidgetKind.TODAY, WidgetSize.MEDIUM, target).toUri()))
        setContent { OpenRequestedScreens(launch, entries, nav) }
        waitForIdle()

        check(nav)
        assertNull(launch.request.value)
    }

    /** 열린 쓰기가 [entryId] 일기(새 일기면 null)를 가리키는지 */
    private fun assertWriting(nav: TabNavigation, entryId: String?) {
        val key = assertIs<WriteKey>(nav.top)
        assertEquals(null to entryId, key.date to key.entryId)
    }
}
