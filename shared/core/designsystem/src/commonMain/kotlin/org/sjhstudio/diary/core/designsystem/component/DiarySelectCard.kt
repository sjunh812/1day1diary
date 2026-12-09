package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 하나를 고르는 큰 칸(`docs/design.md` 내보내기 형식 두 칸, SEED Select Box)
 * 이름·설명 두 줄과 오른쪽 위 고름 표시. 고르면 테두리 `accentIcon` 2
 * 폭은 부르는 쪽이 정함(나란히 둘 때 같은 폭)
 */
@Composable
fun DiarySelectCard(title: String, description: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r16)
            .border(if (selected) SELECTED_BORDER else BORDER, if (selected) colors.accentIcon else colors.line, DiaryShapes.r16)
            .selectable(selected, role = Role.RadioButton, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(DiarySpacing.x4),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, Modifier.weight(1f), style = DiaryTheme.typography.bodyStrong.copy(color = colors.textPrimary), maxLines = 1)
            SelectMark(selected)
        }
        BasicText(description, style = DiaryTheme.typography.caption.copy(color = colors.textSecondary))
    }
}

@Composable
private fun SelectMark(selected: Boolean) {
    val colors = DiaryTheme.colors
    if (selected) {
        Box(Modifier.size(MARK).background(colors.accentIcon, DiaryShapes.full), contentAlignment = Alignment.Center) {
            DiaryIcon(DiaryIcons.Check, contentDescription = null, tint = colors.onAccent, size = CHECK)
        }
    } else {
        Box(Modifier.size(MARK).border(SELECTED_BORDER, colors.lineStrong, DiaryShapes.full))
    }
}

private val BORDER = 1.dp
private val SELECTED_BORDER = 2.dp
private val MARK = 22.dp
private val CHECK = 14.dp
