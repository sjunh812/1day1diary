package org.sjhstudio.diary.core.backup

import kotlin.time.Duration
import org.sjhstudio.diary.core.model.ConnectFrom
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.ConnectResult
import org.sjhstudio.diary.core.platform.Telemetry

/**
 * 백업과 복원의 결과를 사용 통계로 보냄(contracts/backup-flow.md "사용 통계 고정 표 더하기")
 * 개수와 시간은 구간으로, 실패는 종류만
 */
class BackupTelemetry(private val telemetry: Telemetry) : BackupEvents {
    override fun connected(from: ConnectFrom, result: ConnectResult) {
        val ended =
            when (result) {
                is ConnectResult.Connected -> "ok"
                ConnectResult.Cancelled -> "cancel"
                is ConnectResult.Failed -> "error"
            }
        telemetry.log(AnalyticsEvents.BACKUP_CONNECT, mapOf("result" to ended, "from" to from.id))
    }

    override fun ran(trigger: BackupTrigger, outcome: BackupOutcome, took: Duration) {
        val ended =
            when (outcome) {
                is BackupOutcome.Done ->
                    mapOf(
                        "result" to if (outcome.photosLeft + outcome.photosUnusable > 0) "partial_photos" else "ok",
                        "photos_uploaded" to AnalyticsEvents.countBucket(outcome.photosUploaded)
                    )

                is BackupOutcome.Failed -> mapOf("result" to "failed", "failure" to outcome.kind.name)

                // 올리지 않은 것은 백업한 횟수에 넣지 않음
                BackupOutcome.Busy, BackupOutcome.Unchanged, BackupOutcome.Empty -> return
            }
        telemetry.log(
            AnalyticsEvents.BACKUP_RUN,
            ended + mapOf("trigger" to trigger.id, "duration_bucket" to AnalyticsEvents.durationBucket(took))
        )
    }

    override fun restored(source: RestoreSource, mode: RestoreMode, result: RestoreResult) = telemetry.log(
        AnalyticsEvents.RESTORE_RUN,
        mapOf(
            "restore_source" to source.id,
            "mode" to mode.id,
            "result" to "ok",
            "entries" to AnalyticsEvents.countBucket(result.arrived),
            "kept_both" to AnalyticsEvents.countBucket(result.entriesKeptBoth),
            // 이어 받을 사진은 빠진 것이 아님
            "photos_missing" to AnalyticsEvents.countBucket(result.photosMissing + result.photosOnOriginal + result.photosUnrepaired)
        )
    )

    override fun restoreFailed(source: RestoreSource, mode: RestoreMode?, reason: RestoreFailure) {
        // 도는 복원이 있어 시작하지 않은 것은 실패가 아님
        if (reason == RestoreFailure.BUSY) return
        val chosen = mode?.let { mapOf("mode" to it.id) }.orEmpty()
        telemetry.log(
            AnalyticsEvents.RESTORE_RUN,
            chosen + mapOf("restore_source" to source.id, "result" to "failed", "failure" to reason.name)
        )
    }

    override fun restoreLeft(source: RestoreSource) =
        telemetry.log(AnalyticsEvents.RESTORE_RUN, mapOf("restore_source" to source.id, "result" to "cancel"))

    override fun rolledBack(done: Boolean) = telemetry.log(AnalyticsEvents.BACKUP_ROLLBACK, mapOf("result" to if (done) "ok" else "failed"))

    override fun rollbackExpired() = telemetry.log(AnalyticsEvents.BACKUP_ROLLBACK, mapOf("result" to "expired"))

    /** 예전 앱 백업은 둘 다 남긴 일기가 더한 일기에 이미 들어 있음 */
    private val RestoreResult.arrived: Int
        get() = entriesAdded + entriesUpdated + if (fromLegacy) 0 else entriesKeptBoth

    /** 표의 값은 소문자 이름 */
    private val Enum<*>.id: String
        get() = name.lowercase()
}
