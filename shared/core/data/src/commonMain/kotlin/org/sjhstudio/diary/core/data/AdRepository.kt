package org.sjhstudio.diary.core.data

import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.datastore.AdPrefs
import org.sjhstudio.diary.core.datastore.AdStore
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly

/** 일기를 저장한 뒤 전면 광고 차례 */
enum class AfterSaveTurn {
    /** 오늘 광고 차례가 아님 */
    None,

    /** 첫 광고 앞 안내 */
    Notice,

    /** 광고 차례. 띄웠거나, 못 띄웠거나, 안내할 광고가 없어 다음으로 미룸 */
    Ad
}

/**
 * 광고 SDK. 공통 코드는 이것만 봄
 * Android는 `AdMobPlayer`, iOS는 `IosAdPlayer`
 */
interface AdPlayer {
    val available: Boolean

    /** 광고 SDK를 미리 켬. 첫 광고가 늦지 않게. 화면 스레드를 막지 않고, 실패해도 던지지 않음 */
    fun warmUp() {}

    /** 앱 추적 허용(iOS ATT)을 아직 묻지 않았으면 물음. Android는 할 일 없음 */
    fun askTracking() {}

    /**
     * 전면 광고를 미리 받음
     * 저장한 순간 기다리지 않게 작성 화면을 열 때 호출
     */
    fun prepareInterstitial()

    /** 받아 둔 전면 광고가 있어 지금 띄울 수 있음 */
    suspend fun interstitialReady(): Boolean

    /**
     * 받아 둔 광고를 띄웠으면 닫힌 뒤 true
     * 광고가 화면에 나와 노출이 잡히는 순간 [onImpression] 호출(AdMob `onAdImpression`)
     */
    suspend fun showInterstitial(onImpression: () -> Unit): Boolean

    /**
     * 보상 광고를 받음. 받지 못하면 null
     * 받는 동안은 취소할 수 있고, 취소하면 띄우지 않음(시트를 닫거나 앱이 잠김)
     */
    suspend fun loadRewarded(): ReadyReward?
}

/**
 * 광고 동의(UMP 개인정보 선택). 설정의 "광고 개인정보 설정" 줄이 봄
 * Android는 `AdConsent`, iOS는 `IosAdConsent`
 */
interface AdPrivacy {
    /** 동의 창이 필요한 지역(EEA·영국·스위스)에서 한 번 답한 뒤 true. 다시 고르는 곳을 두어야 함 */
    val choicesRequired: StateFlow<Boolean>

    /** 광고를 끈 뒤에도 설정에서 동의를 바꿀 수 있는지 확인 */
    fun refreshChoices() = Unit

    /** 광고 동의를 다시 고르는 창 */
    fun showChoices(onFailed: () -> Unit)
}

/** 광고가 없는 빌드와 시험 */
object NoAdPrivacy : AdPrivacy {
    override val choicesRequired: StateFlow<Boolean> = MutableStateFlow(false)

    override fun showChoices(onFailed: () -> Unit) = onFailed()
}

/** 받아 둔 보상 광고 */
fun interface ReadyReward {
    /**
     * 띄우고 닫힐 때까지 기다림. 띄웠다 닫히면 true, 띄우지 못하면 false
     * 끝까지 보면 닫히기 전이라도 바로 [onEarned]. 닫기 전에 앱이 꺼져도 보상이 남게
     */
    suspend fun show(onEarned: () -> Unit): Boolean
}

object NoAdPlayer : AdPlayer {
    override val available = false

    override fun prepareInterstitial() = Unit

    override suspend fun interstitialReady() = false

    override suspend fun showInterstitial(onImpression: () -> Unit) = false

    override suspend fun loadRewarded(): ReadyReward? = null
}

/**
 * 전면 광고의 원격 스위치(헌법 III)
 * 두 플랫폼 모두 Firebase Remote Config의 `interstitial_enabled`를 따름
 * 값을 받지 못하면 마지막 값, 처음이면 켜짐
 */
fun interface AdSwitch {
    fun enabled(): Boolean
}

/**
 * 광고를 보일지 정하는 곳
 * 자리와 빈도 규칙은 `docs/business.md` "광고 자리"
 */
