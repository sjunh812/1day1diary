package org.sjhstudio.diary.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.ui.launchSafely

/**
 * 옛 글꼴이 새 앱에 없어 다른 글꼴로 옮겼으면 그 글꼴을 한 번만 내줌
 * 읽기·지우기가 실패해도 앱이 꺼지지 않음. 화면 모델이 살아 있는 동안 한 번만 읽음
 */
class FontReplacedNoticeViewModel(private val settings: SettingsRepository) : ViewModel() {
    private val _notice = Channel<DiaryFont>(Channel.BUFFERED)

    /** 알릴 글꼴. 화면을 돌려도 한 번만 옴 */
    val notice: Flow<DiaryFont> = _notice.receiveAsFlow()

    init {
        viewModelScope.launchSafely {
            val current = orElseOnFailure(null) { settings.settings.first() } ?: return@launchSafely
            if (current.fontReplacedFrom == null) return@launchSafely
            _notice.send(current.font)
            quietly { settings.clearFontReplacedNotice() }
        }
    }
}
