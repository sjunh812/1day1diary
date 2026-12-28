package org.sjhstudio.diary.app.scaffold

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.app.AppRootViewModel
import org.sjhstudio.diary.app.ads.AdRemoval
import org.sjhstudio.diary.app.ads.AdRemovalFlow
import org.sjhstudio.diary.app.ads.AdRemovalViewModel
import org.sjhstudio.diary.app.lock.LockController
import org.sjhstudio.diary.app.navigation.EntryDetailKey
import org.sjhstudio.diary.app.navigation.HomeKey
import org.sjhstudio.diary.app.navigation.WriteKey
import org.sjhstudio.diary.core.data.AdRepository
import org.sjhstudio.diary.core.data.AfterSaveTurn
import org.sjhstudio.diary.core.data.ListTipRule
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.PlusLookReset
import org.sjhstudio.diary.core.data.PromptRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.data.reminder.Reminders
import org.sjhstudio.diary.core.data.streak.StreakReminderRepository
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.launchWrite
import org.sjhstudio.diary.core.ui.stateInSafely
import org.sjhstudio.diary.feature.badge.BadgeToast

/** 첫 전면 광고 앞 안내 단계 */
enum class AdNotice {
    None,
    Showing,

    /** [광고 없애기]로 연 시트가 닫히길 기다림. 닫히면 광고 차례를 이음 */
    AwaitingRemoval
}

/** 저장 뒤 전면 광고 준비·띄우기. 하루 한 번은 [org.sjhstudio.diary.core.data.AdRepository]가 봄 */
interface AfterSaveAds {
    suspend fun prepare()

    /** 저장 뒤 광고 차례. 첫 안내에 답하기 전이면 광고 대신 안내 */
    suspend fun turn(): AfterSaveTurn

    /** 안내에 답한 뒤 광고. 전면 광고 차례였으면 참 */
    suspend fun show(): Boolean

    /** 안내에 답함. 그 뒤로 안내를 띄우지 않음 */
    suspend fun noticeAnswered() = Unit
}

/**
 * 앱 틀이 하던 업무 규칙(광고 차례, 리뷰 창, 화면 통계, 휴지통 되돌리기, 홈 쓰기 버튼)을 맡는 화면 모델
 * 돈과 관련된 규칙이라 화면 밖에서 시험
 */
