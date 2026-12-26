package org.sjhstudio.diary.feature.badge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/** 배지 상세. 같은 묶음 배지와 1년 뒤 같은 날의 작년 일기를 함께 봄 */
data class BadgeDetailState(val book: BadgeBook, val badge: Badge, val lastYear: EntryRow?)

class BadgeDetailViewModel(private val badge: Badge, private val badges: BadgeRepository, private val entries: EntryRepository) :
    ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lastYear: Flow<EntryRow?> =
        if (badge != Badge.SAME_DAY_LAST_YEAR) {
            flowOf(null)
        } else {
            badges.book
                .map { book -> book?.get(badge)?.achieved?.firstOrNull() }
                .distinctUntilChanged()
                .flatMapLatest { day: LocalDate? ->
                    if (day == null) flowOf(null) else entryOf(day.minus(DatePeriod(years = 1)))
                }
        }

    val state: StateFlow<BadgeDetailState?> =
        combine(badges.book, lastYear) { book, row -> book?.let { BadgeDetailState(it, badge, row) } }
            .stateInSafely(viewModelScope, WhileUiSubscribed, null)

    /** 작년 일기를 읽지 못하면 그 줄만 빼고 배지는 보임 */
    private fun entryOf(day: LocalDate): Flow<EntryRow?> =
        entries.day(day).map { it.firstOrNull() }.catch { if (it is Exception) emit(null) else throw it }

    init {
        // 열어 본 배지는 새 점을 지움
        viewModelScope.launchSafely { badges.seen(badge) }
    }
}
