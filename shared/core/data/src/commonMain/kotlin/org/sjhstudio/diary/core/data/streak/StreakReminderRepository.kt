package org.sjhstudio.diary.core.data.streak

import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.model.ReminderText
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.StreakReminderCopy
import org.sjhstudio.diary.core.model.dueStreakReminder
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.streakReminderPlan
import org.sjhstudio.diary.core.platform.NotificationPermission
import org.sjhstudio.diary.core.platform.StreakReminderScheduler

/**
 * 연속 알림(스펙 016 FR-008)
 * 어제 썼고 오늘 아직일 때만 평소 쓰는 시각+1시간에 한 번. 쓰기 알림과 따로, 기본 켬
 * 저장한 뒤, 앱을 열 때, 부팅·시간대 바뀜에 [refresh]
 * 문구는 숫자만 담고 일기 내용은 넣지 않음(헌법 II)
 */
class StreakReminderRepository(
    private val preferences: StreakReminderPreferences,
    private val streaks: StreakRepository,
    private val scheduler: StreakReminderScheduler,
    private val permission: NotificationPermission,
    /** 문구를 기기 언어로. 숫자는 지역 형식 */
    private val text: suspend (StreakReminderCopy) -> ReminderText,
    /** 일기 DB를 열어도 되는지. 기록 이전 전에는 손대지 않음 */
    private val dataReady: suspend () -> Boolean = { true },
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = TimeZone::currentSystemDefault
) {
    val enabled: Flow<Boolean> = preferences.enabled

    /** 켜고 끈 뒤 바로 다시 맞춤 */
    suspend fun setEnabled(enabled: Boolean) {
        preferences.setEnabled(enabled)
        refresh()
    }

    /** 오늘 썼으면 오늘 것을 지우고 내일 하나, 오늘 아직이면 오늘 하나, 연속이 없거나 꺼져 있으면 없음 */
    suspend fun refresh() {
        if (!dataReady()) return
        // 설정이나 연속을 읽지 못하면 맞춰 둔 알림을 그대로 둠
        when (isOn()) {
            true -> streaks.streak.first()?.let { schedule(it) }
            false -> scheduler.cancel()
            null -> Unit
        }
    }

    private suspend fun schedule(streak: Streak) {
        val plan = streakReminderPlan(streak, streaks.reminderHour(), clock.now(), timeZone(), streaks.lastDayHard())
        if (plan == null) scheduler.cancel() else scheduler.schedule(plan.at, text(plan.copy))
    }

    /**
     * 지금 울린 알림의 문구(Android 수신기). 오늘 일기를 다시 봄
     * 꺼져 있거나 오늘 이미 썼거나 연속이 끊겼으면 null
     */
    suspend fun due(): ReminderText? {
        // 설정이나 연속을 읽지 못하면 울리지 않음
        if (isOn() != true || !dataReady()) return null
        return streaks.streak.first()?.let { dueStreakReminder(it, streaks.lastDayHard()) }?.let { text(it) }
    }

    /** 저장 뒤 알림 권한을 물을지. 연속 알림이 켜져 있고, 허용 전이고, 앞서 묻지 않았을 때 한 번 */
    suspend fun shouldAskNotificationAfterSave(): Boolean = isOn() == true &&
        !streaks.wasNotificationAsked() &&
        !permission.isGranted()

    suspend fun markNotificationAsked() = streaks.markNotificationAsked()

    /** 설정을 읽지 못하면 null */
    private suspend fun isOn(): Boolean? = orElseOnFailure(null) { preferences.enabled.first() }
}