@Suppress("TooManyFunctions") // 저장, 광고 안내, 배지 보기, 잠금이 저장 뒤 차례 하나를 함께 봄
class AppShellViewModel(
    private val entries: EntryRepository,
    plans: PlanRepository,
    private val ads: AfterSaveAds,
    private val removal: AdRemovalFlow,
    locked: Flow<Boolean>,
    showAds: Flow<Boolean> = flowOf(false),
    /** 아직 열어 보지 않은 배지가 있는지. 돌아보기 탭 점 */
    freshBadges: Flow<Boolean> = flowOf(false),
    /** 저장한 일기로 다시 세어 새로 받은 배지. 저장 뒤 배지 카드 */
    recountBadges: suspend () -> List<NewBadge> = { emptyList() },
    /** 저장 밖에서 받은 배지. 앱 틀이 토스트로 알림 */
    badgesEarnedOutsideSave: Flow<List<NewBadge>> = emptyFlow(),
    private val streaks: StreakRepository,
    private val askTracking: () -> Unit = {},
    /** 리뷰 차례면 창을 띄우고 참 */
    private val askReview: suspend () -> Boolean,
    /** 쓰기 알림·연속 알림 다시 맞추기 */
    private val refreshReminders: suspend () -> Unit = {},
    /** 알림 허용을 물을 차례면 참 */
    private val notificationAskDue: suspend () -> Boolean = { false },
    /** 알림 허용을 물었음. 그 뒤로 [notificationAskDue]가 거짓 */
    private val notificationAsked: suspend () -> Unit = {},
    badgeHintEvents: BadgeHintEvents? = null,
    private val screen: (String) -> Unit
) : ViewModel() {
    /** 일기가 있는지. 읽기 전에는 null(그동안 홈 쓰기 버튼을 숨김) */
    val hasEntries: StateFlow<Boolean?> =
        entries.months().map { it.isNotEmpty() }.stateInSafely(viewModelScope, WhileUiSubscribed, null)

    /** 확정된 요금제. 재설치 직후 스토어 답이 오기 전에는 null */
    val plan: StateFlow<Plan?> = plans.confirmed.stateInSafely(viewModelScope, SharingStarted.Eagerly, plans.confirmedNow)

    /** 광고를 보일지. 광고 자리가 새로 그려질 때 마지막 값으로 바로 그려 비었다 생기지 않게 함 */
    val showAds: StateFlow<Boolean> = showAds.stateInSafely(viewModelScope, SharingStarted.Eagerly, false)

    val freshBadges: StateFlow<Boolean> = freshBadges.stateInSafely(viewModelScope, WhileUiSubscribed, false)

    // 잠금이나 화면을 다시 만드는 사이에도 남게 띄운 뒤에 지움
    private val _badgeToasts = MutableStateFlow<List<BadgeToast>>(emptyList())

    /** 저장 밖에서 받은 배지 토스트. 앞의 것부터 띄우고 [badgeToastShown] */
    val badgeToasts: StateFlow<List<BadgeToast>> = _badgeToasts.asStateFlow()

    fun badgeToastShown(toast: BadgeToast) = _badgeToasts.update { it - toast }

    private val _adNotice = MutableStateFlow(AdNotice.None)

    internal val badgeHints = HomeBadgeHints(viewModelScope, badgeHintEvents)

    private val streakTurn = StreakNewsTurn(streaks, recountBadges, notificationAskDue, notificationAsked)

    /** 광고 차례가 끝난 뒤의 저장 소식, 기념일 카드, 기록 시트 */
    val streakNews: StreakNews = streakTurn

    // 홈이 앞에 있고 다른 시트가 없음
    private val homeClear = MutableStateFlow(false)

    init {
        viewModelScope.launchSafely {
            var next = 0L
            badgesEarnedOutsideSave.filter { it.isNotEmpty() }.collect { badges -> _badgeToasts.update { it + BadgeToast(next++, badges) } }
        }
        // 홈이 앞에 있는 동안만 카드 차례를 기다림. 저장 뒤 차례가 길어져도 홈을 떠나면 띄우지 않음
        viewModelScope.launchSafely { homeClear.collectLatest { clear -> if (clear) streakTurn.cards() } }
        // 잠기면 저장 뒤 차례를 끝냄. 잠금을 풀자마자 안내나 광고가 뜨지 않게 함
        viewModelScope.launchSafely {
            locked.filter { it }.collect { endSaveTurn() }
        }
        // 기록 이전을 지난 뒤에만 만들어지는 화면 모델이라 여기서 일기를 봄
        // 첫 값으로 앱을 열 때, 그 뒤로 저장·삭제·복원마다 알림 문구와 시각을 맞춤
        viewModelScope.launchSafely {
            // 읽지 못한 동안은 토스트 기준과 알림을 그대로 둠
            streaks.streak.filterNotNull().distinctUntilChanged().collectLatest {
                streakTurn.streakChanged(it.current)
                refreshReminders()
            }
        }
    }

    /** 광고를 볼 사람이 홈에 처음 옴. 앱 추적 허용(iOS)을 아직 묻지 않았으면 물음 */
    fun homeReady() = askTracking()

    /**
     * 위젯이나 알림을 눌러 보던 화면을 떠남. 새로 열린 화면을 시트나 광고가 덮지 않게 함
     * 닫지 않은 카드는 홈에서 다시 뜸
     */
    fun leftFromOutside() {
        endSaveTurn()
        removal.dismiss()
        streakTurn.setAside()
    }

    private fun endSaveTurn() {
        badgeHints.clear()
        turn?.cancel()
        review?.cancel()
        _adNotice.value = AdNotice.None
    }

    /** 저장 뒤 차례(첫 광고 안내, 광고, 소식). 앱 안에서 화면을 옮겨도 이어지고 잠기거나 [leftFromOutside]면 거둠 */
    private var turn: Job? = null

    /** 저장 뒤 리뷰 요청. 저장한 일기 상세를 떠나거나 잠기면 거둠 */
    private var review: Job? = null

    /** 방금 저장한 일기 상세. 그 화면을 떠나면 null */
    private var savedEntry: NavKey? = null

    /** 첫 전면 광고 앞 안내(`docs/business.md` 광고 자리) */
    val adNotice: StateFlow<AdNotice> = _adNotice.asStateFlow()

    /** 보는 화면이 바뀜. 통계에는 화면 키 이름만 */
    fun screenShown(top: NavKey) {
        screen(top.toString())
        if (top != HomeKey && top != savedEntry) badgeHints.clear()
        // 쓰는 동안 받아 둠. 저장한 순간 바로 띄워야 하고, 받아 둔 광고는 1시간이 지나면 버려짐
        if (top is WriteKey) viewModelScope.launchSafely { ads.prepare() }
        // 저장한 일기 상세를 떠나면 리뷰를 묻지 않음
        if (top != savedEntry) {
            savedEntry = null
            review?.cancel()
        }
    }

    /**
     * 일기를 저장해 작성 화면이 닫히고 [entryId] 상세가 열림. 새 일기와 수정 모두
     * 리뷰 차례면 리뷰 창, 아니면 오늘 차례인 전면 광고. 그 뒤 연속 기록 소식
     */
    fun saved(entryId: String) {
        savedEntry = EntryDetailKey(entryId)
        badgeHints.saving()
        // 차례는 하나. 앞 저장의 토스트·알림 묻기는 새 저장 소식이 대신함. 잠금이 거둘 차례도 하나로 남음
        turn?.cancel()
        review?.cancel()
        // 다음 저장이 차례를 거둬도 이번 저장의 배지는 남게 따로 돎
        val badges = viewModelScope.launchSafely { streakTurn.claimBadges() }
        turn =
            viewModelScope.launchSafely {
                streakTurn.saveTurn { afterSaveTurn(badges) }
            }
    }

    private suspend fun afterSaveTurn(badges: Job) {
        badges.join()
        var shown = false
        val asking = viewModelScope.launchSafely { shown = askReview() }
        review = asking
        asking.join()
        when {
            // 리뷰 창이 광고 자리를 씀. 기념일 카드는 겹치지 않게 홈에서(homeClear)
            shown -> afterAdTurn(card = false)

            // 묻는 사이 상세를 떠남. 떠난 화면에 광고를 띄우지 않음
            asking.isCancelled -> afterAdTurn()

            // 안내를 띄울지 읽는 동안 잠기면 띄우지 않음. 답하지 않았으니 다음 저장에 다시 뜸
            // 안내가 뜨면 답한 뒤 광고와 그 뒤 차례를 이음(confirmAdNotice, removeAdsFirst)
            // 띄우기 시작한 광고는 저장소가 끝까지 감(AdRepository.showAfterSave)
            else -> when (ads.turn()) {
                AfterSaveTurn.Notice -> _adNotice.value = AdNotice.Showing
                AfterSaveTurn.Ad -> afterAdTurn()
                AfterSaveTurn.None -> afterAdTurn(allowHint = true)
            }
        }
    }

    /**
     * 광고 자리가 끝난 뒤(리뷰 창이 썼거나, 광고가 없었거나 닫힘). 기념일이면 카드, 늘었으면 2일째부터 연속 토스트, 둘 다 아니면 저장 토스트
     * 이 광고·리뷰 차례는 본 것으로 적지 않아 다음 저장에 다시 옴
     */
    private suspend fun afterAdTurn(card: Boolean = true, allowHint: Boolean = false) {
        val announced = streakTurn.afterSave(card) {
            if (allowHint) badgeHints.savedWithoutPrompt()
        }
        if (!announced) streakTurn.show(SaveNews.Saved)
    }

    /** 홈이 앞에 있고 다른 시트가 없는지. 닿은 기념일이나 리뷰 창 때문에 미룬 배지가 있으면 카드 */
    fun homeClear(clear: Boolean) {
        homeClear.value = clear
    }

    /** 배지 카드의 [배지 보기]. 저장 뒤 차례를 끝내 배지 화면 위에 알림 허용 창이 뜨지 않음 */
    fun badgesOpened() {
        turn?.cancel()
        streakTurn.badgeCardClosed()
    }

    /** 휴지통으로 옮긴 일기 되돌리기 */
    fun restoreTrashed(id: String) {
        viewModelScope.launchWrite { entries.restore(id) }
    }

    /** 안내에서 [확인]이나 바깥. 광고를 띄움 */
    fun confirmAdNotice() {
        if (!answerNotice(next = AdNotice.None)) return
        turn =
            viewModelScope.launchSafely {
                streakTurn.saveTurn {
                    ads.show()
                    afterAdTurn()
                }
            }
    }

    /**
     * 안내에서 [광고 없애기]. 시트를 열고 시트와 보상 영상이 끝나면 광고 차례를 이음
     * 사거나 영상을 봤으면 광고 차례가 없어 뜨지 않음
     */
    fun removeAdsFirst() {
        if (!answerNotice(next = AdNotice.AwaitingRemoval)) return
        removal.open()
        turn =
            viewModelScope.launchSafely {
                removal.state.first { it.idle }
                _adNotice.value = AdNotice.None
                streakTurn.saveTurn {
                    ads.show()
                    afterAdTurn()
                }
            }
    }

    // 버튼을 눌렀을 때만 안내를 본 것으로 적음
    // 답하기 전에 잠기면 다음 저장에 다시 띄움
    private fun answerNotice(next: AdNotice): Boolean {
        if (_adNotice.value != AdNotice.Showing) return false
        _adNotice.value = next
        viewModelScope.launchSafely { ads.noticeAnswered() }
        return true
    }
}

