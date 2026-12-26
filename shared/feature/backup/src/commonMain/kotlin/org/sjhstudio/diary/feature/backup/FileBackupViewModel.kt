package org.sjhstudio.diary.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.ui.launchSafely

/** 파일로 백업하기 화면. 만들기는 화면을 떠나도 이어지게 [writer]가 맡음 */
class FileBackupViewModel(private val restore: RestoreRepository, private val writer: FileBackupWriter) : ViewModel() {
    private val _estimate =
        MutableStateFlow(
            when (val now = writer.state.value) {
                is FileBackupUi.Writing -> now.estimate
                is FileBackupUi.Made -> now.estimate
                else -> null
            }
        )
    val estimate: StateFlow<BundleEstimate?> = _estimate.asStateFlow()

    val state: StateFlow<FileBackupUi> = writer.state

    init {
        // 만드는 동안에는 사진을 동시에 읽지 않게 예상 크기 계산을 멈춤
        viewModelScope.launchSafely {
            state.map { it !is FileBackupUi.Writing && it !is FileBackupUi.Saved }.distinctUntilChanged().collectLatest { asking ->
                if (asking && _estimate.value == null) _estimate.value = orElseOnFailure(null) { restore.bundleEstimate() }
            }
        }
    }

    fun write(name: () -> String, target: SaveTarget) = writer.write(name, target, estimate.value)

    fun make(name: String) = writer.make(name, estimate.value)

    fun choosePlace() = writer.choosePlace()

    suspend fun place(pick: suspend (path: String) -> String?) = writer.place(pick)

    fun saveFailed() = writer.saveFailed()

    fun stop() = writer.stop()

    override fun onCleared() = writer.left()
}
