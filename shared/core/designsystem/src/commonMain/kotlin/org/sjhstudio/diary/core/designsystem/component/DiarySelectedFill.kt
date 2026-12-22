package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 넓은 화면의 목록에서 옆 칸에 연 줄을 바탕색과 화면 읽기로 함께 알림
 * 고르지 않은 줄의 바탕은 [normal]
 */
@Composable
fun Modifier.diarySelectedFill(selected: Boolean, normal: Color = Color.Transparent): Modifier =
    background(if (selected) DiaryTheme.colors.selected else normal)
        .semantics { if (selected) this.selected = true }