/** 앱 틀 화면 모델 등록. 앱과 화면 시험이 함께 씀 */
val appShellModule =
    module {
        single { BadgeHintEvents(get()) }
        viewModel {
            AppRootViewModel(
                get(), get(), get(), get(), get(), get(), get(), get(), get(),
                PlusLookReset(
                    get(),
                    get()
                ),
                ListTipRule(get(), get()),
                settings = get(),
                telemetry = get()
            )
        }
        viewModel {
            val ads = get<AdRepository>()
            AppShellViewModel(
                entries = get(),
                plans = get<PlanRepository>().forPreview,
                removal = get<AdRemoval>(),
                locked = get<LockController>().appLocked,
                showAds = ads.showAds,
                badgeHintEvents = get(),
                freshBadges = get<BadgeRepository>().book.map { it?.hasNews == true },
                recountBadges = get<BadgeRepository>()::recount,
                badgesEarnedOutsideSave = get<BadgeRepository>().earnedOutsideSave,
                streaks = get(),
                askTracking = ads::askTracking,
                ads = object : AfterSaveAds {
                    override suspend fun prepare() = ads.prepareAfterSave()

                    override suspend fun turn() = ads.turnAfterSave()

                    override suspend fun show() = ads.showAfterSave()

                    override suspend fun noticeAnswered() = ads.interstitialNoticeAnswered()
                },
                askReview = get<PromptRepository>()::askReviewIfDue,
                refreshReminders = get<Reminders>()::refresh,
                notificationAskDue = get<StreakReminderRepository>()::shouldAskNotificationAfterSave,
                notificationAsked = get<StreakReminderRepository>()::markNotificationAsked,
                screen = get<Telemetry>()::screen
            )
        }
        viewModel { AdRemovalViewModel(get()) }
        viewModel { FeedbackCardViewModel(get()) }
        viewModel { UpdateCardViewModel(get()) }
        viewModel {
            val telemetry = get<Telemetry>()
            FeatureIntroViewModel(
                get(),
                get<BadgeRepository>().book.map { it?.earnedCount }
            ) { event, params -> telemetry.log(event, params) }
        }
    }

/** 잠금 화면이 앱을 덮은 동안 참 */
internal val LockController.appLocked: Flow<Boolean>
    get() = state.map { it.covered }
