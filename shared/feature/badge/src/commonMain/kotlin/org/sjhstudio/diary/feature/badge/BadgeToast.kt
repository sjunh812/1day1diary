package org.sjhstudio.diary.feature.badge

import androidx.compose.runtime.Immutable
import org.sjhstudio.diary.core.model.badge.NewBadge

/** 저장 밖에서 받은 배지 토스트 하나. [id]는 같은 배지가 다시 와도 따로 띄우게 */
@Immutable
data class BadgeToast(val id: Long, val badges: List<NewBadge>)
