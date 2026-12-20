package org.sjhstudio.diary.feature.lock

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.model.LockSettings
import org.sjhstudio.diary.core.model.RelockAfter
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchWrite
import org.sjhstudio.diary.core.ui.stateInSafely

internal enum class SettingsStep { Main, ConfirmToDisable, ConfirmToChange, NewPin }

/**
 * 잠금 설정(L4)
 * 켜기·끄기·바꾸기는 비밀번호 화면을 거쳐 [LockRepository]가 함
 */
class LockSettingsViewModel(private val repository: LockRepository, private val telemetry: Telemetry) : ViewModel() {
    // 프로세스가 종료되면 비밀번호 확인 상태와 함께 설정 단계도 초기화
    internal val step = mutableStateOf(SettingsStep.Main)

    /** 읽기 전에는 null. 켜 둔 잠금이 꺼짐으로 보였다 켜지지 않게 */
    val settings: StateFlow<LockSettings?> = repository.settings.stateInSafely(viewModelScope, WhileUiSubscribed, null)

    fun setBiometric(enabled: Boolean) {
        save {
            repository.setBiometric(enabled)
            changed("biometric", enabled.toString())
        }
    }

    fun setRelockAfter(value: RelockAfter) {
        save {
            repository.setRelockAfter(value)
            changed("relock_after", value.id)
        }
    }

    /**
     * 저장하지 못하면 공통 안내를 띄우고, 화면은 저장된 값을 따라가 스위치가 그대로 남음
     * 사용 통계는 저장된 뒤에만 남김
     */
    private fun save(block: suspend () -> Unit) {
        viewModelScope.launchWrite { block() }
    }

    /**
     * 잠금을 켜거나 끈 뒤에 부름
     * 켜고 끄기는 비밀번호 화면을 거쳐 [LockRepository]가 함
     */
    fun onLockChanged(enabled: Boolean) = changed("lock", enabled.toString())

    private fun changed(name: String, value: String) = telemetry.log(
        AnalyticsEvents.SETTINGS_CHANGED,
        mapOf(
            "name" to name,
            "value" to value
        )
    )
}
