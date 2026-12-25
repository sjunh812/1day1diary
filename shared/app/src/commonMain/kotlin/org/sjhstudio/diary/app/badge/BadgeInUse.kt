package org.sjhstudio.diary.app.badge

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.autofill.AutoFillPreferences
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.data.statusOrNull
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.model.badge.Badge

/** 지금 켜 둔 기능의 배지. 배지 저장소가 소급과 켜는 순간에 셈 */
internal fun badgesInUse(
    backup: BackupRepository,
    autoFill: AutoFillPreferences,
    lock: LockRepository,
    settings: SettingsRepository
): Flow<Set<Badge>> = combine(backup.statusOrNull, autoFill.autoFill, lock.settings, settings.settings) { status, fill, locked, app ->
    buildSet {
        if (status != null) {
            if (status.connection !is BackupConnection.NotConnected) add(Badge.DRIVE_LINKED)
            if (status.lastSuccessAt != null) add(Badge.FIRST_BACKUP)
            if (status.autoEnabled) add(Badge.AUTO_BACKUP)
        }
        if (fill.weather || fill.place) add(Badge.AUTO_FILL)
        if (app.reminderEnabled) add(Badge.REMINDER_ON)
        if (locked.enabled) add(Badge.APP_LOCK)
    }
}
