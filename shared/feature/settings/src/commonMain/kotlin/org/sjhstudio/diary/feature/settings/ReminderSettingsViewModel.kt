package org.sjhstudio.diary.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.diary.rejoining
import org.sjhstudio.diary.core.data.reminder.NotificationAllowance
import org.sjhstudio.diary.core.data.reminder.ReminderRepository
import org.sjhstudio.diary.core.data.streak.StreakReminderRepository
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.NotificationChannels
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.launchWrite
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 알림 화면 상태(쓰기 알림, 연속 알림)
 * [allowed]는 아직 모르면 null
 * [streakHour]는 연속 알림이 올 시. 세기 전에는 null이라 시각 줄을 그리지 않음
 * 두 알림을 모두 꺼 두면 허용 안내를 보이지 않음
 * [loaded] 전이나 설정을 읽지 못했을 때는 스위치를 그리지 않음. 꺼 둔 알림이 켜진 것처럼 보이지 않게
 */
data class ReminderUiState(
    val enabled: Boolean = false,
    val minuteOfDay: Int = AppSettings.DEFAULT_REMINDER_MINUTE_OF_DAY,
    val streakEnabled: Boolean = true,
    val streakHour: Int? = null,
    val allowed: NotificationChannels? = null,
    val loaded: Boolean = false
) {
    /** 켜 두었지만 기기 설정에서 막혀 오지 않는 알림. 없으면 null */
    val blocked: BlockedReminder?
        get() {
            val channels = allowed ?: return null
            val writing = enabled && !channels.writing
            val streak = streakEnabled && !channels.streak
            return when {
                !writing && !streak -> null
                !channels.app || (writing && streak) -> BlockedReminder.ALL
                writing -> BlockedReminder.WRITING
                else -> BlockedReminder.STREAK
            }
        }
}

enum class BlockedReminder { ALL, WRITING, STREAK }

/**
 * 쓰기 알림 켜기·끄기와 시각, 연속 알림 켜기·끄기
 * 바꿀 때마다 다시 예약
 */
class ReminderSettingsViewModel(
    private val settings: SettingsRepository,
    private val reminder: ReminderRepository,
    private val streakReminder: StreakReminderRepository,
    streaks: StreakRepository,
    private val notifications: NotificationAllowance,
    private val telemetry: Telemetry
) : ViewModel() {
    /** 평소 쓰는 시각+1시간. 화면을 열 때 한 번 셈 */
    private val streakHour = flow<Int?> { emit(streaks.reminderHour()) }.onStart { emit(null) }

    val state: StateFlow<ReminderUiState> =
        combine(settings.savedSettings, streakReminder.enabled, streakHour, notifications.allowed) { app, streak, hour, allowed ->
            ReminderUiState(app.reminderEnabled, app.reminderMinuteOfDay, streak, hour, allowed, loaded = true)
        }
            // 설정을 읽지 못하면 잠시 뒤 스스로 다시 읽음
            .rejoining()
            .stateInSafely(viewModelScope, WhileUiSubscribed, ReminderUiState())

    /** 화면에 돌아올 때마다 기기 설정의 알림 허용을 다시 읽음 */
    fun refreshPermission() {
        viewModelScope.launchSafely { notifications.refresh() }
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launchWrite {
            settings.setReminder(enabled, state.value.minuteOfDay)
            reminder.reschedule()
        }
        // 켜고 끈 것만 보냄
        // 시각은 보내지 않음(contracts/app-shell.md 사용 통계 고정 표)
        telemetry.log(AnalyticsEvents.SETTINGS_CHANGED, mapOf("name" to "reminder", "value" to enabled.toString()))
    }

    /** 연속 알림 켜기·끄기. 사용 통계는 보내지 않음(스펙 016 분석 이벤트 범위) */
    fun setStreakEnabled(enabled: Boolean) {
        viewModelScope.launchWrite { streakReminder.setEnabled(enabled) }
    }

    fun setTime(minuteOfDay: Int) {
        viewModelScope.launchWrite {
            settings.setReminder(enabled = true, minuteOfDay = minuteOfDay)
            reminder.reschedule()
        }
    }
}
