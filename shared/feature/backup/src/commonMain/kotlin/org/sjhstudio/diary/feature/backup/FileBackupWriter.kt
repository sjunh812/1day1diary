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
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.ui.ResultNews
import org.sjhstudio.diary.core.ui.launchSafely

sealed interface FileBackupUi {
    data object Idle : FileBackupUi

    /** [estimate]는 만들기 전에 센 예상 크기. 떠났다 돌아온 화면도 그대로 보임 */
    data class Writing(val done: Int, val total: Int, val estimate: BundleEstimate? = null) : FileBackupUi

    data class Saved(val name: String, val bytes: Long) : FileBackupUi

    data class WriteFailed(val file: UnfinishedFile) : FileBackupUi
}

/** 끝까지 만들지 못한 파일의 뒤 */
enum class UnfinishedFile {
    /** 쓰기 전에 실패함. Android에서는 덮어쓰려던 예전 파일이 그대로임. iOS는 고르는 순간 시스템이 비움 */
    NOT_STARTED,

    /** 고른 곳에 공간이 모자라 쓰지 않음. 예전 파일은 [NOT_STARTED]와 같음 */
    NO_ROOM,
    REMOVED,

    /** 지우지 못함. 사용자가 지워야 함 */
    LEFT
}

/**
 * 파일 백업 만들기. 앱 범위([scope])라 화면을 떠나도 끝까지 씀
 * 넓은 화면은 만드는 중에도 탭이나 다른 설정으로 갈 수 있음
 */
class FileBackupWriter(private val restore: RestoreRepository, private val badges: BadgeRepository, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<FileBackupUi>(FileBackupUi.Idle)
    val state: StateFlow<FileBackupUi> = _state.asStateFlow()

    /** 화면을 떠난 뒤 끝난 결과를 알림 */
    internal val news = ResultNews<FileBackupUi>()

    private var writing: Job? = null

    /** 지금 쓰는 자리 */
    private var target: SaveTarget? = null

    /**
     * 저장 위치가 정해지면 부름
     * 열고 닫기와 실패한 파일 지우기는 저장소가 맡음
     */
    fun write(name: () -> String, target: SaveTarget, estimate: BundleEstimate? = null) {
        news.clear()
        this.target = target
        _state.value = FileBackupUi.Writing(0, 1, estimate)
        writing =
            scope.launchSafely {
                // 다 쓴 뒤 읽으면 완료 상자가 이름 없이 떴다가 커짐
                // 이름을 늦게 주는 저장 앱을 멈춤이 기다리지 않게 따로 읽음
                val label = scope.async(Dispatchers.IO) { orElseOnFailure("") { name() } }
                restore.saveBundle(target) { done, total -> _state.value = FileBackupUi.Writing(done, total, estimate) }
                if (target.saved) {
                    // 이름을 늦게 주는 저장 앱이면 완료부터 알림
                    val saved = FileBackupUi.Saved(if (label.isCompleted) label.await() else "", target.written)
                    finish(saved)
                    // 멈추라고 한 사이 다 썼어도 이어서 함
                    scope.launchSafely {
                        badges.used(Badge.FIRST_BACKUP)
                        _state.compareAndSet(saved, saved.copy(name = label.await()))
                    }
                } else {
                    finish(FileBackupUi.WriteFailed(unfinished(target)))
                }
            }
    }

    private fun unfinished(target: SaveTarget) = when {
        target.left -> UnfinishedFile.LEFT
        target.opened -> UnfinishedFile.REMOVED
        target.noRoom -> UnfinishedFile.NO_ROOM
        else -> UnfinishedFile.NOT_STARTED
    }

    private fun finish(result: FileBackupUi) {
        _state.value = result
        news.arrive(result)
    }

    /** 저장 창을 열지 못함 */
    fun saveFailed() = finish(FileBackupUi.WriteFailed(UnfinishedFile.NOT_STARTED))

    /**
     * 사용자가 나가기로 해 멈춤. 만들던 파일을 다 지운 뒤 처음으로 돌아감
     * 지우지 못했으면 직접 지우도록 알림
     */
    fun stop() {
        val stopping = writing ?: return
        scope.launchSafely {
            stopping.cancelAndJoin()
            // 멈추기 전에 끝났으면 그 결과를 둠
            if (_state.value !is FileBackupUi.Writing) return@launchSafely
            if (target?.left == true) finish(FileBackupUi.WriteFailed(UnfinishedFile.LEFT)) else _state.value = FileBackupUi.Idle
        }
    }

    /** 화면을 떠남. 본 결과는 지우고, 만드는 중이거나 아직 보지 않은 결과는 둠 */
    fun left() {
        if (_state.value !is FileBackupUi.Writing && news.seen) _state.value = FileBackupUi.Idle
    }
}
