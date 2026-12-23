package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 칩(`docs/design.md` 칩, SEED Chip)
 * 32 · 좌우 12(아이콘이 있으면 왼쪽 10) · full · label · 아이콘 16 · 터치 영역 48.
 *
 * @param fitVisible 보이는 칩 높이만큼만 자리를 차지함. 이름 아래나 여러 줄에 놓을 때 간격을 보이는 칩부터 잼
 */
@Composable
fun DiaryChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    // 아래 화살표가 붙은 칩은 시트를 여는 단추라 화면 읽기에 단추로 읽힘
    // 체크박스면 "체크박스, 선택됨"으로 읽혀 무엇이 열리는지 알 수 없음(M3 거르는 칩·동작 칩)
    role: Role = if (trailingIcon != null || trailing != null) Role.Button else Role.Checkbox,
    fitVisible: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    // 누르는 곳은 높이 48, 보이는 칩은 32. 폭은 칩 그대로
    // 최소 터치 폭까지 넓히면 짧은 칩이 칸 가운데로 밀려 줄 왼쪽이 어긋남
    Box(
        modifier
            .then(if (fitVisible) Modifier.diaryTouchOutset(vertical = chipTouchOutset()) else Modifier)
            .heightIn(min = DiarySpacing.minTouchTarget)
            .selectable(selected = selected, role = role, interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        DiaryChipLabel(
            text,
            selected,
            interaction,
            leadingIcon = leadingIcon,
            leading = leading,
            trailingIcon = trailingIcon,
            trailing = trailing
        )
    }
}

/** 줄 전체를 누를 수 있을 때는 칩에 별도의 클릭 동작을 붙이지 않는다. */
@Composable
fun DiaryChipLabel(
    text: String,
    selected: Boolean,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = DiaryTheme.colors
    val content = if (selected) colors.accentText else colors.textPrimary
    Row(
        modifier
            .heightIn(min = CHIP_HEIGHT)
            .diaryPress(interaction, colors.textPrimary, DiaryShapes.full)
            .clip(DiaryShapes.full)
            .background(if (selected) colors.selected else colors.sunken)
            // 아이콘 자체 여백이 있어 아이콘 쪽은 10으로 줄여 좌우를 눈으로 맞춤(이 칩 전용 값)
            .padding(start = if (leadingIcon != null || leading != null) 10.dp else DiarySpacing.x3, end = DiarySpacing.x3),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.invoke()
        if (leadingIcon != null) DiaryIcon(leadingIcon, contentDescription = null, tint = content, size = DiaryIconSize.i16)
        // 칩은 LazyRow처럼 폭이 끝없는 곳에도 놓여 weight를 쓰지 않음. 쓰면 글자 폭이 0이 됨
        BasicText(
            text = text,
            style = DiaryTheme.typography.label.copy(color = content),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) DiaryIcon(trailingIcon, contentDescription = null, tint = content, size = DiaryIconSize.i16)
        trailing?.invoke()
    }
}

private val CHIP_HEIGHT = 32.dp

/** 보이는 칩 위아래로 넓힌 누르는 곳. 큰 글자에서 칩이 커진 만큼 줄어듦 */
@Composable
private fun chipTouchOutset(): Dp {
    val visible = with(LocalDensity.current) { maxOf(CHIP_HEIGHT, DiaryTheme.typography.label.lineHeight.toDp()) }
    return ((DiarySpacing.minTouchTarget - visible) / 2).coerceAtLeast(Dp.Hairline)
}
