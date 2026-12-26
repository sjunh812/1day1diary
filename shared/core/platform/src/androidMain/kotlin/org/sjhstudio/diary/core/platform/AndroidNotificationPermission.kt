package org.sjhstudio.diary.core.platform

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 알림 허용 여부. 안드로이드 13부터는 알림 권한, 그 아래는 앱 알림 켜짐을 같이 봄
 * 시스템이 둘을 `areNotificationsEnabled` 하나로 알려 줌
 */
class AndroidNotificationPermission(private val context: Context) : NotificationPermission {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override suspend fun isGranted(): Boolean = withContext(Dispatchers.IO) { manager?.areNotificationsEnabled() == true }

    override suspend fun channels(): NotificationChannels = withContext(Dispatchers.IO) {
        if (manager?.areNotificationsEnabled() != true) return@withContext NotificationChannels(false)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext NotificationChannels(true)
        // 첫 알림 전에는 채널이 아직 없으므로 차단된 채널만 제외
        val blocked = manager.notificationChannels.filter { it.importance == NotificationManager.IMPORTANCE_NONE }.map { it.id }
        NotificationChannels(true, WRITING !in blocked, STREAK !in blocked, BACKUP !in blocked)
    }

    companion object {
        const val WRITING = "alarm_id"
        const val STREAK = "streak_reminder"
        internal const val BACKUP = "backup"
    }
}
