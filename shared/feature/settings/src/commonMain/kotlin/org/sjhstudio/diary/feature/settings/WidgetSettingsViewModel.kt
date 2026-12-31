package org.sjhstudio.diary.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.WidgetAdder
import org.sjhstudio.diary.core.widget.sizes

data class WidgetSettingsUiState(
    val style: HomeScreenStyle,
    /** false면 버튼이 추가하는 방법을 보임 */
    val canAdd: Boolean,
    val kind: WidgetKind = WidgetKind.TODAY,
    /** 추가할 때 놓일 크기 */
    val size: WidgetSize = WidgetSize.MEDIUM,
    val showsGuide: Boolean = false
)

class WidgetSettingsViewModel(private val adder: WidgetAdder) : ViewModel() {
    private val _state = MutableStateFlow(WidgetSettingsUiState(adder.style, adder.canAdd))
    val state: StateFlow<WidgetSettingsUiState> = _state.asStateFlow()

    /** 고른 크기가 없는 위젯이면 중으로 */
    fun select(kind: WidgetKind) = _state.update { it.copy(kind = kind, size = it.size.takeIf(kind.sizes::contains) ?: WidgetSize.MEDIUM) }

    fun selectSize(size: WidgetSize) = _state.update { it.copy(size = size) }

    /** 추가 창을 띄우지 못하면 직접 추가하는 방법을 보임 */
    fun add() {
        viewModelScope.launchSafely {
            val shown = with(state.value) { canAdd && adder.add(kind, size) }
            if (!shown) _state.update { it.copy(showsGuide = true) }
        }
    }

    fun closeGuide() = _state.update { it.copy(showsGuide = false) }
}
