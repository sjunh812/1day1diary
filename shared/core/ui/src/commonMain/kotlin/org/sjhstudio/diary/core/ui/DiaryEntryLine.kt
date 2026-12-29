package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryEntryRow
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.entry_kept_both

/**
 * 목록 한 줄(`docs/design.md` 일기 줄)
 * 메타는 기분 얼굴, 시각, 날씨, 장소, 즐겨찾기 별 순서
 * [dates]는 목록이 한 번 만든 날짜 형식. 줄마다 만들지 않음
 * [showDate]는 그날 첫 줄에서만 true
 * [previewStyle]은 사용자가 고른 본문 글꼴과 크기
 * [highlight]는 찾기에서 찾은 글자. 미리보기와 장소에서 강조
 */
@Composable
fun DiaryEntryLine(
    row: EntryRow,
    dates: DiaryDateFormat,
    showDate: Boolean,
    dividerAbove: Boolean,
    modifier: Modifier = Modifier,
    previewStyle: TextStyle = DiaryTheme.typography.body,
    dateColumn: Boolean = true,
    highlight: String = "",
    onPreviewClip: ((Boolean) -> Unit)? = null,
    verticalPadding: Dp = DiarySpacing.x4
) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    DiaryEntryRow(
        weekday = if (showDate) dates.weekdayShort(row.date) else null,
        day = if (showDate) row.date.day.toString() else null,
        preview = rememberPreview(row, highlight),
        modifier = modifier.entryReadout(row, dates),
        favorite = row.isFavorite,
        dividerAbove = dividerAbove,
        photo = if (row.photos.isEmpty()) null else ({ DiaryPhotoCell(row.photos) }),
        previewStyle = previewStyle,
        dateColumn = dateColumn,
        maxLines = row.previewLines,
        onPreviewClip = onPreviewClip,
        verticalPadding = verticalPadding,
        meta = {
            row.mood?.let { DiaryEntryFace(it) }
            BasicText(
                dates.time(row.time),
                style = typography.captionStrong.copy(color = colors.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            row.weather?.let { WeatherIcon(it, DiaryIconSize.i16, colors.textSecondary) }
            row.placeName?.let {
                // 장소가 길어도 뒤에 오는 표시와 즐겨찾기 별을 밀어내지 않음
                BasicText(
                    it.highlighted(highlight, colors.accentText),
                    modifier = Modifier.weight(1f, fill = false),
                    style = typography.caption.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (row.keptBoth) {
                BasicText(
                    stringResource(Res.string.entry_kept_both),
                    style = typography.caption.copy(color = colors.accentText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

/**
 * 목록 줄 미리보기 글. Plus 서식 보기면 서식을, 찾기면 찾은 글자 강조를 입힘
 * 카드형도 같은 글을 씀
 */
@Composable
fun rememberPreview(row: EntryRow, highlight: String = ""): AnnotatedString {
    val colors = DiaryTheme.colors
    return remember(row.preview, row.previewSpans, highlight, colors) {
        if (row.previewSpans.isEmpty()) {
            row.shownPreview.highlighted(highlight, colors.accentText)
        } else {
            richAnnotated(row.shownPreview, row.previewSpans, colors)
        }
    }
}

/** 목록에 그릴 미리보기 */
val EntryRow.shownPreview: String get() = preview.withPlainBoxes()

/** 미리보기의 `☐`은 iOS에서 대신 그리는 글꼴 때문에 그 줄만 높아짐. 어느 글꼴에서도 줄 높이가 그대로인 빈 칸으로 바꿈 */
fun String.withPlainBoxes(): String = replace(Checklist.OPEN, EMPTY_BOX)

private const val EMPTY_BOX = '\u25A1'

/** 일기 줄 메타의 기분 얼굴 크기. 일기 상세의 기분과 같음 */
val DiaryEntryFaceSize = DiaryIconSize.i20

/**
 * 일기 줄 메타 맨 앞의 기분 얼굴
 * 날씨 아이콘과 달리 칸을 꽉 채워, 뒤를 2 더 띄워야 메타 사이 틈이 고르게 보임
 */
@Composable
fun DiaryEntryFace(mood: Mood, modifier: Modifier = Modifier, contentDescription: String? = null) {
    MoodFace(mood, DiaryEntryFaceSize, modifier.padding(end = DiarySpacing.x0_5), contentDescription)
}

/** 대소문자를 가리지 않고 찾은 글자마다 색을 입힘 */
internal fun String.highlighted(query: String, color: Color): AnnotatedString = buildAnnotatedString {
    append(this@highlighted)
    if (query.isEmpty()) return@buildAnnotatedString
    var from = indexOf(query, ignoreCase = true)
    while (from >= 0) {
        addStyle(SpanStyle(color = color), from, from + query.length)
        from = indexOf(query, from + query.length, ignoreCase = true)
    }
}
