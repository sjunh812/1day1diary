package org.sjhstudio.diary.feature.write

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.data.autofill.AutoFillUpdate
import org.sjhstudio.diary.core.model.Draft
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.testing.FakeDraftRepository
import org.sjhstudio.diary.core.testing.TestClock

/** 위젯에서 고른 기분을 담고 연 쓰기 화면 */
@OptIn(ExperimentalCoroutinesApi::class)
class WriteWidgetMoodTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = TestClock(Instant.parse("2026-11-01T12:00:00Z"))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val today get() = currentDate(clock, TimeZone.UTC)

    private fun vm(repository: FakeDraftRepository) =
        testWriteViewModel(WriteTarget.New(mood = Mood.GOOD, moodDay = today), repository, clock, TimeZone.UTC)

    /** 쓰기를 열어 둔 채 위젯에서 [times]번째로 누름 */
    private fun WriteViewModel.press(mood: Mood, times: Int = 1) =
        widgetMood.pressed(WriteTarget.New(mood = mood, moodDay = today, moodPresses = times))

    private val sadDraft =
        Draft(DraftKey.New(), LocalDate(2026, 11, 1), LocalTime(9, 0), "<p>쓰던 글</p>", Mood.SAD, null, null, false, false, clock.now())

    private fun TestScope.events(vm: WriteViewModel): MutableList<WriteEvent> {
        val out = mutableListOf<WriteEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(out) }
        return out
    }

    @Test
    fun a_mood_from_the_widget_can_be_saved_as_is() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()

        assertEquals(Mood.GOOD, vm.state.value.mood)
        assertTrue(vm.state.value.canSave)
        vm.save()
        advanceUntilIdle()

        assertEquals(1, repository.committed.size)
    }

    /** 위젯에서 잘못 눌렀다 돌아가면 쓰던 글이 생기지 않음 */
    @Test
    fun going_back_with_only_the_widget_mood_leaves_nothing() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()

        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), events)
        assertNull(repository.latestNew())
    }

    @Test
    fun a_mood_chosen_over_the_widget_mood_is_kept() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()

        vm.fields.selectMood(Mood.SAD)
        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
        assertEquals(Mood.SAD, repository.latestNew()?.mood)
    }

    @Test
    fun text_written_with_the_widget_mood_is_kept() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        val editor = FakeEditor(vm)
        advanceUntilIdle()

        editor.type("<p>오늘 글</p>")
        vm.close()
        advanceUntilIdle()

        assertEquals(Mood.GOOD, repository.latestNew()?.mood)
        assertEquals("<p>오늘 글</p>", repository.latestNew()?.bodyHtml)
    }

    /** 쓰던 글이 있으면 위젯에서 고른 기분이 덮지 않음 */
    @Test
    fun the_widget_mood_does_not_replace_the_mood_of_a_draft() = runTest(dispatcher) {
        val repository = FakeDraftRepository(listOf(sadDraft))
        val vm = vm(repository)
        advanceUntilIdle()
        assertEquals("쓰던 글", vm.state.value.resume?.preview)

        vm.opening.continueDraft()
        advanceUntilIdle()

        assertEquals(Mood.SAD, vm.state.value.mood)
    }

    /** 빈 쓰기 화면을 열어 둔 채 위젯에서 기분을 누름 */
    @Test
    fun a_mood_pressed_later_goes_into_an_untouched_entry() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()

        vm.press(Mood.GOOD)
        advanceUntilIdle()
        assertEquals(Mood.GOOD, vm.state.value.mood)
        assertTrue(vm.state.value.canSave)

        vm.press(Mood.SAD, 2)
        advanceUntilIdle()
        assertEquals(Mood.SAD, vm.state.value.mood)

        vm.close()
        advanceUntilIdle()
        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), events)
    }

    @Test
    fun a_mood_pressed_later_does_not_change_what_was_written() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val written = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC)
        val editor = FakeEditor(written)
        val chosen = testWriteViewModel(WriteTarget.New(), FakeDraftRepository(), clock, TimeZone.UTC)
        val pastDay = testWriteViewModel(WriteTarget.New(date = LocalDate(2026, 10, 30)), FakeDraftRepository(), clock, TimeZone.UTC)
        advanceUntilIdle()

        editor.type("<p>오늘 글</p>")
        chosen.fields.selectMood(Mood.SAD)
        listOf(written, chosen, pastDay).forEach { it.press(Mood.GOOD) }
        advanceUntilIdle()

        assertNull(written.state.value.mood)
        assertEquals(Mood.SAD, chosen.state.value.mood)
        assertNull(pastDay.state.value.mood)
    }

    /** "쓰던 일기가 있어요"가 떠 있을 때 누른 기분은 새로 쓸 때 담김 */
    @Test
    fun a_mood_pressed_while_the_draft_is_offered_waits_for_a_fresh_start() = runTest(dispatcher) {
        val vm = testWriteViewModel(WriteTarget.New(), FakeDraftRepository(listOf(sadDraft)), clock, TimeZone.UTC)
        advanceUntilIdle()

        vm.press(Mood.GOOD)
        advanceUntilIdle()
        assertNull(vm.state.value.mood)

        vm.opening.startFresh()
        advanceUntilIdle()
        assertEquals(Mood.GOOD, vm.state.value.mood)
    }

    /** 날씨 자동 입력이 임시 저장을 불러도 위젯 기분뿐이면 저장본이 생기지 않음 */
    @Test
    fun filled_weather_does_not_turn_the_widget_mood_into_a_draft() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()

        vm.fields.fillAuto(AutoFillUpdate.WeatherFound(Weather.entries.first()))
        advanceUntilIdle()
        assertNull(repository.latestNew())

        vm.press(Mood.SAD)
        advanceUntilIdle()
        assertEquals(Mood.SAD, vm.state.value.mood)
    }

    /** 기분만 누른 채 앱이 종료되고 다음 날 그 화면이 이어짐 */
    @Test
    fun yesterdays_mood_is_not_put_in_todays_entry() = runTest(dispatcher) {
        val pressed = WriteTarget.New(mood = Mood.GOOD, moodDay = today)
        clock.setWallClock(Instant.parse("2026-11-02T08:30:00Z"))
        val vm = testWriteViewModel(pressed, FakeDraftRepository(), clock, TimeZone.UTC)
        advanceUntilIdle()

        assertEquals(LocalDate(2026, 11, 2), vm.state.value.date)
        assertNull(vm.state.value.mood)
    }

    @Test
    fun an_untouched_entry_left_open_overnight_starts_again_today() = runTest(dispatcher) {
        val vm = vm(FakeDraftRepository())
        advanceUntilIdle()
        assertEquals(LocalDate(2026, 11, 1), vm.state.value.date)

        clock.setWallClock(Instant.parse("2026-11-02T08:30:00Z"))
        vm.press(Mood.GOOD)
        advanceUntilIdle()

        assertEquals(LocalDate(2026, 11, 2), vm.state.value.date)
        assertEquals(LocalTime(8, 30), vm.state.value.time)
        assertEquals(Mood.GOOD, vm.state.value.mood)
    }

    @Test
    fun what_was_written_overnight_keeps_its_day() = runTest(dispatcher) {
        val vm = vm(FakeDraftRepository())
        val editor = FakeEditor(vm)
        advanceUntilIdle()
        editor.type("<p>어제 글</p>")

        clock.setWallClock(Instant.parse("2026-11-02T08:30:00Z"))
        vm.press(Mood.SAD)
        advanceUntilIdle()

        assertEquals(LocalDate(2026, 11, 1), vm.state.value.date)
        assertEquals(Mood.GOOD, vm.state.value.mood)
    }

    /** 달력에서 지난날을 골라 열었을 때 누른 오늘 기분은 그날 글에 담기지 않음 */
    @Test
    fun a_mood_pressed_before_starting_a_past_day_is_not_put_in_it() = runTest(dispatcher) {
        val past = LocalDate(2026, 10, 30)
        val vm = testWriteViewModel(WriteTarget.New(date = past), FakeDraftRepository(listOf(sadDraft)), clock, TimeZone.UTC)
        advanceUntilIdle()

        vm.press(Mood.GOOD)
        vm.opening.startFresh()
        advanceUntilIdle()

        assertEquals(past, vm.state.value.date)
        assertNull(vm.state.value.mood)
    }

    @Test
    fun a_mood_the_user_took_out_is_not_put_back_by_drawing_again() = runTest(dispatcher) {
        val vm = vm(FakeDraftRepository())
        advanceUntilIdle()
        vm.fields.selectMood(Mood.GOOD)
        assertNull(vm.state.value.mood)

        vm.press(Mood.GOOD, times = 0)
        advanceUntilIdle()
        assertNull(vm.state.value.mood)

        vm.press(Mood.GOOD, times = 1)
        advanceUntilIdle()
        assertEquals(Mood.GOOD, vm.state.value.mood)
    }

    /** 다른 기분을 골랐다 되돌린 것도 사용자가 고른 기분 */
    @Test
    fun choosing_the_same_mood_by_hand_is_kept() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()

        vm.fields.selectMood(Mood.SAD)
        vm.fields.selectMood(Mood.GOOD)
        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
        assertEquals(Mood.GOOD, repository.latestNew()?.mood)
    }
}
