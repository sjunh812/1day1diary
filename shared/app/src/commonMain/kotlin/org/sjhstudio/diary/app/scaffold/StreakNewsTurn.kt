package org.sjhstudio.diary.app.scaffold

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.StreakArt

/** 저장 뒤 앱 틀이 띄울 소식. 앱 틀이 닫을 때까지 남아 회전해도 다시 뜸 */
sealed interface SaveNews {
    /** "저장했어요". 연속 토스트도 기념일 카드도 없는 저장 */
    data object Saved : SaveNews

    /**
     * "🔥 N일째 일기를 썼어요". 저장 토스트를 대신함
     * [hardDay]면 3일째에도 작심삼일 농담 없이 기본 문구
     */
    data class Streak(val days: Int, val hardDay: Boolean = false) : SaveNews

    /** "🌱 오늘부터 다시 1일째예요". 끊긴 뒤 처음 쓴 날, 저장 토스트를 대신함 */
    data object Restart : SaveNews

    /** 연속 토스트·카드·기록 시트가 닫힌 뒤 알림 허용을 한 번 물음(스펙 016 US4.4) */
    data object AskNotification : SaveNews
}

/** 띄운 소식. 같은 소식이 이어져도 앱 틀이 새 소식으로 보고 [id]로 닫음 */
data class ShownNews(val id: Long, val news: SaveNews)

/**
 * 띄운 기념일 카드. 그림을 못 읽었으면 [art]가 null
 * [hardDay]는 그날 힘든 기분. 한 줄을 차분한 문구로
 */
data class AnniversaryCardState(val anniversary: Anniversary, val art: StreakArt?, val hardDay: Boolean = false)

/** 앱 틀이 띄우고 닫는 저장 뒤 소식, 기념일 카드, 기록 시트 */
interface StreakNews {
    /** 지금 띄울 소식. 토스트를 닫거나 알림 허용 창을 띄우면 [newsClosed] */
    val news: StateFlow<ShownNews?>

    /** 기념일 카드. 닫을 때까지 두어 회전하거나 공유 화면에서 돌아와도 남음 */
    val card: StateFlow<AnniversaryCardState?>

    /** 기록 시트. 홈 칩과 연속 토스트의 [기록 보기]가 엶. 닫을 때까지 두어 공유 화면에서 돌아오면 다시 보임 */
    val sheet: StateFlow<Boolean>

    /**
     * [id] 소식이 아직 떠 있을 때만 내림. 늦게 닫힌 앞 토스트가 새 소식을 내리지 않게
     * [openSheet]는 연속 토스트의 [기록 보기]
     */
    fun newsClosed(id: Long, openSheet: Boolean = false)

    /** 카드의 [확인]·바깥 */
    fun cardClosed()

    fun openSheet()

    fun sheetClosed()
}

/** 연속 토스트는 2일째부터(스펙 016 FR-004) */
private const val TOAST_FROM = 2

/**
 * 저장 뒤 소식 차례(스펙 016 US2·US3)
 * 기념일이면 카드, 이번 저장으로 늘었으면 연속 토스트. 둘 다 아니면 앱 틀 화면 모델이 저장 토스트를 띄움
 * 카드나 연속 토스트를 띄웠으면 닫힌 뒤 알림 허용을 한 번 물음
 */