class AdRepository(
    private val plans: PlanRepository,
    private val store: AdStore,
    private val player: AdPlayer,
    private val switch: AdSwitch = AdSwitch { true },
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() }
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val rewardActive = store.prefs.transformLatest { prefs ->
        val until = prefs.rewardUntil
        if (until != null && rewarded(until)) {
            emit(true)
            delay(until - clock.now())
        }
        emit(rewarded(until))
    }

    val showAds: Flow<Boolean> =
        combine(plans.allowsAds, rewardActive) { allowed, active -> allowed && player.available && !active }
            // 기록을 읽지 못하면 덜 보이는 쪽으로 판단
            .catch { if (it is Exception) emit(false) else throw it }
            .distinctUntilChanged()

    /**
     * 광고를 볼 사용자만 앱 시작 뒤 SDK를 미리 켬. Plus 사용자는 켜지 않음
     * 오늘 전면 광고 차례가 남았으면 미리 받아 둠. 저장한 순간 바로 띄워야 해서
     */
    suspend fun warmUp() {
        orElseOnFailure(Unit) {
            if (!showAds.first()) return@orElseOnFailure
            player.warmUp()
            if (interstitialDue()) player.prepareInterstitial()
        }
    }

    /** 광고를 볼 사람이 홈에 처음 오면 앱 추적 허용을 물음. 이미 답했으면 운영체제가 다시 띄우지 않음 */
    fun askTracking() {
        if (plans.allowsAdsNow) player.askTracking()
    }

    private fun adsAllowed(prefs: AdPrefs) = player.available && !rewarded(prefs.rewardUntil)

    /** 기기 시각을 앞으로 돌려 받은 값은 믿지 않음 */
    private fun rewarded(until: Instant?): Boolean {
        val left = (until ?: return false) - clock.now()
        return left.isPositive() && left <= REWARD
    }

    private fun today(): String = currentDate(clock, timeZone()).toString()

    /** 작성 화면을 열 때 호출. 오늘 아직 안 봤으면 저장한 순간 띄울 광고를 미리 받음 */
    suspend fun prepareAfterSave() {
        orElseOnFailure(Unit) { if (interstitialDue()) player.prepareInterstitial() }
    }

    /**
     * 첫 안내에 답한 뒤 띄우는 전면 광고. [turnAfterSave]와 안내의 두 버튼이 부름
     * 하루 한 번만 띄움
     * 시각이 뒤로 가면 덜 보이는 쪽으로 판단
     * 전면 광고 차례였으면 참. 못 띄웠어도 차례였으면 참
     */
    suspend fun showAfterSave(): Boolean = onceStarted(false) {
        if (!interstitialDue()) return@onceStarted false
        // 광고가 화면에 나와 노출이 잡힌 순간 기록
        // 전면 광고 수익은 끝까지 보기가 아니라 노출로 잡혀, 그 뒤 앱이 꺼져도 같은 날 다시 띄우지 않음
        // 나오기 전에 꺼지거나 못 띄웠으면 기록하지 않아 다음 저장에 다시 띄움
        // 공간이 차 못 적어도 이 프로세스 안에서는 [AdStore]가 하루 한 번을 지킴
        // 광고 SDK가 실패해도 차례였던 사실은 그대로
        val day = today()
        orElseOnFailure(Unit) {
            coroutineScope {
                val seen = CompletableDeferred<Unit>()
                val record = launch {
                    seen.await()
                    quietly { store.interstitialShown(day) }
                }
                val shown = player.showInterstitial { seen.complete(Unit) }
                when {
                    // 노출 알림 없이 닫혀도 화면에는 나왔으니 본 것으로 기록
                    shown -> seen.complete(Unit)

                    !seen.isCompleted -> record.cancel()
                }
            }
        }
        true
    }

    /**
     * 일기를 저장해 작성 화면이 닫힐 때 호출
     * 첫 안내에 답하기 전이면 광고 대신 안내. 답한 뒤 [showAfterSave]
     * 받아 둔 광고가 없으면 안내와 광고를 함께 다음 차례로 미룸. 안내 뒤 광고가 안 나오면 안내가 사실과 다름
     * 안내 여부와 띄우기를 여기서 함께 정해, 그 사이 받기가 끝난 광고가 안내 없이 뜨지 않음
     * 기록을 읽지 못하면 안내도 광고도 없음
     */
    suspend fun turnAfterSave(): AfterSaveTurn {
        val noticed = orElseOnFailure(null) { if (interstitialDue()) store.current().interstitialNoticed else null }
        return when {
            noticed == null -> AfterSaveTurn.None
            noticed -> if (showAfterSave()) AfterSaveTurn.Ad else AfterSaveTurn.None
            orElseOnFailure(false) { player.interstitialReady() } -> AfterSaveTurn.Notice
            else -> AfterSaveTurn.Ad
        }
    }

    /**
     * 안내에서 버튼을 누름. 어느 버튼이든 다시 띄우지 않음(`docs/business.md` 광고 자리)
     * 답하기 전에 잠기거나 앱이 꺼졌으면 다음 차례에 다시 띄움
     */
    suspend fun interstitialNoticeAnswered() {
        orElseOnFailure(Unit) { store.interstitialNoticed() }
    }

    private suspend fun interstitialDue(): Boolean {
        val prefs = store.current()
        val shown = prefs.lastInterstitialDay
        val allowed = plans.allowsAdsNow && switch.enabled() && adsAllowed(prefs)
        return allowed && (shown == null || shown < today())
    }

    /** 보상 광고는 한 번에 하나. 앞서 부른 보기가 끝날 때까지 기다림 */
    private val rewardTurn = Mutex()

    /**
     * 보상 영상 보기 결과
     * 받는 동안 취소되면(시트를 닫음) 띄우지 않고 CancellationException
     * 띄운 뒤로는 화면이 다시 만들어져도 끝까지 감
     */
    suspend fun watchReward(): RewardResult = orElseOnFailure(RewardResult.NotEarned) {
        rewardTurn.withLock {
            // 앞서 누른 보기가 이미 보상을 받았으면 또 띄우지 않고 그 결과를 알림
            if (rewarded(store.prefs.first().rewardUntil)) return@withLock RewardResult.Earned
            if (!showAds.first()) return@withLock plans.unavailableReward()
            val reward = player.loadRewarded()
            if (reward == null || !showAds.first()) return@withLock plans.unavailableReward()
            withContext(NonCancellable) { reward.watch { store.rewardUntil(clock.now() + REWARD) } }
        }
    }

    private companion object {
        val REWARD = 24.hours
    }
}

