package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryPageBlock
import org.sjhstudio.diary.core.designsystem.component.DiaryPageSample
import org.sjhstudio.diary.core.designsystem.component.DiaryPageSampleEntry
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_sample_body1
import org.sjhstudio.diary.feature.export.resources.export_sample_body2
import org.sjhstudio.diary.feature.export.resources.export_sample_check1
import org.sjhstudio.diary.feature.export.resources.export_sample_check2
import org.sjhstudio.diary.feature.export.resources.export_sample_check3
import org.sjhstudio.diary.feature.export.resources.export_sample_place

/** 견본 첫 쪽. 실제 일기를 읽지 않는 고정 글이고 날짜만 고른 기간을 따름 */
@Immutable
internal data class ExportSampleContent(val basic: DiaryPageSample, val text: String)

/**
 * [first]부터 이틀치 견본. [stacked]가 거짓이면 한 편 견본(쪽 머리가 그 일기 날짜)
 * 머리·시각 줄은 실제 파일과 같은 [text]로 만듦
 */
@Composable
internal fun rememberExportSample(
    text: ExportText,
    title: String,
    subtitle: String,
    first: LocalDate,
    stacked: Boolean
): ExportSampleContent {
    val body1 = stringResource(Res.string.export_sample_body1)
    val checks = listOf(Res.string.export_sample_check1, Res.string.export_sample_check2, Res.string.export_sample_check3).map {
        stringResource(it)
    }
    val body2 = stringResource(Res.string.export_sample_body2)
    val place = stringResource(Res.string.export_sample_place)
    return remember(text, title, subtitle, first, stacked, body1, checks, body2, place) {
        val lines = checks.mapIndexed { index, check -> "${if (index < 2) DONE else UNDONE} $check" }
        val evening = sampleEntry(first, LocalTime(21, 40), Mood.GOOD, Weather.SUNNY, place, body1)
        val night =
            sampleEntry(
                first.plus(DatePeriod(days = 1)),
                LocalTime(23, 20),
                Mood.TIRED,
                Weather.CLOUDY,
                null,
                (lines + body2).joinToString("\n")
            )
        val basic =
            if (stacked) {
                DiaryPageSample(
                    title,
                    subtitle,
                    listOf(
                        DiaryPageSampleEntry(text.heading(evening), text.details(evening), listOf(DiaryPageBlock.Paragraph(body1))),
                        DiaryPageSampleEntry(
                            text.heading(night),
                            text.details(night),
                            listOf(DiaryPageBlock.Lines(lines), DiaryPageBlock.Paragraph(body2))
                        )
                    )
                )
            } else {
                DiaryPageSample(
                    text.heading(evening),
                    text.details(evening),
                    listOf(
                        DiaryPageSampleEntry(
                            null,
                            null,
                            listOf(
                                DiaryPageBlock.Paragraph(body1),
                                DiaryPageBlock.Photos(tall = true),
                                DiaryPageBlock.Lines(lines),
                                DiaryPageBlock.Paragraph(body2)
                            )
                        )
                    )
                )
            }
        val entries = if (stacked) listOf(evening, night) else listOf(evening)
        ExportSampleContent(basic, entries.joinToString(ENTRY_GAP) { text.plain(it) })
    }
}

private fun sampleEntry(date: LocalDate, time: LocalTime, mood: Mood, weather: Weather, place: String?, body: String) = Entry(
    id = "sample",
    date = date,
    time = time,
    bodyHtml = "",
    plainText = body,
    mood = mood,
    weather = weather,
    placeName = place,
    isFavorite = false,
    createdAt = Instant.fromEpochMilliseconds(0),
    updatedAt = Instant.fromEpochMilliseconds(0)
)

// 기본 PDF·텍스트 파일과 같은 체크 표시
private const val DONE = "✓"
private const val UNDONE = "☐"
private const val ENTRY_GAP = "\n\n\n"
