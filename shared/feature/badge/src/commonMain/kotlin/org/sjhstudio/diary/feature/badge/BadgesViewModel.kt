package org.sjhstudio.diary.feature.badge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.stateInSafely

/** 배지 모음. 처음 읽기 전에는 null */
class BadgesViewModel(badges: BadgeRepository) : ViewModel() {
    val book: StateFlow<BadgeBook?> = badges.book.stateInSafely(viewModelScope, WhileUiSubscribed, null)
}
