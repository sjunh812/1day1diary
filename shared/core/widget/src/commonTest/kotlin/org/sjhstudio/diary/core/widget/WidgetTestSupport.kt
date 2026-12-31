package org.sjhstudio.diary.core.widget

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.DayMood
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.ShownMoodLook

internal fun day(text: String): LocalDate = LocalDate.parse(text)

/** 하루에 한 편씩. 기분을 여럿 주면 그날 여러 편 */
internal fun diaryOf(vararg days: Pair<String, List<Mood?>>, details: Map<String, WidgetEntry> = emptyMap()): WidgetDiary {
    val written = days.map { (date, moods) -> day(date) to moods }.sortedBy { it.first }
    return WidgetDiary(
        writtenDays = written.map { it.first },
        moods =
            written.associate { (date, moods) ->
                date to DayMood(date, moods.lastOrNull { it != null }, moods.size, moods = moods.filterNotNull())
            },
        shown = written.associate { (date, moods) -> date to DayEntry(date.toString(), moods.lastOrNull { it != null }) },
        details = details
    )
}

internal val KoreanWords =
    WidgetWords(
        dates = KoreanDates,
        moods = Mood.entries.associateWith { it.id },
        more = "더보기",
        today = "오늘",
        todayTitle = "오늘 하루는 어땠나요?",
        todayQuestion = "오늘 기분은 어땠나요?",
        todayWritten = "오늘 하루를 기록했어요",
        todayMoods = Mood.entries.associateWith { "오늘은 ${it.id}" },
        todayUnwritten = "오늘 일기를 아직 안 썼어요",
        streakTitle = "연속 기록",
        streakGuide = "3일 연속으로 쓰면 며칠째인지 보여줘요",
        streakMonth = "이번 달 일기",
        monthEmpty = "이번 달 첫 일기를 써보세요",
        memoryTitle = "지난 오늘",
        memoryHidden = "일기가 있어요",
        memoryNone = "몇 년 전 오늘 쓴 일기가 여기에 나와요",
        sampleText = "처음으로 혼자 등산했다.",
        entries = { "${it}편" },
        streakDays = { "${it}일째" },
        streakNext = { "오늘 쓰면 ${it}일째" },
        memoryYears = { "${it}년 전 오늘" }
    )

internal fun setup(locked: Boolean = false, look: ShownMoodLook = ShownMoodLook()) = WidgetSetup(look, DiaryBrand.Lavender, locked)

internal suspend fun contentOf(diary: WidgetDiary, vararg days: String, setup: WidgetSetup = setup()): WidgetContent {
    val builder = WidgetDayBuilder(diary, KoreanWords, setup.locked)
    return WidgetContent(
        setup,
        WIDGET_MOODS.map {
            WidgetMoodName(it, it.id)
        },
        KoreanWords.more,
        KoreanWords.todayWritten,
        days.map { builder.build(day(it)) },
        widgetSample(KoreanWords).chooser
    )
}

@Suppress("TooManyFunctions")
internal object KoreanDates : DiaryDateFormat {
    override val is24Hour = false

    override fun month(date: LocalDate) = "${date.month.number}월"

    override fun monthShort(date: LocalDate) = month(date)

    override fun monthDay(date: LocalDate) = "${month(date)} ${date.day}일"
    override fun monthDayCompact(date: LocalDate) = "${month(date)} ${date.day}일"

    override fun fullDate(date: LocalDate) = "${date.year}년 ${monthDay(date)}"

    override fun dayWithWeekday(date: LocalDate) = "${monthDay(date)} ${weekdayShort(date)}요일"

    override fun weekdayShort(date: LocalDate) = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }

    override fun time(time: LocalTime) = unused()

    override fun year(date: LocalDate) = unused()

    override fun yearMonth(date: LocalDate) = unused()

    override fun yearMonthCompact(date: LocalDate) = unused()

    override fun fullDateCompact(date: LocalDate) = unused()

    override fun numericDate(date: LocalDate) = unused()

    override fun dateRange(start: LocalDate, end: LocalDate, withYear: Boolean) = unused()

    override fun dayWithWeekdayCompact(date: LocalDate) = unused()

    override fun weekday(date: LocalDate) = unused()

    private fun unused(): String = error("위젯에서 쓰지 않는 날짜 꼴")
}
