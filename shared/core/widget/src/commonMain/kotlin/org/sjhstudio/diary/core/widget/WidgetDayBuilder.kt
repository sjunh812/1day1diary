package org.sjhstudio.diary.core.widget

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.STREAK_SHOWN_FROM
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.mostFrequent
import org.sjhstudio.diary.core.model.recentDays
import org.sjhstudio.diary.core.model.takeWhole

/**
 * 위젯에 보일 일기 한 편의 내용
 * [photo]는 원본 자리라 그리거나 옮기는 쪽이 [WIDGET_PHOTO_SIDE]로 줄임
 */
internal class WidgetEntry(val text: String, val photo: String?)

/** 위젯 사진의 긴 변. 휴대폰의 사진 칸은 한 변이 510~770px이고, 가로세로 비가 16:9인 사진도 짧은 변이 720px이라 거의 키우지 않음 */
const val WIDGET_PHOTO_SIDE = 1280

/** 위젯을 만들 때 읽은 일기 */
internal class WidgetDiary(
    /** 쓴 날. 앞날짜도 들어 있고 그날이 와야 셈 */
    val writtenDays: List<LocalDate>,
    val moods: Map<LocalDate, DayMood>,
    /** 그날을 대표하는 일기([org.sjhstudio.diary.core.data.diary.toShownEntries]) */
    val shown: Map<LocalDate, DayEntry>,
    /** 지난 오늘에 보일 일기의 내용 */
    val details: Map<String, WidgetEntry>
)

/**
 * 날짜 하나의 네 위젯을 만듦. 세는 규칙은 앱과 같은 함수를 씀
 * 앱 잠금([locked])이면 기분, 글, 사진, 일기 id를 처음부터 넣지 않음
 */
internal class WidgetDayBuilder(private val diary: WidgetDiary, private val words: WidgetWords, private val locked: Boolean) {
    suspend fun build(day: LocalDate): WidgetDay {
        val recent =
            recentDays(day, diary.shown).map { recent ->
                cell(if (recent.date == day) words.today else words.dates.weekdayShort(recent.date), recent.date, day)
            }
        return WidgetDay(day, today(day, recent), streak(day, recent), month(day), memory(day))
    }

    private fun today(day: LocalDate, recent: List<WidgetCell>): WidgetToday {
        val date = words.dates.dayWithWeekday(day)
        val entry =
            diary.shown[day]
                ?: return WidgetToday.Before(words.todayTitle, date, words.todayQuestion, speech(words.todayUnwritten, words.todayTitle))
        val mood = entry.mood.takeUnless { locked }
        val sentence = mood?.let(words.todayMoods::getValue) ?: words.todayWritten
        return WidgetToday.Written(
            title = mood?.let(words::mood) ?: words.todayWritten,
            date = date,
            shortDate = words.dates.monthDay(day),
            mood = mood,
            sentence = sentence,
            days = recent,
            speech = sentence
        )
    }

    private suspend fun streak(day: LocalDate, recent: List<WidgetCell>): WidgetStreak {
        val streak = Streak.of(diary.writtenDays, day)
        val written = if (streak.writtenToday) words.todayWritten else words.todayUnwritten
        val count = entriesIn(day.yearMonth())
        return when {
            streak.current >= STREAK_SHOWN_FROM -> {
                val headline = words.streakDays(streak.current)
                WidgetStreak(
                    headline = headline,
                    lit = streak.writtenToday,
                    caption = if (streak.writtenToday) words.streakTitle else words.streakNext(streak.current + 1),
                    days = recent,
                    speech = speech(words.streakTitle, headline, written)
                )
            }

            count > 0 -> {
                val headline = words.entries(count)
                WidgetStreak(headline, caption = words.streakMonth, days = recent, speech = speech(words.streakMonth, headline, written))
            }

            else -> WidgetStreak(caption = words.streakGuide, days = recent, speech = speech(words.streakTitle, words.streakGuide))
        }
    }

