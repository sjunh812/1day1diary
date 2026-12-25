package org.sjhstudio.diary.feature.settings

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.reminder.NotificationAllowance
import org.sjhstudio.diary.core.data.reminder.ReminderRepository
import org.sjhstudio.diary.core.data.streak.StreakReminderRepository
import org.sjhstudio.diary.core.model.ReminderText
import org.sjhstudio.diary.core.platform.NotificationChannels
import org.sjhstudio.diary.core.platform.NotificationPermission
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.FakeStreakReminderPreferences
import org.sjhstudio.diary.core.testing.FakeStreakRepository
import org.sjhstudio.diary.core.testing.RecordingReminderScheduler
import org.sjhstudio.diary.core.testing.RecordingStreakReminderScheduler
import org.sjhstudio.diary.core.testing.TestTelemetry

// 알림: 쓰기 알림 켜고 끄기·시각, 연속 알림 켜고 끄기, 알림 허용 안내
@OptIn(ExperimentalCoroutinesApi::class)
class ReminderSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val scheduler = RecordingReminderScheduler()
    private val streakScheduler = RecordingStreakReminderScheduler()
    private val streaks = FakeStreakRepository(hour = 21)
    private val streakPreferences = FakeStreakReminderPreferences()
    private var granted = false
    private var channels: NotificationChannels? = null
    private val permission = object : NotificationPermission {
        override suspend fun isGranted() = granted

        override suspend fun channels() = channels ?: NotificationChannels(granted)
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(settings: SettingsRepository = this.settings) = ReminderSettingsViewModel(
        settings,
        ReminderRepository(settings, scheduler),
        StreakReminderRepository(streakPreferences, streaks, streakScheduler, permission, text = { ReminderText("", "") }),
        streaks,
        NotificationAllowance(permission),
        telemetry = TestTelemetry
    )

    @Test
    fun turning_on_and_off_saves_and_reschedules() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.setEnabled(true)
        advanceUntilIdle()
        assertTrue(settings.settings.first().reminderEnabled)
        assertEquals(1, scheduler.calls.size)

        vm.setEnabled(false)
        advanceUntilIdle()
        assertFalse(settings.settings.first().reminderEnabled)
        assertEquals(1, scheduler.canceled)
    }

    @Test
    fun saving_a_time_keeps_it_on_and_reschedules() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.setTime(7 * 60 + 5)
        advanceUntilIdle()
        assertEquals(7 * 60 + 5, vm.state.value.minuteOfDay)
        assertTrue(vm.state.value.enabled)
        assertEquals(1, scheduler.calls.size)
    }

    /** 읽기 전에는 스위치를 그리지 않음. 꺼 둔 연속 알림이 켜진 채로 먼저 보이지 않게 */
    @Test
    fun switches_wait_for_saved_settings() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.state.value.loaded)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        assertTrue(vm.state.value.loaded)
    }

    /** 읽지 못한 설정을 기본값으로 그리면 켜 둔 알림이 꺼진 것으로 보임. 다시 읽히면 그때 그림 */
    @Test
    fun unreadable_settings_are_read_again_before_showing_the_switches() = runTest(dispatcher) {
        var readable = false
        val saved = settings.savedSettings
        val vm = viewModel(
            object : SettingsRepository by settings {
                override val savedSettings = saved.onStart { if (!readable) error("읽기 실패") }
            }
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        assertFalse(vm.state.value.loaded)

        readable = true
        advanceUntilIdle()

        assertTrue(vm.state.value.loaded)
    }

    /** 연속 알림은 기본 켬이고 끄면 예약을 지움 */
    @Test
    fun streak_reminder_is_on_by_default_and_turns_off() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        assertTrue(vm.state.value.streakEnabled)
        assertEquals(21, vm.state.value.streakHour)

        vm.setStreakEnabled(false)
        advanceUntilIdle()
        assertFalse(streakPreferences.enabled.value)
        assertFalse(vm.state.value.streakEnabled)
        assertEquals(listOf<Any?>(null), streakScheduler.calls)
    }

    /** 쓰기 알림을 꺼도 연속 알림이 켜져 있으면 허용 안내를 보임 */
    @Test
    fun permission_notice_shows_for_streak_reminder_alone() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.refreshPermission()
        advanceUntilIdle()
        assertFalse(vm.state.value.enabled)
        assertEquals(BlockedReminder.ALL, vm.state.value.blocked)

        vm.setStreakEnabled(false)
        advanceUntilIdle()
        assertNull(vm.state.value.blocked)
    }

    /** 허용 여부를 읽기 전에는 안내를 보이지 않고, 켜 두었는데 허용되지 않았을 때만 보임 */
    @Test
    fun permission_notice_shows_only_when_on_and_not_allowed() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.setEnabled(true)
        advanceUntilIdle()
        assertNull(vm.state.value.allowed)
        assertNull(vm.state.value.blocked)

        vm.refreshPermission()
        advanceUntilIdle()
        assertEquals(BlockedReminder.ALL, vm.state.value.blocked)

        granted = true
        vm.refreshPermission()
        advanceUntilIdle()
        assertNull(vm.state.value.blocked)
    }

    @Test
    fun only_blocked_channels_used_by_the_reminder_show_a_notice() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        channels = NotificationChannels(app = true, writing = false, backup = false)
        vm.refreshPermission()
        advanceUntilIdle()
        assertNull(vm.state.value.blocked)

        vm.setEnabled(true)
        advanceUntilIdle()
        assertEquals(BlockedReminder.WRITING, vm.state.value.blocked)

        channels = NotificationChannels(app = true, streak = false)
        vm.refreshPermission()
        advanceUntilIdle()
        assertEquals(BlockedReminder.STREAK, vm.state.value.blocked)

        channels = NotificationChannels(app = true, writing = false, streak = false)
        vm.refreshPermission()
        advanceUntilIdle()
        assertEquals(BlockedReminder.ALL, vm.state.value.blocked)

        vm.setStreakEnabled(false)
        vm.setEnabled(false)
        advanceUntilIdle()
        assertNull(vm.state.value.blocked)
    }
}
