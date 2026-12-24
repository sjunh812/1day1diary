package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter

/**
 * 이름과 값을 양 끝에 두는 읽기 전용 줄(`docs/design.md` 값 줄, Figma 기록 이전 결과 M5의 count 줄)
 * 최소 48 · 위아래 12 · 좌우 화면 여백 · 이름 `body`(textSecondary) · 값 `bodyStrong`(textPrimary)
 */
@Composable
fun DiaryValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    DiaryValueLine(
        label,
        value,
        modifier
            .heightIn(min = DiarySpacing.minTouchTarget)
            // 값이 아랫줄로 내려가도 다음 줄보다 제 이름에 가깝게
            .padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3)
    )
}

/** 값 줄의 내용만. 카드 안처럼 여백을 따로 두는 곳에서 씀 */
@Composable
fun DiaryValueLine(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    // 긴 언어·큰 글자에서 한 줄에 다 안 들어가면 값을 아랫줄로. 이름이 세로로 쌓이지 않게
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            label,
            style = DiaryTheme.typography.body.copy(color = colors.textSecondary),
            modifier = Modifier.padding(end = DiarySpacing.x4)
        )
        // 날짜는 낱말끼리 묶여 줄이 안 바뀜. 혼자서도 넘치면 줄임
        val valueStyle = DiaryTheme.typography.bodyStrong.copy(color = colors.textPrimary)
        BasicText(value, style = valueStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrinkToFit(valueStyle))
    }
}
