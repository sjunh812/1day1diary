package org.sjhstudio.diary.core.backup

import kotlin.time.Duration
import kotlin.time.measureTimedValue
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.ConnectFrom
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY
import org.sjhstudio.diary.core.model.RESTORE_FROM_FILE
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.platform.ConnectResult

/** 백업을 시작한 계기 */
enum class BackupTrigger {
    /** 지금 백업을 누르거나 처음 연결함 */
    MANUAL,

    /** 시스템이 때를 골라 깨움 */
    AUTO,

    /** 앱을 열었을 때 때가 지나 있음 */
    APP_OPEN
}

/** 복원한 백업이 있던 곳 */
enum class RestoreSource {
    DRIVE,
    FILE,

    /** 1.7.x가 드라이브에 올린 백업 */
    LEGACY_DRIVE
    ;

    companion object {
        fun of(entry: BackupEntry): RestoreSource = when {
            entry.snapshotName == RESTORE_FROM_FILE -> FILE
            entry.platform == PLATFORM_LEGACY -> LEGACY_DRIVE
            else -> DRIVE
        }
    }
}

enum class RestoreMode { MERGE, REPLACE }

/** 백업과 복원이 끝난 자리에서 한 번씩 부름. 일기 내용, 파일 이름, 계정은 넘기지 않음 */
interface BackupEvents {
    fun connected(from: ConnectFrom, result: ConnectResult) = Unit

    /** 올릴 것이 없거나 다른 일과 겹쳐 시작하지 않은 것도 옴 */
    fun ran(trigger: BackupTrigger, outcome: BackupOutcome, took: Duration) = Unit

    fun restored(source: RestoreSource, mode: RestoreMode, result: RestoreResult) = Unit

    /** [mode]는 합치기나 바꾸기를 고르기 전에 실패했으면 null */
    fun restoreFailed(source: RestoreSource, mode: RestoreMode?, reason: RestoreFailure) = Unit

    /** 미리보기까지 보고 복원하지 않음 */
    fun restoreLeft(source: RestoreSource) = Unit

    fun rolledBack(done: Boolean) = Unit

    /** 되돌리지 않은 채 7일이 지나 사본을 지움 */
    fun rollbackExpired() = Unit
}

/** 걸린 시간을 재어 백업의 끝을 알림. 시스템이 도중에 멈추면 알리지 않음 */
internal suspend fun BackupEvents.reporting(trigger: BackupTrigger, work: suspend () -> BackupOutcome): BackupOutcome {
    val (outcome, took) = measureTimedValue { work() }
    ran(trigger, outcome, took)
    return outcome
}

/** 복원 방법을 고르기 전에 백업을 확인하다 실패한 것만 알림 */
internal fun BackupEvents.checked(source: RestoreSource, result: RestorePreparation) {
    if (result is RestorePreparation.Failed) restoreFailed(source, null, result.reason)
}
