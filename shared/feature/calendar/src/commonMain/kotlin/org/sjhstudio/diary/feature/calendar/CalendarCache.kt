package org.sjhstudio.diary.feature.calendar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 읽어 둔 달의 기분과 날마다의 일기
 * 없으면 달을 넘기거나 날을 누를 때마다 비었다 채워지며 깜빡임
 * [firstPick]은 그 달로 넘기면 골라지는 날
 */
internal class CalendarCache(
    private val entries: EntryRepository,
    private val scope: CoroutineScope,
    private val selected: StateFlow<LocalDate?>,
    private val firstPick: (YearMonth) -> LocalDate
) {
    private val months = mutableMapOf<YearMonth, Month>()
    private val dayRows = HashMap<LocalDate, List<EntryRow>>()
    private var prefetchJob: Job? = null

    init {
        scope.launchSafely { selected.map { it?.yearMonth }.distinctUntilChanged().collect { prefetch() } }
    }

    private inner class Month(val month: YearMonth) {
        val job = SupervisorJob(scope.coroutineContext[Job])
        var active = false
            private set
        private val sharing = SharingStarted { subscribers ->
            WhileUiSubscribed.command(subscribers).onEach { command ->
                active = command == SharingCommand.START
                if (!active) trim()
            }
        }

        /** 일기가 있는 날. 아직 읽지 않았으면 null */
        var days: Set<LocalDate>? = null
            private set
        val moods = entries.month(month)
            .onEach { map ->
                days = map.keys
                // 이 달 일기가 바뀌어 미리 읽은 것을 버리고 다시 읽음
                dayRows.keys.removeAll { it.yearMonth == month }
                prefetch()
            }
            .stateInSafely(scope + job, sharing, emptyMap())
    }

    /** 달의 기분. 읽은 달은 값을 들고 있어 달·탭을 옮겼다 와도 얼굴이 사라졌다 나타나지 않음 */
    fun moods(month: YearMonth): StateFlow<Map<LocalDate, DayMood>> {
        val cached = months.remove(month) ?: Month(month)
        months[month] = cached
        trim()
        return cached.moods
    }

    /** 옆 달 칸까지 다섯 달과 앞뒤로 한 달씩 유지. 아직 화면에서 보고 있는 달은 남김 */
    private fun trim() {
        if (months.size <= MONTH_CACHE_SIZE) return
        val old = months.values.take(months.size - MONTH_CACHE_SIZE)
        for (cached in old) {
            if (cached.active || cached.month == selected.value?.yearMonth) continue
            months.remove(cached.month)
            cached.job.cancel()
        }
    }

    fun keep(date: LocalDate, rows: List<EntryRow>) {
        dayRows[date] = rows
    }

    /** 미리 아는 그날 일기. 다 읽은 달에 없는 날은 빈 날이고, 모르면 null */
    fun rows(date: LocalDate): List<EntryRow>? =
        dayRows[date] ?: if (months[date.yearMonth]?.days?.contains(date) == false) emptyList() else null

    /**
     * 고른 달 격자에 보이는 날과 옆 달로 넘기면 골라질 날을 미리 읽음
     * 읽어 둔 일기는 바로 앞뒤 달까지만 남김
     * 고른 달이나 일기가 바뀌면 미리 읽던 작업을 멈추고 다시 고름
     */
    private fun prefetch() {
        prefetchJob?.cancel()
        val month = selected.value?.yearMonth ?: return
        val near = listOf(month, month.minusMonth(), month.plusMonth())
        dayRows.keys.retainAll { it.yearMonth in near }
        val days = near.map(firstPick) + monthCells(month)
        prefetchJob = scope.launchSafely {
            for (date in days) {
                if (date !in dayRows && months[date.yearMonth]?.days?.contains(date) == true) dayRows[date] = entries.day(date).first()
            }
        }
    }
}

private const val MONTH_CACHE_SIZE = 7
