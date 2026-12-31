package org.sjhstudio.diary.core.widget

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.widget.resources.Res

/** 내 일기 대신 보이는 견본. 일기는 한 글자도 들어가지 않음 */
class WidgetSample internal constructor(
    /** 며칠 쓴 뒤의 하루 */
    internal val day: WidgetDay,
    /** 오늘 기분을 고르기 전과 뒤 */
    internal val before: WidgetToday.Before,
    internal val written: WidgetToday.Written,
    internal val memory: WidgetMemory.Entry,
    internal val moods: List<WidgetMoodName>,
    internal val more: String
) {
    /** 위젯을 고르는 시스템 화면에 보임. 오늘은 기분을 고르는 모습 */
    internal val chooser: WidgetDay get() = day.copy(today = before)
}

/** 지난 오늘 견본에 넣는 사진(JPEG) */
suspend fun widgetSamplePhoto(): ByteArray = Res.readBytes("drawable/widget_sample_photo.jpg")

internal suspend fun widgetSample(words: WidgetWords): WidgetSample {
    val written = WidgetDayBuilder(sampleDiary(words.sampleText, SAMPLE_MOODS), words, locked = false).build(SAMPLE_DAY)
    val before = WidgetDayBuilder(sampleDiary(words.sampleText, SAMPLE_MOODS.dropLast(1)), words, locked = false).build(SAMPLE_DAY)
    return WidgetSample(
        day = written,
        before = before.today as WidgetToday.Before,
        written = written.today as WidgetToday.Written,
        memory = written.memory as WidgetMemory.Entry,
        moods = words.moodNames(),
        more = words.more
    )
}

/** [moods]는 달의 첫날부터 */
private fun sampleDiary(text: String, moods: List<Mood?>): WidgetDiary {
    val first = SAMPLE_DAY.minus(DatePeriod(days = SAMPLE_DAY.day - 1))
    val days = moods.mapIndexedNotNull { index, mood -> mood?.let { first.plus(DatePeriod(days = index)) to it } }.toMap()
    val yearAgo = SAMPLE_DAY.minus(DatePeriod(years = 1))
    return WidgetDiary(
        writtenDays = listOf(yearAgo) + days.keys,
        moods = days.mapValues { (date, mood) -> DayMood(date, mood, count = 1) },
        shown = (days + (yearAgo to Mood.PROUD)).mapValues { (date, mood) -> DayEntry(date.toString(), mood) },
        details = mapOf(yearAgo.toString() to WidgetEntry(text, photo = null))
    )
}

/** `docs/design.md`의 견본과 같은 날 */
private val SAMPLE_DAY = LocalDate(2026, 10, 31)

/** 1일부터 31일까지. 마지막 닷새는 이어 씀 */
private val SAMPLE_MOODS: List<Mood?> =
    listOf(
        listOf(Mood.CALM, Mood.GOOD, null),
        listOf(Mood.LAUGH, Mood.TIRED, null, Mood.GOOD, Mood.PROUD, null, Mood.EXCITED),
        listOf(Mood.GOOD, null, Mood.SAD, Mood.CALM, null, null, Mood.GOOD),
        listOf(null, Mood.TIRED, Mood.GOOD, null, Mood.COOL, Mood.LAUGH, null),
        listOf(Mood.GOOD, null, Mood.TIRED, Mood.COOL, Mood.SAD, Mood.LAUGH, Mood.GOOD)
    ).flatten()
