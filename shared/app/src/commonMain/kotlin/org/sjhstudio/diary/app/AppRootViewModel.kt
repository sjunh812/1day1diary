package org.sjhstudio.diary.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.sjhstudio.diary.app.backup.catchUpWithDrive
import org.sjhstudio.diary.app.maintenance.DiaryCleanup
import org.sjhstudio.diary.app.scaffold.HomeTopState
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.ListTipRule
import org.sjhstudio.diary.core.data.PlusLookReset
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.feature.home.HomeMonths

/**
 * 이전 관문을 지난 뒤(일기 DB를 연 뒤) 한 번 하는 일
 * 화면 효과에 두면 화면을 돌릴 때마다 다시 돌아 화면 모델로 옮김
 */
class AppRootViewModel(
    cleanup: DiaryCleanup,
    private val backup: BackupRepository,
    private val restore: RestoreRepository,
    private val updates: AppUpdateRepository,
    private val today: Today,
    streaks: StreakRepository,
    private val badges: BadgeRepository,
    homeTop: HomeTopState,
    homeMonths: HomeMonths,
    plusLook: PlusLookReset,
    listTips: ListTipRule,
    settings: SettingsRepository,
    telemetry: Telemetry
) : ViewModel() {
    init {
        viewModelScope.launchSafely { plusLook.watch() }
        viewModelScope.launchSafely { telemetry.watchSettings(settings) }
        viewModelScope.launchSafely { listTips.watch() }
        homeTop.start()
        // 홈 큰 제목이 첫 장면부터 맞는 달이게 홈보다 먼저 읽기 시작
        homeMonths.start()
        viewModelScope.launchSafely { cleanup.run() }
        // 복원한 기록으로 이미 지난 기념일은 띄우지 않음. 합친 일기가 DB에 들어간 때
        viewModelScope.launchSafely {
            restore.state
                .map { it is RestoreState.FetchingPhotos || it is RestoreState.Done }
                .distinctUntilChanged()
                .filter { it }
                .collect { streaks.restored() }
        }
        // 자동 백업·잠금 켜기, 즐겨찾기처럼 저장 밖에서 받은 배지를 알림
        viewModelScope.launchSafely { badges.watchOutsideSave() }
    }

    /**
     * 앱으로 돌아올 때마다. 시스템이 깨워 주지 않는 iOS에서 사진 받기를 이어 가는 길
     * 새 버전도 이때 봄. 잠금·이전 관문 뒤라 상세·작성 화면을 막지 않음
     */
    fun resumed() {
        // 잠든 사이 자정이 지났거나 시간대가 바뀌었을 수 있음
        today.refresh()
        // 시스템이 자동 백업을 못 돌렸을 수 있어 돌아올 때도 봄. iOS에서는 이게 주된 길
        viewModelScope.launchSafely { catchUpWithDrive(restore, backup) }
        viewModelScope.launchSafely { updates.refresh() }
        // 업데이트 뒤 첫 세기는 지난 일기로 조용히. 그 뒤로는 앱을 열 때 넘은 배지(함께한 해 등)를 점으로
        viewModelScope.launchSafely { badges.recount() }
    }
}

/** 이전이 끝나고 설정과 앱 언어를 모두 읽은 뒤에만 집계 */
internal suspend fun Telemetry.watchSettings(repository: SettingsRepository) {
    repository.savedSettings.combine(repository.fontPreferences.language.filterNotNull()) { settings, language ->
        settings to language
    }.collect { (settings, language) -> preferences(settings, language) }
}
