package org.sjhstudio.diary.feature.backup

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.ResultNews
import org.sjhstudio.diary.core.ui.launchSafely

sealed interface FileBackupUi {
    data object Idle : FileBackupUi

    /** [estimate]는 만들기 전에 센 예상 크기. 떠났다 돌아온 화면도 그대로 보임 */
    data class Writing(val done: Int, val total: Int, val estimate: BundleEstimate? = null) : FileBackupUi

    /**
     * 앱 안에 다 만듦. [path]의 파일을 둘 곳을 고르면 [Saved]
     * [choosing]이면 저장 창을 띄움. 잠겨서 닫힌 창도 잠금을 풀면 다시 뜸
     */
    data class Made(val path: String, val bytes: Long, val estimate: BundleEstimate? = null, val choosing: Boolean = true) : FileBackupUi

    data class Saved(val name: String, val bytes: Long) : FileBackupUi

    data class WriteFailed(val file: UnfinishedFile) : FileBackupUi
}

/** 끝까지 만들지 못한 파일의 뒤 */
enum class UnfinishedFile {
    /** 쓰기 전에 실패함 */
    NOT_STARTED,

    /** 이미 내용이 있는 파일을 골라 쓰지 않음. 그 파일은 그대로임 */
    OCCUPIED,

    /** 이 기기에 공간이 모자라 만들지 않음 */
    NO_SPACE,

    /** 고른 곳에 공간이 모자라 쓰지 않음 */
    NO_ROOM,
    REMOVED,

    /** 지우지 못함. 사용자가 지워야 함 */
    LEFT
}

/**
 * 파일 백업 만들기. 앱 범위([scope])라 화면을 떠나도 끝까지 씀
 * 넓은 화면은 만드는 중에도 탭이나 다른 설정으로 갈 수 있음
 */
