package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 쓰기 버튼(`docs/design.md` 쓰기 버튼)
 * 원형 56 · 브랜드색 유리 · 화면 끝 20 · 탭 위 16
 */
@Composable
fun DiaryWriteButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(DiarySpacing.x14)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .diaryGlassPress(interaction, CircleShape)
            .diaryGlass(CircleShape, colors.accent, WRITE_TINT),
        contentAlignment = Alignment.Center
    ) {
        DiaryIcon(DiaryIcons.Pen, contentDescription = contentDescription, tint = colors.onAccent)
    }
}

/** 테마 색이 뿌옇게 바래지 않는 농도 */
private const val WRITE_TINT = 0.92f
