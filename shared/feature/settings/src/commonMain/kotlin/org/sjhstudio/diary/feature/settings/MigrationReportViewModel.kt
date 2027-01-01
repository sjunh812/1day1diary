package org.sjhstudio.diary.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.sjhstudio.diary.core.migration.DeferredRetries
import org.sjhstudio.diary.core.migration.LegacyMigration
import org.sjhstudio.diary.core.migration.MigrationResult
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/** 미뤄 둔 이전의 다시 시도 상태 */
sealed interface MigrationRetry {
    data object Idle : MigrationRetry

    data object Running : MigrationRetry

    data object Failed : MigrationRetry

    /** 기기에 [neededBytes]를 더 비우고 다시 시도해야 함 */
    data class NoSpace(val neededBytes: Long) : MigrationRetry
}

/**
 * 기록 이전 결과(M5) 화면 상태
 * 결과 파일이 없으면 [report]가 null
 * [unsure]면 모두 옮겼는지 확인하지 못한 기기. 결과 파일이나 처음 떠둔 사본을 잃었을 때
 * [deferred]면 예전 일기를 아직 옮기지 못한 기기라 다시 시도를 보임
 */
data class MigrationReportUiState(
    val report: MigrationReport? = null,
    val migratedOn: LocalDate? = null,
    val deferred: Boolean = false,
    val unsure: Boolean = false,
    val retry: MigrationRetry = MigrationRetry.Idle
)

/**
 * 설정 > 기록 이전 결과
 * 이전 직후 결과 화면과 같은 숫자를 보임
 * 일부만 옮겨진 기기는 앱 업데이트 뒤 못 읽은 일기를 한 번 더 읽으므로 다시 시도 버튼이 없음
 * 새 일기부터 쓰기로 넘어간 기기만 여기서 다시 시도
 */
class MigrationReportViewModel(
    private val migration: LegacyMigration,
    private val timeZone: TimeZone,
    /**
     * 결과 파일을 읽는 곳
     * 시험에서는 시험 디스패처로 바꿈
     */
    private val background: CoroutineDispatcher = Dispatchers.Default,
    /**
     * 미뤄 둔 이전을 다시 함(`MigrationFollowUp.retryDeferredNow`)
     * 앱 범위에서 돌아 화면을 떠나도 끝까지 가고, 결과는 [retries]로 옴
     */
    private val retryDeferred: suspend () -> Unit = {},
    /** 다시 시도의 상태(`MigrationFollowUp.retries`). 앱을 열거나 돌아올 때 시작한 것도 포함 */
    retries: Flow<DeferredRetries> = flowOf(DeferredRetries())
) : ViewModel() {
    val state: StateFlow<MigrationReportUiState> =
        retries.map(::uiState).stateInSafely(viewModelScope, WhileUiSubscribed, MigrationReportUiState())

    fun retry() {
        viewModelScope.launchSafely { retryDeferred() }
    }

    /** 끝날 때마다 결과 파일을 다시 읽음 */
    private suspend fun uiState(retries: DeferredRetries): MigrationReportUiState = withContext(background) {
        val report = migration.report()
        val step = migration.state().step
        val deferred = step == MigrationStep.DEFERRED
        MigrationReportUiState(
            report = report,
            migratedOn = report?.finishedAt?.toLocalDateTime(timeZone)?.date,
            deferred = deferred,
            unsure = step == MigrationStep.PARTIAL && (report == null || report.unsure || report.entriesUnreadable == 0),
            retry = if (deferred) retries.asRetry() else MigrationRetry.Idle
        )
    }
}

private fun DeferredRetries.asRetry(): MigrationRetry = if (running) MigrationRetry.Running else failure?.asRetry() ?: MigrationRetry.Idle

private fun MigrationResult.Failed.asRetry(): MigrationRetry {
    val needed = neededBytes.takeIf { kind == MigrationFailureKind.NO_SPACE }
    return needed?.let(MigrationRetry::NoSpace) ?: MigrationRetry.Failed
}

/**
 * 설정에 "기록 이전 결과" 줄을 둘지
 * 일부만 옮겨졌거나 옮기기를 미룬 기기에서만 둠
 * 다 옮긴 기기에는 줄이 없음
 */
suspend fun showsMigrationReport(migration: LegacyMigration): Boolean =
    migration.state().step.let { it == MigrationStep.PARTIAL || it == MigrationStep.DEFERRED }