class FileBackupWriter(
    private val restore: RestoreRepository,
    private val badges: BadgeRepository,
    private val telemetry: Telemetry,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<FileBackupUi>(FileBackupUi.Idle)
    val state: StateFlow<FileBackupUi> = _state.asStateFlow()

    /** 화면을 떠난 뒤 끝난 결과를 알림 */
    internal val news = ResultNews<FileBackupUi>()

    private var writing: Job? = null

    /** 지금 쓰는 자리 */
    private var target: SaveTarget? = null

    /** 저장할 곳을 먼저 골랐으면 부름. 고른 자리에 바로 씀 */
    fun write(name: () -> String, target: SaveTarget, estimate: BundleEstimate? = null) {
        // 다 쓴 뒤 읽으면 완료 상자가 이름 없이 떴다가 커짐
        // 이름을 늦게 주는 저장 앱을 멈춤이 기다리지 않게 따로 읽음
        val label = scope.async(Dispatchers.IO) { orElseOnFailure("") { name() } }
        start(target, estimate) {
            // 이름을 늦게 주는 저장 앱이면 완료부터 알림
            val saved = FileBackupUi.Saved(if (label.isCompleted) label.await() else "", target.written)
            finish(saved)
            telemetry.fileBackupEnded("ok", estimate)
            // 멈추라고 한 사이 다 썼어도 이어서 함
            scope.launchSafely {
                badges.used(Badge.FIRST_BACKUP)
                _state.compareAndSet(saved, saved.copy(name = label.await()))
            }
        }
    }

    /** 저장할 곳을 나중에 고르면 부름. 앱 안에 [name]으로 다 만들면 [FileBackupUi.Made] */
    fun make(name: String, estimate: BundleEstimate? = null) {
        // 연타해도 한 번만 만듦
        if (inProgress) return
        val target = restore.stagedTarget(name)
        start(target, estimate) { finish(FileBackupUi.Made(target.stagedPath.orEmpty(), target.written, estimate)) }
    }

    /** 닫은 저장 창을 다시 띄움 */
    fun choosePlace() = _state.update { if (it is FileBackupUi.Made) it.copy(choosing = true) else it }

    /** 다 만든 파일을 저장 창([pick])에서 고른 곳에 둠. [pick]은 둔 이름을 돌려주고, 고르지 않으면 null */
    suspend fun place(pick: suspend (path: String) -> String?) {
        val made = _state.value as? FileBackupUi.Made ?: return
        val name = restore.placeStaged { pick(made.path) }
        val next = if (name == null) made.copy(choosing = false) else FileBackupUi.Saved(name, made.bytes)
        // 창이 닫히는 사이 화면을 떠났으면 앱 안의 파일은 이미 지움
        if (!_state.compareAndSet(made, next) || next !is FileBackupUi.Saved) return
        news.arrive(next)
        telemetry.fileBackupEnded("ok", made.estimate)
        scope.launchSafely {
            quietly { restore.stagedPlaced() }
            badges.used(Badge.FIRST_BACKUP)
        }
    }

    /** 열고 닫기와 실패한 파일 지우기는 저장소가 맡음 */
    private fun start(target: SaveTarget, estimate: BundleEstimate?, onSaved: suspend () -> Unit) {
        news.clear()
        this.target = target
        _state.value = FileBackupUi.Writing(0, 1, estimate)
        writing =
            scope.launchSafely {
                restore.saveBundle(target) { done, total -> _state.value = FileBackupUi.Writing(done, total, estimate) }
                if (target.saved) {
                    onSaved()
                } else {
                    finish(FileBackupUi.WriteFailed(unfinished(target)))
                    telemetry.fileBackupEnded("failed", estimate)
                }
            }
    }

    private fun unfinished(target: SaveTarget) = when {
        target.left -> UnfinishedFile.LEFT
        target.opened -> UnfinishedFile.REMOVED
        target.occupied -> UnfinishedFile.OCCUPIED
        target.noRoom -> if (target.staged) UnfinishedFile.NO_SPACE else UnfinishedFile.NO_ROOM
        else -> UnfinishedFile.NOT_STARTED
    }

    private fun finish(result: FileBackupUi) {
        _state.value = result
        news.arrive(result)
    }

    /** 저장 창을 열지 못함 */
    fun saveFailed() {
        val estimate = (_state.value as? FileBackupUi.Made)?.estimate
        finish(FileBackupUi.WriteFailed(UnfinishedFile.NOT_STARTED))
        telemetry.fileBackupEnded("failed", estimate)
    }

    /**
     * 사용자가 나가기로 해 멈춤. 만들던 파일을 다 지운 뒤 처음으로 돌아감
     * 지우지 못했으면 직접 지우도록 알림
     */
    fun stop() {
        val stopping = writing ?: return
        scope.launchSafely {
            stopping.cancelAndJoin()
            when (val state = _state.value) {
                is FileBackupUi.Writing -> {
                    if (target?.left == true) finish(FileBackupUi.WriteFailed(UnfinishedFile.LEFT)) else _state.value = FileBackupUi.Idle
                    telemetry.fileBackupEnded("cancel", state.estimate)
                }

                is FileBackupUi.Made -> drop(state)

                // 멈추기 전에 저장이 끝났으면 그 결과를 둠
                else -> Unit
            }
        }
    }

    /** 둘 곳을 고르지 않은 파일을 지움 */
    private fun drop(made: FileBackupUi.Made) {
        news.clear()
        _state.value = FileBackupUi.Idle
        telemetry.fileBackupEnded("cancel", made.estimate)
        scope.launchSafely { restore.dropStaged() }
    }

    private val inProgress get() = _state.value is FileBackupUi.Writing || _state.value is FileBackupUi.Made

    /** 화면을 떠남. 본 결과는 지우고, 만드는 중이거나 아직 보지 않은 결과는 둠 */
    fun left() {
        if (!news.seen) return
        when (val state = _state.value) {
            is FileBackupUi.Writing -> Unit
            is FileBackupUi.Made -> drop(state)
            else -> _state.value = FileBackupUi.Idle
        }
    }
}

/** 사진은 만들기 전에 센 수를 구간으로만 보냄 */
private fun Telemetry.fileBackupEnded(result: String, estimate: BundleEstimate?) {
    val photos = estimate?.let { mapOf("photos" to AnalyticsEvents.countBucket(it.photos)) }.orEmpty()
    log(AnalyticsEvents.BACKUP_EXPORT, photos + ("result" to result))
}
