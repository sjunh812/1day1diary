package org.sjhstudio.diary.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.LocalDate
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 기록 시트에 보일 것
 * 연 사이 자정·지우기로 끊기면 공유할 연속이 없어 [공유하기]를 뺌
 */
@Immutable
data class StreakSheetState(val streak: Streak, val recent: List<RecentDay>) {
    val shareable: Boolean get() = streak.current >= SHARE_FROM
}

/** 공유는 연속 토스트처럼 2일째부터 */
private const val SHARE_FROM = 2

/** 기록 시트 숫자와 최근 7일 */
class StreakSheetViewModel(streaks: StreakRepository) : ViewModel() {
    val state: StateFlow<StreakSheetState?> =
        combine(streaks.streak.filterNotNull(), streaks.recentDays, ::StreakSheetState)
            .stateInSafely(viewModelScope, WhileUiSubscribed, null)
}

/**
 * 기록 시트. 홈 칩과 연속 토스트의 [기록 보기]가 엶
 * 읽기 전에는 그리지 않아 빈 숫자가 보였다 바뀌지 않음
 * 최근 7일 칸은 시트를 닫고 그 일기([onOpen])나 그 날짜 쓰기([onWrite])로 감
 */
@Composable
fun StreakSheetRoute(onShare: (days: Int) -> Unit, onOpen: (entryId: String) -> Unit, onWrite: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // 시트가 열린 동안만 둠. 다시 열 때 지난번 숫자가 보였다 바뀌지 않게
    val viewModel = koinViewModel<StreakSheetViewModel>(viewModelStoreOwner = rememberViewModelStoreOwner())
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val state = loaded ?: return
    StreakSheet(
        state,
        rememberToday(),
        onShare = { onShare(state.streak.current) },
        onOpen = { id ->
            onDismiss()
            onOpen(id)
        },
        onWrite = { date ->
            onDismiss()
            onWrite(date)
        },
        onDismiss = onDismiss
    )
}