    private suspend fun month(day: LocalDate): WidgetMonth {
        val month = day.yearMonth()
        val first = month.onDay(1)
        val title = words.dates.month(first)
        val count = entriesIn(month)
        val moods = if (locked) emptyList() else daysOf(month).flatMap { diary.moods[it]?.moods.orEmpty() }
        val top = moods.mostFrequent()?.let { most -> WidgetTopMood(most, words.mood(most), words.entries(moods.count { it == most })) }
        val counted = if (count > 0) words.entries(count) else null
        val note = words.monthEmpty.takeIf { count == 0 }
        return WidgetMonth(
            title = title,
            shortTitle = words.dates.monthShort(first),
            count = counted,
            top = top,
            note = note,
            weekdays = (0 until DAYS_IN_WEEK).map { words.dates.weekdayShort(SUNDAY.plus(DatePeriod(days = it))) },
            leading = first.dayOfWeek.isoDayNumber % DAYS_IN_WEEK,
            days = daysOf(month).map { cell(it.day.toString(), it, day) },
            speech = speech(title, counted, top?.let { "${it.name} ${it.count}" }, note)
        )
    }

    private suspend fun memory(day: LocalDate): WidgetMemory {
        val date = day.memoryDay(diary.writtenDays)
        val entry = diary.shown[date]
        return when {
            date == null || entry == null -> WidgetMemory.None(
                words.memoryTitle,
                words.dates.monthDay(day),
                words.memoryNone,
                speech(words.memoryTitle, words.memoryNone)
            )

            else -> memory(words.memoryYears(day.year - date.year), date, entry)
        }
    }

    private fun memory(title: String, date: LocalDate, entry: DayEntry): WidgetMemory {
        if (locked) return WidgetMemory.Hidden(title, words.memoryHidden, speech(title, words.memoryHidden))
        val detail = diary.details[entry.id]
        val text = detail?.preview()
        val written = words.dates.fullDate(date)
        return WidgetMemory.Entry(
            title = title,
            date = written,
            shortDate = words.dates.monthDay(date),
            entry = entry.id,
            mood = entry.mood,
            text = text,
            photo = detail?.photo,
            speech = speech(title, written, entry.mood?.let(words::mood), text)
        )
    }

    private fun cell(label: String, date: LocalDate, today: LocalDate): WidgetCell {
        val entry = diary.shown[date]
        return when {
            entry == null -> WidgetCell(label, if (date == today) WidgetCellState.TODAY else WidgetCellState.EMPTY)
            locked || entry.mood == null -> WidgetCell(label, WidgetCellState.WRITTEN)
            else -> WidgetCell(label, WidgetCellState.MOOD, entry.mood)
        }
    }

    private fun entriesIn(month: YearMonth): Int = daysOf(month).sumOf { diary.moods[it]?.count ?: 0 }

    private fun daysOf(month: YearMonth): List<LocalDate> = (1..month.numberOfDays).map(month::onDay)
}

/** 위젯에 적는 순서. 다섯 개씩 끊어 보임 */
internal val WIDGET_MOODS: List<Mood> =
    listOf(
        Mood.GOOD,
        Mood.LAUGH,
        Mood.CALM,
        Mood.TIRED,
        Mood.SAD,
        Mood.EXCITED,
        Mood.PROUD,
        Mood.ANGRY,
        Mood.ANNOYED,
        Mood.ANXIOUS,
        Mood.BAD,
        Mood.SICK,
        Mood.COOL,
        Mood.MEH,
        Mood.BORED
    )

/** 글자 수로 자르면 위젯이 넘친 줄 모르니 "…"를 붙여 둠 */
private fun WidgetEntry.preview(): String? {
    val line = text.replace(BREAKS, " ").trim().ifEmpty { return null }
    return if (line.length > PREVIEW_CHARS) line.takeWhole(PREVIEW_CHARS).trimEnd() + "…" else line
}

private fun speech(vararg parts: String?): String = parts.filterNotNull().joinToString(", ")

internal fun LocalDate.yearMonth(): YearMonth = YearMonth(year, month.number)

/** 글자가 좁은 언어도 가장 큰 칸의 다섯 줄을 채움 */
private const val PREVIEW_CHARS = 200

/** 줄바꿈을 줄이기 전에 읽어 둘 글자. 빈 줄이 많아도 앞부분이 모자라지 않게 */
internal const val PREVIEW_SOURCE_CHARS = 400
private val BREAKS = Regex("[\\s\u00A0\u3000\u2028\u2029\u0085]+")

/** 요일 이름을 읽을 아무 일요일 */
private val SUNDAY = LocalDate(2026, 11, 1).also { check(it.dayOfWeek == DayOfWeek.SUNDAY) }
