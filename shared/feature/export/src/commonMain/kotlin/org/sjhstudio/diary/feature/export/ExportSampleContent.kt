package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryPageBlock
import org.sjhstudio.diary.core.designsystem.component.DiaryPageSample
import org.sjhstudio.diary.core.designsystem.component.DiaryPageSampleEntry
import org.sjhstudio.diary.core.designsystem.component.DiaryPaperMark
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.takeWhole
import org.sjhstudio.diary.core.ui.rememberThumbnailPainter
import org.sjhstudio.diary.core.ui.richAnnotated
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_sample_body1
import org.sjhstudio.diary.feature.export.resources.export_sample_body2
import org.sjhstudio.diary.feature.export.resources.export_sample_check1
import org.sjhstudio.diary.feature.export.resources.export_sample_check2
import org.sjhstudio.diary.feature.export.resources.export_sample_check3
import org.sjhstudio.diary.feature.export.resources.export_sample_place

/**
 * 미리보기 첫 쪽. 고른 기간의 앞 두 편이고, 일기가 없으면 고정 견본
 * [decorated]는 쓴 서식까지 그린 꾸민 쪽, [moods]는 그 편들의 기분(쪽의 편 차례)
 */
@Immutable
internal data class ExportSampleContent(
    val basic: DiaryPageSample,
    val decorated: DiaryPageSample,
    val moods: List<Mood?>,
    val text: String
)

/**
 * 실제 앞 두 편. 머리·시각 줄과 본문은 실제 파일과 같은 규칙([ExportText], [ExportPreviewEntry.body])
 * 작은 쪽에 다 보이지 않는 긴 글은 앞부분만 씀. 사진은 원본 대신 줄임 사진
 * 읽기 전(빈 목록)에는 머리만 있는 빈 종이
 */
@Composable
internal fun rememberPreviewContent(
    entries: List<ExportPreviewEntry>,
    text: ExportText,
    title: String,
    subtitle: String
): ExportSampleContent {
    val painters = entries.flatMap { it.photos }.distinct().associateWith { path -> key(path) { rememberThumbnailPainter(path) } }
    val brand = DiaryTheme.brand
    val paper = remember(brand) { diaryColors(dark = false, brand) }
    return remember(entries, text, title, subtitle, painters, paper) {
        val stacked = entries.size > 1
        fun blocks(entry: ExportPreviewEntry, styled: Boolean): List<DiaryPageBlock> {
            val body = entry.body.text.takeWhole(PREVIEW_CHARS)
            val paragraph = if (styled) {
                val spans = entry.body.spans.mapNotNull {
                    it.copy(end = minOf(it.end, body.length)).takeIf { span -> span.end > span.start }
                }
                richAnnotated(body, spans, paper)
            } else {
                AnnotatedString(body)
            }
            val photos = entry.photos.mapNotNull(painters::get)
            return listOfNotNull(
                DiaryPageBlock.Paragraph(paragraph).takeIf { body.isNotBlank() },
                DiaryPageBlock.Photos(tall = !stacked, photos = photos).takeIf { photos.isNotEmpty() }
            )
        }
        fun page(styled: Boolean): DiaryPageSample = if (stacked || entries.isEmpty()) {
            DiaryPageSample(
                title,
                subtitle,
                entries.map { DiaryPageSampleEntry(text.heading(it.entry), text.details(it.entry), blocks(it, styled)) }
            )
        } else {
            val only = entries.first()
            val entry = DiaryPageSampleEntry(null, null, blocks(only, styled))
            // 꾸민 쪽은 머리말이 표지 제목이라 한 편도 날짜·기분 얼굴을 일기 머리에 둠
            val shown = if (styled) entry.copy(heading = text.heading(only.entry), details = text.details(only.entry)) else entry
            DiaryPageSample(text.heading(only.entry), text.details(only.entry), listOf(shown))
        }
        ExportSampleContent(
            page(styled = false),
            page(styled = true),
            entries.map { it.entry.mood },
            entries.joinToString(ENTRY_GAP) { text.plain(it.entry).takeWhole(PREVIEW_CHARS) }
        )
    }
}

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
        // 꾸민 쪽은 머리말이 표지 제목이라 한 편 견본도 날짜·기분 얼굴을 일기 머리에 둠
        val decorated =
            basic.copy(
                entries =
                    basic.entries.map { entry ->
                        entry.copy(
                            heading = entry.heading ?: text.heading(evening),
                            details = entry.details ?: text.details(evening),
                            blocks = entry.blocks.map(::decorate)
                        )
                    }
            )
        ExportSampleContent(basic, decorated, entries.mapNotNull { it.mood }, entries.joinToString(ENTRY_GAP) { text.plain(it) })
    }
}

/** 첫 글은 둘째 줄 앞 낱말 셋에 형광펜, 마지막 글은 밑줄(Figma "책처럼 꾸미기 켬") */
private fun decorate(block: DiaryPageBlock): DiaryPageBlock {
    if (block !is DiaryPageBlock.Paragraph) return block
    val plain = block.text.text
    val second = plain.indexOf('\n') + 1
    val styled =
        buildAnnotatedString {
            append(plain)
            if (second > 0) {
                val words = plain.substring(second).split(' ').take(MARKED_WORDS).joinToString(" ")
                addStyle(SpanStyle(background = DiaryPaperMark), second, second + words.length)
            } else {
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), 0, plain.length)
            }
        }
    return DiaryPageBlock.Paragraph(styled)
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

// 견본 쪽에는 한글 1,000자, 영어 1,500자쯤 들어감. 자른 자리가 보이지 않을 만큼만 넉넉히
private const val PREVIEW_CHARS = 2_000

// 기본 PDF·텍스트 파일과 같은 체크 표시
private const val DONE = "✓"
private const val UNDONE = "☐"
private const val ENTRY_GAP = "\n\n\n"
private const val MARKED_WORDS = 3
