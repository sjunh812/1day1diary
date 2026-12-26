package org.sjhstudio.diary.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import okio.Source
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.data.prepareFile
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.ui.launchSafely

sealed interface FileRestoreUi {
    data object Idle : FileRestoreUi

    data object Reading : FileRestoreUi

    /** [bytesShort]는 더 있어야 하는 공간. 모르면 0 */
    data class Failed(val reason: RestoreFailure, val bytesShort: Long = 0) : FileRestoreUi
}

/** 백업 화면의 파일에서 복원하기 */
class FileRestoreViewModel(private val restore: RestoreRepository) : ViewModel() {
    private val _state = MutableStateFlow<FileRestoreUi>(FileRestoreUi.Idle)
    val state: StateFlow<FileRestoreUi> = _state.asStateFlow()

    // 파일 확인이 끝남. 미리보기로 가는 신호
    private val _ready = Channel<Unit>(Channel.BUFFERED)
    val ready: Flow<Unit> = _ready.receiveAsFlow()

    /** 파일 고르기 창을 열지 못했거나 고른 파일을 받지 못함 */
    fun pickFailed() {
        _state.value = FileRestoreUi.Failed(RestoreFailure.UNREADABLE)
    }

    /**
     * 고른 파일을 앱 안으로 옮겨 확인
     * 끝나면 [ready]로 미리보기에 감
     * [size]는 고른 파일의 크기
     * 몰라도 옮기다 공간이 차면 그렇게 알림
     */
    fun read(open: () -> Source, size: () -> Long? = { null }) {
        _state.value = FileRestoreUi.Reading
        viewModelScope.launchSafely {
            when (val result = restore.prepareFile(open, size)) {
                is RestorePreparation.Ready -> {
                    _state.value = FileRestoreUi.Idle
                    _ready.send(Unit)
                }

                is RestorePreparation.Failed -> _state.value = FileRestoreUi.Failed(result.reason, result.bytesShort)
            }
        }
    }
}
