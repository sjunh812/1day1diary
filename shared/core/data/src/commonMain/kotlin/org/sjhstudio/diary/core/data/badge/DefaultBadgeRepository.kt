package org.sjhstudio.diary.core.data.badge

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.diary.rejoiningOr
import org.sjhstudio.diary.core.database.BadgeRow
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.PhotoCountRow
import org.sjhstudio.diary.core.datastore.BadgeStore
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeEntry
import org.sjhstudio.diary.core.model.badge.BadgeRules
import org.sjhstudio.diary.core.model.badge.BadgeState
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.model.badge.TextCount
import org.sjhstudio.diary.core.model.badge.newlyAchieved
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly

/**
 * [BadgeRepository] 구현
 * 판정은 늘 일기 전체로 다시 세고, 받은 단계는 기기 기록과 합쳐 줄지 않게 함
 * 업데이트 뒤 첫 세기·복원 뒤에는 조건을 채운 날로, 그 밖에는 받은 오늘로 적음
 */
@Suppress("TooManyFunctions") // 저장소 약속과 다시 세기가 같은 잠금·받은 기록을 함께 봄
class DefaultBadgeRepository(
    private val db: Lazy<DiaryDatabase>,
    private val store: BadgeStore,
    private val today: Today,
    private val timeZone: () -> TimeZone = TimeZone::currentSystemDefault,
    /** 사용자가 사는 나라(ISO 3166). 남반구 계절과 여권 도장에 씀 */
    private val region: () -> String? = { null },
    /** 지금 켜 둔 기능(백업 연결, 자동 백업, 잠금 등). 소급과 켜는 순간 모두 이것으로 셈 */
    private val inUse: Flow<Set<Badge>> = flowOf(emptySet()),
    /** 모음·카드·탭 점이 한 번 센 결과를 나눠 보는 범위 */
    scope: CoroutineScope,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
    private val clock: Clock = Clock.System
) : BadgeRepository {
    private val entries get() = db.value.entryDao()
    private val counting = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val book: StateFlow<BadgeBook?> =
        today.date
            .flatMapLatest { day ->
                // 본문 세기는 일기가 바뀔 때만. 사진 받기·새 점 지우기로는 다시 세지 않음
                val written = entries.badgeRows().distinctUntilChanged().map { rows -> writtenOf(rows) }.flowOn(compute)
                val photos = entries.photoCounts().distinctUntilChanged().map { rows -> photosOf(rows) }
                combine(written, photos, store.state) { list, counts, state -> Triple(withPhotos(list, counts), state, day) }
            }
            // 일기가 잇달아 바뀌면 하던 판정을 버리고 마지막 것만 셈
            // 지난 일기로 처음 세기 전에는 받은 배지가 없는 것처럼 보여 내지 않음
            .mapLatest { (list, state, day) -> if (state.retroDone) book(evaluate(list, state, day), state) else null }
            .flowOn(compute)
            .rejoiningOr<BadgeBook?>(null)
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_SHARING_MS), null)

    override suspend fun recount(): List<NewBadge> = orElseOnFailure(emptyList()) { counting.withLock { count() } }

    // 들어오는 중에 앱 복귀·설정 켜기로 도는 세기가 지난 배지를 오늘 받은 것으로 적지 않게 같은 잠금 안에서 셈
    // 세기 전에 앱이 꺼져도 다음 세기가 지난 일기로 셈. 배지 기록을 못 써도 복원은 이어감
    override suspend fun restoring(write: suspend () -> Unit) = counting.withLock {
        quietly { store.pastArrived() }
        try {
            write()
        } finally {
            withContext(NonCancellable) { quietly { count(arrived = true) } }
        }
    }

    /**
     * [counting] 안에서. 지난 일기를 아직 세지 않았으면 조건을 채운 날로 적고 알리지 않음
     * [arrived]는 방금 들어온 지난 일기를 셀 때. 표시를 못 적었어도 조용히 셈
     */
    private suspend fun count(arrived: Boolean = false): List<NewBadge> = withContext(compute) {
        val day = today.read()
        val on = inUse.first().mapTo(mutableSetOf()) { it.id } - store.current().progress.used
        if (on.isNotEmpty()) store.used(on)
        val state = store.current()
        val written = withPhotos(writtenOf(entries.badgeRows().first()), photosOf(entries.photoCounts().first()))
        val statuses = evaluate(written, state, day)
        val past = arrived || state.pastPending
        val quiet = past || !state.retroDone
        val gained = mutableMapOf<String, List<LocalDate>>()
        val news = mutableListOf<NewBadge>()
        for (status in statuses) {
            val gain = status.gain(state.earned[status.badge.id].orEmpty(), past = past, quiet = quiet, day = day) ?: continue
            gained[status.badge.id] = gain.days
            if (gain.added.isNotEmpty()) news += NewBadge(status.badge, gain.days.size, gain.added.last(), status.flipped)
        }
        if (gained.isNotEmpty()) store.earn(gained, fresh = news.mapTo(mutableSetOf()) { it.badge.id })
        if (!state.retroDone) store.retroDone()
        if (state.pastPending) store.pastCounted()
        if (quiet) emptyList() else news
    }

    /** 배지 하나에서 적을 날. 바뀐 게 없으면 null */
    private fun BadgeStatus.gain(had: List<LocalDate>, past: Boolean, quiet: Boolean, day: LocalDate): BadgeGain? {
        // 반복 배지는 해가 곧 이름이라 조건을 채운 날로 적음. 오늘로 적으면 그 해와 겹침
        val added = badge.newlyAchieved(had, achieved).map { if (quiet || badge.repeating) it else day }
        // 들어온 지난 일기가 더 일찍 조건을 채웠으면 받은 날도 그날로. 적을 때 이른 날을 남김
        val earlier = past && achieved.zip(had).any { (met, kept) -> met < kept }
        if (added.isEmpty() && !earlier) return null
        return BadgeGain(days = if (past) achieved else had + added, added = added)
    }

    override suspend fun eligibleHint(candidates: List<BadgeView>): BadgeView? = orElseOnFailure(null) {
        store.eligibleHint(candidates, clock.now() - HINT_WINDOW)
    }

    override suspend fun hintShown(view: BadgeView) = quietly { store.hintShown(view, clock.now()) }

    override suspend fun seen(badge: Badge) = quietly { store.seen(badge.id) }

    override suspend fun collectionOpened() = quietly { store.noticed() }

    private val _earnedOutsideSave =
        MutableSharedFlow<List<NewBadge>>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val earnedOutsideSave: Flow<List<NewBadge>> = _earnedOutsideSave.asSharedFlow()

    override suspend fun openedFromSearch() = announceIfProgressed { store.openedFromSearch(today.read()) }

    override suspend fun themeColorUsed(id: String) = announceIfProgressed { store.themeColorUsed(id) }

    override suspend fun used(badge: Badge) = announceIfProgressed { store.used(setOf(badge.id)) }

    // 앱을 열 때의 상태는 시작 세기가 셈. 그 뒤 바꾸는 순간만 알림
    // 즐겨찾기는 홈·달력·상세 어디서 바꿔도 같은 길로
    override suspend fun watchOutsideSave() = merge(
        inUse.distinctUntilChanged().drop(1),
        entries.favoriteCount().distinctUntilChanged().drop(1)
    ).collect { announce() }

    /** 진행이 늘었을 때만 다시 세어 알림. 이미 센 동작마다 일기 전체를 다시 읽지 않게 함 */
    private suspend fun announceIfProgressed(write: suspend () -> Unit) {
        val before = orElseOnFailure(null) { store.current().progress }
        quietly { write() }
        if (orElseOnFailure(before) { store.current().progress } != before) announce()
    }

    /** 다시 세어 받은 배지를 알림 */
    private suspend fun announce() {
        val news = recount()
        if (news.isNotEmpty()) _earnedOutsideSave.emit(news)
    }

    override suspend fun editSaved() = quietly { store.editSaved() }

    override suspend fun placeCountry(countryCode: String?) = quietly {
        val home = region()
        if (countryCode != null && home != null && !countryCode.equals(home, ignoreCase = true)) store.abroad()
    }

    override suspend fun backup(): BadgeBackup? = orElseOnFailure(null) {
        val state = store.current()
        BadgeBackup(state.earned, state.progress)
    }

    override suspend fun mergeBackup(backup: BadgeBackup) = quietly {
        // 모르는 id는 앞으로 나올 배지일 수 있어 그대로 둠
        store.mergeBackup(backup.earned, backup.progress)
    }

    private fun writtenOf(rows: List<BadgeRow>): List<Pair<String, BadgeEntry>> {
        val zone = timeZone()
        return rows.mapNotNull { row -> row.toEntry(zone)?.let { row.id to it } }
    }

    private fun photosOf(rows: List<PhotoCountRow>): Map<String, Int> = rows.associate { it.entryId to it.count }

    private fun withPhotos(written: List<Pair<String, BadgeEntry>>, photos: Map<String, Int>): List<BadgeEntry> =
        written.map { (id, entry) -> photos[id]?.let { entry.copy(photoCount = it) } ?: entry }

    private fun evaluate(entries: List<BadgeEntry>, state: BadgeState, day: LocalDate): List<BadgeStatus> =
        BadgeRules.evaluate(entries, state.progress, day, southern = region()?.uppercase() in SOUTHERN)

    private fun book(statuses: List<BadgeStatus>, state: BadgeState): BadgeBook {
        val badges = statuses.map { status ->
            val stored = status.badge.known(state.earned[status.badge.id].orEmpty())
            BadgeView(status, stored, fresh = status.badge.id in state.fresh)
        }.filter { it.earned || !it.badge.shownOnceEarned }
        return BadgeBook(badges, hasNews = badges.any { it.fresh && it.badge.id !in state.noticed })
    }

    private fun BadgeRow.toEntry(zone: TimeZone): BadgeEntry? {
        val day = LocalDate.Formats.ISO.parseOrNull(date) ?: return null
        return BadgeEntry(
            date = day,
            written = Instant.fromEpochMilliseconds(createdAt).toLocalDateTime(zone),
            mood = Mood.fromId(mood),
            weather = Weather.fromId(weather),
            placeName = placeName,
            isFavorite = isFavorite,
            photoCount = 0,
            text = TextCount.of(plainText, highlighted),
            isLegacy = legacy
        )
    }

    private companion object {
        val HINT_WINDOW = 7.days
        const val STOP_SHARING_MS = 5_000L

        /** 계절을 뒤집는 나라. 땅 대부분이 남위 10도 아래(브라질 포함). 더 가까운 적도 나라는 그대로 */
        val SOUTHERN = setOf(
            // 남아메리카
            "AR", "BO", "BR", "CL", "PE", "PY", "UY",
            // 아프리카
            "AO", "BW", "KM", "LS", "MG", "MU", "MW", "MZ", "NA", "RE", "SZ", "YT", "ZA", "ZM", "ZW",
            // 오세아니아
            "AS", "AU", "CK", "FJ", "NC", "NU", "NZ", "PF", "TO", "VU", "WF", "WS"
        )
    }
}

/** 세기 한 번에 배지 하나에 적을 날([days])과 새로 받은 날([added]) */
private class BadgeGain(val days: List<LocalDate>, val added: List<LocalDate>)
