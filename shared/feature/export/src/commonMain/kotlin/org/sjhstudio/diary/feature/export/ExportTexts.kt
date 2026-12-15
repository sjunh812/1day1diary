package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.export.ExportPeriod
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.export.exportFooterName
import org.sjhstudio.diary.core.ui.groupedText
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberEntryShareText
import org.sjhstudio.diary.core.ui.weatherName
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_count
import org.sjhstudio.diary.feature.export.resources.export_file_prefix

/** 화면 언어로 된 쪽 글. 날짜·기분 이름은 화면이 읽어 둔 값을 씀 */
@Composable
internal fun rememberExportText(): ExportText {
    val dates = rememberDiaryDateFormat()
    val moods = Mood.entries.associateWith { moodName(it) }
    val weathers = Weather.entries.associateWith { weatherName(it) }
    val plain = rememberEntryShareText()
    val prefix = stringResource(Res.string.export_file_prefix)
    val footer = exportFooterName()
    return remember(dates, moods, weathers, plain, prefix, footer) {
        ScreenExportText(dates, moods, weathers, plain, prefix, footer)
    }
}

private class ScreenExportText(
    private val dates: DiaryDateFormat,
    private val moods: Map<Mood, String>,
    private val weathers: Map<Weather, String>,
    private val plainText: (Entry) -> String,
    override val filePrefix: String,
    override val footer: String
) : ExportText {
    override fun title(range: ExportRange, period: ExportPeriod): String = dates.periodTitle(range, period)

    override suspend fun count(count: Int): String = getPluralString(Res.plurals.export_count, count, count.groupedText())

    override fun heading(entry: Entry): String = dates.dayWithWeekday(entry.date)

    override fun details(entry: Entry): String = entryDetails(entry, dates, moods, weathers)

    override fun plain(entry: Entry): String = plainText(entry)
}

/** 시각·기분·날씨·장소. 없는 값은 뺌 */
internal fun entryDetails(entry: Entry, dates: DiaryDateFormat, moods: Map<Mood, String>, weathers: Map<Weather, String>): String =
    listOfNotNull(
        dates.time(entry.time),
        entry.mood?.let(moods::get),
        entry.weather?.let(weathers::get),
        entry.placeName?.takeIf { it.isNotBlank() }
    ).joinToString(" · ")

/** 한 달이면 "2026년 11월", 한 해면 "2026년", 그 밖은 기간 */
internal fun DiaryDateFormat.periodTitle(range: ExportRange, period: ExportPeriod): String {
    val (from, to) = period
    return when {
        range is ExportRange.Single -> fullDate(range.date)
        from == from.yearMonth.firstDay && to == from.yearMonth.lastDay -> yearMonth(from)
        from == LocalDate(from.year, Month.JANUARY, 1) && to == YearMonth(from.year, Month.DECEMBER).lastDay -> year(from)
        else -> dateRange(from, to)
    }
}
