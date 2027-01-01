package org.sjhstudio.diary.core.migration

import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.orElseOnFailure

/**
 * 이전이 끝난 기기에서 앱을 열 때 하는 후속 작업(contracts/migration-flow.md)
 * 일부만 옮겨진 기기는 앱 업데이트 뒤 처음 한 번 못 읽은 일기를 다시 읽고,
 * 찾을 수 없는 사진은 하루 한 번 원래 자리를 다시 봄
 * 하루 지난 복구 문의 묶음도 이때 지움
 * 일기 DB는 이전이 끝난 뒤에만 열기
 * 이전 전에 열면 빈 DB가 먼저 생겨 옮긴 DB와 부딪힘
 */
class MigrationFollowUp(
    private val migration: LegacyMigration,
    /** 화면을 떠나도 끝까지 도는 앱 범위 */
    private val scope: CoroutineScope,
    private val database: () -> DiaryDatabase
) {
    suspend fun run(): FollowUpResult {
        migration.cleanUpSupportFiles()
        val step = migration.state().step
        return when (step) {
            MigrationStep.DEFERRED -> when (val result = deferredRetry(onlyAfterUpdate = true).await()) {
                is MigrationResult.Finished -> FollowUpResult(entriesRecovered = result.added)
                is MigrationResult.Failed -> FollowUpResult(bytesShort = result.bytesShort())
                else -> FollowUpResult()
            }

            MigrationStep.DONE, MigrationStep.PARTIAL -> {
                val db = database()
                // 하나가 실패해도 다른 하나는 하고, 된 것은 알림
                val retried = orElseOnFailure(null) { migration.retryPartial(db) }
                // 공간이 모자라면 사진을 다시 찾지 않고 필요한 용량부터 알림
                if (retried is PartialRetry.NoSpace) return FollowUpResult(bytesShort = retried.bytesShort)
                val added = (retried as? PartialRetry.Added)?.entries ?: 0
                val found = orElseOnFailure(null) { migration.recheckMissingPhotos(db) } ?: 0
                // 더한 일기가 없어도 지난 결과의 숫자는 바뀌었을 수 있음
                if (retried != null || found > 0) _retries.update { it.copy(finished = it.finished + 1) }
                FollowUpResult(added, found)
            }

            else -> FollowUpResult()
        }
    }

    private val retryLock = Mutex()

    @Volatile
    private var retry: Deferred<MigrationResult>? = null

    private val _retries = MutableStateFlow(DeferredRetries())

    /** 미룬 이전을 다시 옮기는 일. 앱을 열거나 돌아올 때 시작한 것도 포함 */
    val retries: StateFlow<DeferredRetries> = _retries.asStateFlow()

    /**
     * 설정에서 미뤄 둔 이전을 다시 시도할 때
     * 화면을 떠나도 앱 범위에서 끝까지 돌고, 화면은 결과만 기다림
     * 업데이트 직후가 아니라 옮기지 않은 앱 열기 작업을 기다렸으면 한 번 더 돎. 실패는 그대로 돌려줌
     */
    suspend fun retryDeferredNow(): MigrationResult = scope.async {
        val result = deferredRetry(onlyAfterUpdate = false).await()
        if (result.skipped()) deferredRetry(onlyAfterUpdate = false).await() else result
    }.await()

    // 앱을 열 때와 설정의 다시 시도가 같은 임시 DB를 쓰므로 한 번에 하나만 돎. 도는 중이면 그 결과를 같이 기다림
    private suspend fun deferredRetry(onlyAfterUpdate: Boolean): Deferred<MigrationResult> = retryLock.withLock {
        retry?.takeIf { it.isActive } ?: scope.async { retryDeferred(onlyAfterUpdate) }.also { retry = it }
    }

    private suspend fun retryDeferred(onlyAfterUpdate: Boolean): MigrationResult {
        _retries.update { it.copy(running = true) }
        val result = runCatching { migration.retryDeferred(database(), onlyAfterUpdate) }
        _retries.update { it.ended(result) }
        return result.getOrThrow()
    }

    private fun DeferredRetries.ended(result: Result<MigrationResult>) = DeferredRetries(
        finished = finished + 1,
        failure =
            result.fold(
                onSuccess = { if (it.skipped()) failure else it as? MigrationResult.Failed },
                onFailure = { MigrationResult.Failed(MigrationStep.COPYING, MigrationFailureKind.UNKNOWN) }
            )
    )

    /** 업데이트 뒤가 아니라 옮기지 않고 지나감 */
    private fun MigrationResult.skipped() = this is MigrationResult.AlreadyFinished && state.step == MigrationStep.DEFERRED

    private fun MigrationResult.Failed.bytesShort(): Long = if (kind == MigrationFailureKind.NO_SPACE) neededBytes ?: 0 else 0
}

/**
 * 다시 읽어 더한 일기 수, 다시 찾은 사진 수, 예전 일기를 더하지 못한 공간 부족(더 필요한 바이트)
 * 0이면 알리지 않음
 */
data class FollowUpResult(val entriesRecovered: Int = 0, val photosFound: Int = 0, val bytesShort: Long = 0)

/**
 * 미룬 이전을 다시 옮기는 일의 상태. 앱을 열 때 시작했든 설정에서 눌렀든 같음
 * [finished]는 끝나거나 결과가 바뀔 때마다 올라, 까닭이 같아도 보고 있던 화면이 결과를 다시 읽음
 * [failure]는 마지막에 옮기지 못한 까닭. 옮기지 않고 지나간 때는 앞선 까닭을 둠
 */
data class DeferredRetries(val running: Boolean = false, val finished: Int = 0, val failure: MigrationResult.Failed? = null)
