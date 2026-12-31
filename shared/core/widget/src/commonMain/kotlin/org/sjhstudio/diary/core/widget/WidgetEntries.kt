package org.sjhstudio.diary.core.widget

import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.diary.toShownEntries
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryDao
import org.sjhstudio.diary.core.model.orElseOnFailure

/** 위젯을 누른 뒤 앱이 열 일기. 위젯이 그려진 뒤 지우거나 새로 썼을 수 있어 누른 때 다시 찾음 */
interface WidgetEntries {
    /** 오늘을 대표하는 일기 */
    suspend fun today(): String?

    /** 지난 오늘([memoryDay])을 대표하는 일기 */
    suspend fun memory(): String?

    suspend fun exists(id: String): Boolean
}

/** 읽지 못하면 없는 것으로 봄 */
class DefaultWidgetEntries(private val db: Lazy<DiaryDatabase>, private val today: Today) : WidgetEntries {
    override suspend fun today(): String? = shownOn(today.read())

    override suspend fun memory(): String? = orElseOnFailure(null) {
        val day = today.read()
        day.memoryDay(writtenDays(db.value.entryDao(), day))?.let { shownOn(it) }
    }

    override suspend fun exists(id: String): Boolean = orElseOnFailure(false) { db.value.entryDao().observeVisible(id).first() != null }

    private suspend fun shownOn(day: LocalDate): String? = orElseOnFailure(null) {
        toShownEntries(db.value.entryDao().dayMoods(day.toString(), day.toString()).first())[day]?.id
    }
}

/** 오래된 날부터 */
internal suspend fun writtenDays(entries: EntryDao, until: LocalDate): List<LocalDate> =
    entries.writtenDates(until.toString()).first().mapNotNull(LocalDate.Formats.ISO::parseOrNull)

/**
 * 같은 날짜에 쓴 일기가 있는 가장 가까운 해. [written]은 오래된 날부터
 * 2월 29일은 평년이면 2월 28일을 봄
 */
internal fun LocalDate.memoryDay(written: List<LocalDate>): LocalDate? {
    val oldest = written.firstOrNull() ?: return null
    return (1..year - oldest.year).firstNotNullOfOrNull { years ->
        minus(DatePeriod(years = years)).takeIf { written.binarySearch(it) >= 0 }
    }
}
