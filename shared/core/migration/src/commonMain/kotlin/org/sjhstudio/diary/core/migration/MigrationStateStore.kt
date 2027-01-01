package org.sjhstudio.diary.core.migration

import kotlin.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.model.MigratedSetting
import org.sjhstudio.diary.core.model.MigrationFailure
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.core.model.MigrationState
import org.sjhstudio.diary.core.model.MigrationStep

/**
 * `migration/state.json`, `report.json`을 임시 파일 + 이름 바꾸기로 씀
 * Room 밖 작은 파일이라 DB가 없을 때도 읽힘
 * 일기 내용, 경로, 예외 메시지는 담지 않음
 */
class MigrationStateStore(private val fileSystem: FileSystem, private val dir: Path) {
    private val statePath get() = dir / "state.json"
    private val reportPath get() = dir / "report.json"

    fun readState(): MigrationState = readStateOrNull() ?: finished() ?: MigrationState()

    /** 결과 파일은 다 옮긴 뒤에만 씀. 상태를 읽지 못해도 끝난 이전을 처음부터 다시 하지 않음 */
    private fun finished(): MigrationState? = readReport()?.let {
        MigrationState(step = if (it.outcome == MigrationOutcome.PARTIAL) MigrationStep.PARTIAL else MigrationStep.DONE)
    }

    /** 파일이 있는데 읽지 못하면 null. 시작 전과 달라 사진 사본을 지울지 정할 때 씀 */
    fun readStateOrNull(): MigrationState? = if (fileSystem.exists(statePath)) {
        read(statePath, StateJson.serializer())?.let { state ->
            MigrationStep.fromId(state.step)?.let { state.asState(it) }
        }
    } else {
        finished() ?: MigrationState()
    }

    private fun StateJson.asState(current: MigrationStep) = MigrationState(
        version = version,
        step = current,
        attempt = attempt,
        retriedVersionCode = retriedVersionCode,
        photoRecheckAt = photoRecheckAt?.let(Instant::fromEpochMilliseconds),
        startedAt = startedAt?.let(Instant::fromEpochMilliseconds),
        updatedAt = updatedAt?.let(Instant::fromEpochMilliseconds),
        failure =
            failure?.let { f ->
                MigrationFailure(
                    MigrationStep.fromId(f.step) ?: MigrationStep.NOT_STARTED,
                    runCatching { MigrationFailureKind.valueOf(f.kind) }.getOrDefault(MigrationFailureKind.UNKNOWN)
                )
            }
    )

    fun writeState(state: MigrationState) = write(
        statePath,
        StateJson.serializer(),
        StateJson(
            version = state.version,
            step = state.step.id,
            attempt = state.attempt,
            retriedVersionCode = state.retriedVersionCode,
            photoRecheckAt = state.photoRecheckAt?.toEpochMilliseconds(),
            startedAt = state.startedAt?.toEpochMilliseconds(),
            updatedAt = state.updatedAt?.toEpochMilliseconds(),
            failure = state.failure?.let { FailureJson(it.step.id, it.kind.name) }
        )
    )

    fun readReport(): MigrationReport? = read(reportPath, ReportJson.serializer())?.asReport()

    /** 없거나 내용이 깨졌으면 null. 읽기 오류는 던져 다음에 다시 읽게 함 */
    fun readReportUnlessBroken(): MigrationReport? {
        if (!fileSystem.exists(reportPath)) return null
        val text = fileSystem.read(reportPath) { readUtf8() }
        return runCatching { JSON.decodeFromString(ReportJson.serializer(), text) }.getOrNull()?.asReport()
    }

    private fun ReportJson.asReport(): MigrationReport = let { r ->
        MigrationReport(
            entriesTotal = r.entriesTotal,
            entriesMigrated = r.entriesMigrated,
            entriesUnreadable = r.entriesUnreadable,
            photosFound = r.photosFound,
            photosMissing = r.photosMissing,
            dateDiffers = r.dateDiffers,
            dateUnparsed = r.dateUnparsed,
            thumbnailsFailed = r.thumbnailsFailed,
            settingsMigrated = r.settingsMigrated.mapNotNull { runCatching { MigratedSetting.valueOf(it) }.getOrNull() },
            finishedAt = Instant.fromEpochMilliseconds(r.finishedAt),
            outcome = if (r.outcome == "Partial") MigrationOutcome.PARTIAL else MigrationOutcome.DONE,
            unsure = r.unsure
        )
    }

    fun writeReport(report: MigrationReport) = write(
        reportPath,
        ReportJson.serializer(),
        ReportJson(
            entriesTotal = report.entriesTotal,
            entriesMigrated = report.entriesMigrated,
            entriesUnreadable = report.entriesUnreadable,
            photosFound = report.photosFound,
            photosMissing = report.photosMissing,
            dateDiffers = report.dateDiffers,
            dateUnparsed = report.dateUnparsed,
            thumbnailsFailed = report.thumbnailsFailed,
            settingsMigrated = report.settingsMigrated.map { it.name },
            finishedAt = report.finishedAt.toEpochMilliseconds(),
            outcome = if (report.outcome == MigrationOutcome.PARTIAL) "Partial" else "Done",
            unsure = report.unsure
        )
    )

    private fun <T> read(path: Path, serializer: KSerializer<T>): T? = if (!fileSystem.exists(path)) {
        null
    } else {
        runCatching {
            JSON.decodeFromString(serializer, fileSystem.read(path) { readUtf8() })
        }.getOrNull()
    }

    private fun <T> write(path: Path, serializer: KSerializer<T>, value: T) {
        fileSystem.createDirectories(dir)
        val temp = dir / "${path.name}.tmp"
        fileSystem.write(temp) { writeUtf8(JSON.encodeToString(serializer, value)) }
        fileSystem.atomicMove(temp, path)
    }

    @Serializable
    private data class StateJson(
        val version: Int,
        val step: String,
        val attempt: Int,
        val retriedVersionCode: Int = 0,
        val photoRecheckAt: Long? = null,
        val startedAt: Long? = null,
        val updatedAt: Long? = null,
        val failure: FailureJson? = null
    )

    @Serializable
    private data class FailureJson(val step: String, val kind: String)

    @Serializable
    private data class ReportJson(
        val entriesTotal: Int,
        val entriesMigrated: Int,
        val entriesUnreadable: Int,
        val photosFound: Int,
        val photosMissing: Int,
        val dateDiffers: Int,
        val dateUnparsed: Int,
        val thumbnailsFailed: Int,
        val settingsMigrated: List<String>,
        val finishedAt: Long,
        val outcome: String,
        val unsure: Boolean = false
    )

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
    }
}