internal class StreakNewsTurn(
    private val streaks: StreakRepository,
    private val notificationAskDue: suspend () -> Boolean,
    private val notificationAsked: suspend () -> Unit
) : StreakNews {
    private val _news = MutableStateFlow<ShownNews?>(null)

    override val news: StateFlow<ShownNews?> = _news.asStateFlow()

    private var nextNewsId = 0L

    // 저장이 이어져도 소식은 하나씩
    private val newsLock = Mutex()

    private val _card = MutableStateFlow<AnniversaryCardState?>(null)

    override val card: StateFlow<AnniversaryCardState?> = _card.asStateFlow()

    // 저장 뒤와 홈 열기가 함께 읽어도 카드는 한 번
    private val cardLock = Mutex()

    private val _sheet = MutableStateFlow(false)

    override val sheet: StateFlow<Boolean> = _sheet.asStateFlow()

    // 토스트로 알린 연속 일수. 지난 일기를 고쳐 저장하면 늘지 않아 다시 띄우지 않음
    private var announced: Int? = null

    /** 연속 일수가 바뀜. 처음 읽은 값과 줄어든 값(지우기·자정)을 기준으로 둠 */
    fun streakChanged(current: Int) {
        announced = announced?.coerceAtMost(current) ?: current
    }

    /** 저장 뒤 카드나 연속 토스트를 띄우고, 닫히면 알림 허용을 물음. 둘 다 없으면 거짓. [withCard]가 거짓이면 카드는 홈에서 */
    suspend fun afterSave(withCard: Boolean = true): Boolean {
        // 카드를 띄워도 알린 일수는 먼저 올림. 카드가 떠 있는 동안 잠겨도 뒤에 고쳐 저장할 때 토스트가 뜨지 않게
        val grown = grownNews()
        val card = withCard && anniversary()
        if (!card) {
            show(grown ?: return false)
        }
        askNotification()
        return true
    }

    // 이번 저장으로 늘었으면 띄울 토스트. 2일째부터는 날수, 끊긴 뒤 다시 1일째면 새 출발
    private suspend fun grownNews(): SaveNews? {
        // 읽지 못하면 연속 소식 없이 저장 토스트
        val streak = streaks.streak.first() ?: return null
        val grew = streak.current > (announced ?: 0)
        announced = maxOf(announced ?: 0, streak.current)
        return when {
            !grew || !streak.writtenToday -> null
            streak.current >= TOAST_FROM -> SaveNews.Streak(streak.current, streaks.lastDayHard())
            streak.brokenBefore -> SaveNews.Restart
            else -> null
        }
    }

    /** 소식을 띄우고 앱 틀이 닫을 때까지 기다림. 잠겨 차례를 거두면 소식도 내림 */
    suspend fun show(news: SaveNews) {
        newsLock.withLock {
            val shown = ShownNews(nextNewsId++, news)
            _news.value = shown
            try {
                _news.first { it != shown }
            } finally {
                _news.compareAndSet(shown, null)
            }
        }
    }

    override fun newsClosed(id: Long, openSheet: Boolean) {
        // 시트를 먼저 열어 알림 허용 묻기가 시트가 닫힐 때까지 기다리게 함
        if (openSheet) _sheet.value = true
        _news.update { shown -> shown.takeUnless { it?.id == id } }
    }

    /** 띄울 기념일이 있으면 카드를 띄우고 닫힐 때까지 기다림 */
    suspend fun anniversary(): Boolean {
        val shown =
            cardLock.withLock {
                if (_card.value != null) return@withLock false
                val anniversary = streaks.anniversary() ?: return@withLock false
                // 그림을 읽고 띄운 뒤에 본 것으로 적음. 읽는 사이 거두면 다음에 다시 뜸
                _card.value = AnniversaryCardState(anniversary, streaks.art(anniversary), streaks.lastDayHard())
                // 띄운 카드는 차례를 거둬도 본 것으로 남김
                withContext(NonCancellable) { streaks.markShown(anniversary) }
                true
            }
        if (shown) _card.first { it == null }
        return shown
    }

    override fun cardClosed() {
        _card.value = null
    }

    override fun openSheet() {
        _sheet.value = true
    }

    override fun sheetClosed() {
        _sheet.value = false
    }

    // 토스트의 [기록 보기]로 연 시트가 닫힌 뒤에 물음
    // 물은 것은 허용 창을 띄운 뒤에 적음. 그 전에 잠기거나 앱이 꺼지면 다음에 연속 토스트나 카드가 뜨는 저장에 다시 물음
    private suspend fun askNotification() {
        _sheet.first { !it }
        if (!notificationAskDue()) return
        show(SaveNews.AskNotification)
        notificationAsked()
    }
}
