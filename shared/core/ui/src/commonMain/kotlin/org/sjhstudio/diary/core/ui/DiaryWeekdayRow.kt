package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale

/**
 * 달력 탭과 날짜 시트의 요일 머리. 일요일부터
 * 일곱 칸 폭이 고정이라 기기 글자 크기는 1.3배까지만 따르고, 그래도 넘치면 낱말을 쪼개지 않고 줄임
 */
@Composable
fun DiaryWeekdayRow(modifier: Modifier = Modifier, dates: DiaryDateFormat = rememberDiaryDateFormat()) {
    val colors = DiaryTheme.colors
    val base = DiaryTheme.typography.captionStrong.copy(textAlign = TextAlign.Center).limitFontScale()
    Row(modifier.fillMaxWidth()) {
        for (date in WEEK) {
            val style = base.copy(
                color =
                    when (date.dayOfWeek) {
                        DayOfWeek.SUNDAY -> colors.danger
                        DayOfWeek.SATURDAY -> colors.ink.blue
                        else -> colors.textSecondary
                    }
            )
            BasicText(
                dates.weekdayShort(date),
                modifier = Modifier.weight(1f),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = shrinkToFit(style)
            )
        }
    }
}

/** 2026년 11월 1일이 일요일. 요일 이름만 언어에 맞게 빌려 옴 */
private val WEEK = List(7) { LocalDate(2026, 11, 1 + it) }