/**
 * 광고가 뜨면 끝까지 기다림
 * 영상을 가로로 보고 돌아오면 화면이 다시 만들어져 부른 쪽이 먼저 끝남
 * 그때 멈추면 본 광고가 기록되지 않아 같은 날 또 뜨고, 끝까지 본 보상도 잃음
 */
private suspend fun <T> onceStarted(failed: T, block: suspend () -> T): T =
    orElseOnFailure(failed) { withContext(NonCancellable) { block() } }

/**
 * 연속 기록 공유 앞 보상 영상(스펙 016 FR-007)
 * 보상은 그 공유 한 번이라 하루 광고 없음은 적지 않음. 전면 광고 횟수와도 따로
 */
interface ShareRewards {
    /** 광고 없는 사용자이거나 받지 못하면 null이고 바로 공유. 받는 동안 화면을 떠나면 취소 */
    suspend fun load(): ReadyReward?

    /** 끝까지 봤거나 띄우지 못했으면 참. 못 띄운 광고는 못 받은 광고처럼 공유를 막지 않음 */
    suspend fun watch(reward: ReadyReward): Boolean

    /** 광고를 보지 않는 사용자(Plus·광고 제거·하루 광고 없음). 광고 제거를 산 뒤 바로 공유할지 */
    suspend fun adFree(): Boolean
}

class ShareRewardAds(private val ads: AdRepository, private val player: AdPlayer) : ShareRewards {
    override suspend fun load(): ReadyReward? = orElseOnFailure(null) {
        if (!ads.showAds.first()) null else player.loadRewarded()
    }

    override suspend fun watch(reward: ReadyReward): Boolean = orElseOnFailure(false) {
        if (!ads.showAds.first()) return@orElseOnFailure true
        withContext(NonCancellable) {
            var earned = false
            val shown = reward.show { earned = true }
            earned || !shown
        }
    }

    override suspend fun adFree(): Boolean = orElseOnFailure(false) { !ads.showAds.first() }
}

/**
 * 보상 영상 결과
 * [EarnedNotSaved]는 받았지만 공간이 차 기기에 못 적음. 이번 실행 동안은 광고 없음
 */
enum class RewardResult { Earned, EarnedNotSaved, AdFree, NotEarned }

/** 영상을 받는 동안 유료로 바뀌었으면 실패 안내 없이 닫음 */
private fun PlanRepository.unavailableReward(): RewardResult =
    if (confirmedNow?.showsAds == false) RewardResult.AdFree else RewardResult.NotEarned

/**
 * 띄우고 끝까지 본 순간 [record]로 보상을 적음. 닫기 전에 앱이 꺼져도 하루 광고 없음이 남음
 */
private suspend fun ReadyReward.watch(record: suspend () -> Unit): RewardResult = coroutineScope {
    val earned = CompletableDeferred<Unit>()
    val written = async {
        earned.await()
        orElseOnFailure(false) {
            record()
            true
        }
    }
    show { earned.complete(Unit) }
    when {
        !earned.isCompleted -> {
            written.cancel()
            RewardResult.NotEarned
        }

        written.await() -> RewardResult.Earned

        else -> RewardResult.EarnedNotSaved
    }
}
