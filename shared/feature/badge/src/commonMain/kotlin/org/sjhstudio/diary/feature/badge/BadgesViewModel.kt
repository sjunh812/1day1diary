package org.sjhstudio.diary.feature.badge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.ui.launchSafely

/** 배지 모음과 칩. 저장소가 든 값을 그대로 보여 첫 장면부터 그림. 다 읽기 전에는 null */
class BadgesViewModel(private val badges: BadgeRepository) : ViewModel() {
    val book: StateFlow<BadgeBook?> = badges.book

    /** 모음을 엶. 칩과 탭의 새 배지 점을 지움 */
    fun opened() {
        viewModelScope.launchSafely { badges.collectionOpened() }
    }
}
