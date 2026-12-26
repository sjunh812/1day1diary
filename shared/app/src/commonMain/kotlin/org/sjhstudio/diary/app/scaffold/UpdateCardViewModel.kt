package org.sjhstudio.diary.app.scaffold

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.model.UpdateNotice
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.rememberGuideAnalytics
import org.sjhstudio.diary.feature.home.UpdateCard

/**
 * 새 버전 카드와 설정 앱 버전 줄에서 누르는 일
 * 언제 보일지는 [AppUpdateRepository]와 [HomeTopState]가 정함
 */
class UpdateCardViewModel(private val updates: AppUpdateRepository) : ViewModel() {
    val notice = updates.notice

    /** [업데이트]와 설정 줄. 받은 뒤라면 다시 시작 */
    fun act(shown: UpdateNotice) {
        viewModelScope.launchSafely {
            when (shown) {
                is UpdateNotice.Downloaded -> updates.restart(shown)
                is UpdateNotice.Available -> updates.start(shown)
                else -> Unit
            }
        }
    }

    fun later(shown: UpdateNotice) {
        viewModelScope.launchSafely { updates.dismiss(shown) }
    }

    fun openStorePage() = updates.openStorePage()
}

/** 홈 목록 맨 위 새 버전 카드. [HomeTop.Update]일 때만 부름 */
@Composable
internal fun HomeUpdateCard(notice: UpdateNotice) {
    val viewModel = koinViewModel<UpdateCardViewModel>()
    val analytics = rememberGuideAnalytics(AnalyticsEvents.UPDATE_CARD)
    UpdateCard(
        notice,
        onUpdate = {
            analytics.report("update")
            viewModel.act(notice)
        },
        onLater = {
            analytics.report("dismiss")
            viewModel.later(notice)
        },
        onRestart = {
            analytics.report("restart")
            viewModel.act(notice)
        },
        modifier = analytics.impression
    )
}
