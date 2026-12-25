package org.sjhstudio.diary.core.data.streak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.datastore.SettingsStore
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.ReminderText
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.StreakReminderCopy
import org.sjhstudio.diary.core.platform.NotificationPermission
import org.sjhstudio.diary.core.testing.FakeStreakReminderPreferences
import org.sjhstudio.diary.core.testing.FakeStreakRepository
import org.sjhstudio.diary.core.testing.RecordingStreakReminderScheduler
import org.sjhstudio.diary.core.testing.TestClock
import org.sjhstudio.diary.core.testing.UnreadableDataStore

// 연속 알림 예약과 울릴 때 확인, 저장 뒤 권한 묻기(스펙 016 FR-008)
class StreakReminderRepositoryTest {
    private val seoul = TimeZone.of("Asia/Seoul")
    private val today = LocalDate(2026, 12, 5)
    private val preferences = FakeStreakReminderPreferences()
    private val streaks = FakeStreakRepository(hour = 22)
    private val scheduler = RecordingStreakReminderScheduler()
    private var granted = false
    private var ready = true

    // 서울 2026-12-05 12:00
    private val repository = repository(preferences)

    private fun repository(preferences: StreakReminderPreferences) = StreakReminderRepository(
        preferences = preferences,
        streaks = streaks,
        scheduler = scheduler,
        permission = object : NotificationPermission {
            override suspend fun isGranted() = granted
        },
        text = { ReminderText("${it.days}", it.body.toString()) },
        dataReady = { ready },
        clock = TestClock(Instant.parse("2026-12-05T03:00:00Z"))
    ) { seoul }

    private fun streak(current: Int, writtenToday: Boolean) =
        Streak(current, writtenToday, start = today, longest = current, daysWritten = current, brokenBefore = false)

    @Test
    fun yesterday_written_today_not_schedules_today_at_hour() = runTest {
        streaks.streak.value = streak(current = 2, writtenToday = false)
        repository.refresh()
        val copy = StreakReminderCopy.of(2)
        assertEquals(Instant.parse("2026-12-05T13:00:00Z") to ReminderText("3", copy.body.toString()), scheduler.last)
    }

    /** 설정을 읽지 못한 것을 켜진 것으로 보면 꺼 둔 알림이 옴 */
    @Test
    fun unreadable_settings_leave_the_schedule_alone() = runTest {
        streaks.streak.value = streak(current = 2, writtenToday = false)
        val unreadable = repository(DefaultStreakReminderPreferences(SettingsStore(UnreadableDataStore)))

        unreadable.refresh()

        assertEquals(emptyList(), scheduler.calls)
        assertNull(unreadable.due())
        assertFalse(unreadable.shouldAskNotificationAfterSave())
    }

    /** 어제 힘든 기분이면 걸어 둘 때도, 울릴 때도 차분한 문구 */
    @Test
    fun hard_last_day_uses_the_gentle_body() = runTest {
        streaks.hardDay = true
        streaks.streak.value = streak(current = 3, writtenToday = false)
        repository.refresh()
        val gentle = StreakReminderCopy.of(3, hardDay = true).body.toString()
        assertEquals(gentle, scheduler.last?.second?.body)
        assertEquals(gentle, repository.due()?.body)
    }

    /** 오늘 저장하면 오늘 것을 바꿔 내일 하나만 */
    @Test
    fun saving_today_moves_it_to_tomorrow() = runTest {
        streaks.streak.value = streak(current = 2, writtenToday = false)
        repository.refresh()
        streaks.streak.value = streak(current = 3, writtenToday = true)
        repository.refresh()
        assertEquals(Instant.parse("2026-12-06T13:00:00Z"), scheduler.last?.first)
        assertEquals("4", scheduler.last?.second?.title)
    }

    @Test
    fun no_streak_cancels() = runTest {
        repository.refresh()
        assertEquals(listOf<Any?>(null), scheduler.calls)
    }

    @Test
    fun turned_off_cancels_and_stays_silent() = runTest {
        streaks.streak.value = streak(current = 4, writtenToday = false)
        repository.setEnabled(false)
        assertEquals(listOf<Any?>(null), scheduler.calls)
        assertNull(repository.due())
    }

    /** Android가 울릴 때 오늘 일기를 다시 봄 */
    @Test
    fun due_checks_today_again() = runTest {
        streaks.streak.value = streak(current = 4, writtenToday = false)
        assertEquals("5", repository.due()?.title)
        streaks.streak.value = streak(current = 5, writtenToday = true)
        assertNull(repository.due())
        streaks.streak.value = Streak.NONE
        assertNull(repository.due())
    }

    /** 연속을 잠시 읽지 못하면 맞춰 둔 알림을 지우지 않고, 울릴 때는 울리지 않음 */
    @Test
    fun unreadable_streak_keeps_the_reminder_and_stays_silent() = runTest {
        streaks.streak.value = streak(current = 4, writtenToday = false)
        repository.refresh()
        val scheduled = scheduler.calls.size
        streaks.streak.value = null
        repository.refresh()
        assertEquals(scheduled, scheduler.calls.size)
        assertNull(repository.due())
    }

    /** 기록 이전 전에는 일기 DB를 열지 않아 아무것도 하지 않음 */
    @Test
    fun before_migration_touches_nothing() = runTest {
        ready = false
        streaks.streak.value = streak(current = 4, writtenToday = false)
        repository.refresh()
        assertTrue(scheduler.calls.isEmpty())
        assertNull(repository.due())
    }

    @Test
    fun asks_permission_after_save_once() = runTest {
        assertTrue(repository.shouldAskNotificationAfterSave())
        repository.markNotificationAsked()
        assertFalse(repository.shouldAskNotificationAfterSave())
    }

    @Test
    fun does_not_ask_when_granted_or_off() = runTest {
        granted = true
        assertFalse(repository.shouldAskNotificationAfterSave())
        granted = false
        preferences.setEnabled(false)
        assertFalse(repository.shouldAskNotificationAfterSave())
    }

    @Test
    fun default_setting_is_on() {
        assertTrue(AppSettings().streakReminderEnabled)
    }
}
