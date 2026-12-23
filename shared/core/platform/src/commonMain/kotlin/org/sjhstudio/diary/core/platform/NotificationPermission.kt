package org.sjhstudio.diary.core.platform

/**
 * 기기 설정에서 이 앱의 알림이 허용됐는지(매일 알림)
 * 허용을 묻는 시스템 창은 화면이 띄우고, 여기서는 지금 상태만 읽음
 */
interface NotificationPermission {
    suspend fun isGranted(): Boolean

    suspend fun channels(): NotificationChannels = NotificationChannels(isGranted())
}

/** 기기에서 따로 차단할 수 있는 알림 */
data class NotificationChannels(val app: Boolean, val writing: Boolean = app, val streak: Boolean = app, val backup: Boolean = app) {
    fun reminders(writingOn: Boolean, streakOn: Boolean): Boolean = app && (!writingOn || writing) && (!streakOn || streak)
}
