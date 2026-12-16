package org.sjhstudio.diary.feature.badge

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.badge.BadgeBook

/** 배지 모음과 칩. 저장소가 든 값을 그대로 보여 첫 장면부터 그림. 다 읽기 전에는 null */
class BadgesViewModel(badges: BadgeRepository) : ViewModel() {
    val book: StateFlow<BadgeBook?> = badges.book
}
