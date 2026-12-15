package org.sjhstudio.diary.feature.badge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.sjhstudio.diary.core.data.ShareRewards
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.badge.BadgeShareStyle
import org.sjhstudio.diary.core.ui.share.ShareGate
import org.sjhstudio.diary.core.ui.stateInSafely

/** 배지 공유 화면. [view]는 읽기 전 null */
data class BadgeShareUiState(val view: BadgeView? = null, val style: BadgeShareStyle = BadgeShareStyle.Card)

/** 받은 배지 하나를 카드나 스티커로 공유. 광고·공유 차례는 [gate] */
class BadgeShareViewModel(badge: Badge, badges: BadgeRepository, rewards: ShareRewards) : ViewModel() {
    private val style = MutableStateFlow(BadgeShareStyle.Card)

    val state: StateFlow<BadgeShareUiState> =
        combine(badges.book.map { it?.get(badge) }, style) { view, style -> BadgeShareUiState(view, style) }
            .stateInSafely(viewModelScope, WhileUiSubscribed, BadgeShareUiState())

    val gate = ShareGate(viewModelScope, rewards)

    fun pickStyle(picked: BadgeShareStyle) = style.update { picked }
}
