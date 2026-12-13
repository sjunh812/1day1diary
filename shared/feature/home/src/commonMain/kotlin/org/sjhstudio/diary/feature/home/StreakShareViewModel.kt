package org.sjhstudio.diary.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.sjhstudio.diary.core.data.ShareRewards
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.designsystem.theme.DiaryShareBackground
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.share.ShareGate
import org.sjhstudio.diary.core.ui.streak.ShareRatio

/**
 * 무엇을 공유할지. 기록 시트는 지금 연속 일수만 알아 [start]가 없음
 * [written]이면 지금까지 쓴 날
 */
data class StreakShareTarget(val days: Int, val start: LocalDate? = null, val written: Boolean = false)

/**
 * 공유 화면 상태
 * [anniversary]는 읽기 전 null. [art]는 못 읽으면 null이고 그림 없이 공유
 * 광고와 공유 차례는 [StreakShareViewModel.gate]
 */
data class StreakShareUiState(
    val anniversary: Anniversary? = null,
    val art: StreakArt? = null,
    val background: DiaryShareBackground = DiaryShareBackground.Lavender,
    val ratio: ShareRatio = ShareRatio.Story
)

/** 연속 기록 공유(스펙 016 FR-007, US3-6·7). 공유 창을 열면 자랑하기 배지 */
class StreakShareViewModel(
    private val target: StreakShareTarget,
    private val streaks: StreakRepository,
    rewards: ShareRewards,
    private val badges: BadgeRepository
) : ViewModel() {
    private val _state = MutableStateFlow(StreakShareUiState())
    val state: StateFlow<StreakShareUiState> = _state.asStateFlow()

    val gate = ShareGate(viewModelScope, rewards) { badges.used(Badge.STREAK_SHARED) }

    init {
        viewModelScope.launchSafely {
            // 그림까지 읽은 뒤 한 번에 보여 미리보기에 그림이 늦게 끼어들지 않음
            val anniversary = resolve()
            val art = streaks.art(anniversary)
            _state.update { it.copy(anniversary = anniversary, art = art) }
        }
    }

    // 기록 시트에서 오면 지금 연속의 첫날. 그새 숫자가 바뀌었으면 오늘로 끝나는 연속으로 봄
    private suspend fun resolve(): Anniversary {
        if (target.written) return Anniversary.WrittenDays(target.days)
        val start = target.start ?: streaks.streak.first()?.takeIf { it.current == target.days }?.start
        return Anniversary.StreakDays(target.days, start ?: currentDate().minus(DatePeriod(days = target.days - 1)))
    }

    fun pickBackground(background: DiaryShareBackground) = _state.update { it.copy(background = background) }

    fun pickRatio(ratio: ShareRatio) = _state.update { it.copy(ratio = ratio) }
}
