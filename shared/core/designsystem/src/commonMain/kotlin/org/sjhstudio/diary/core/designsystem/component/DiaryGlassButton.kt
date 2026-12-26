package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.ds_in_progress
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStateAlpha
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale

/**
 * 떠 있는 둥근 유리 버튼(뒤로, 닫기)
 * 유리 44 · 터치 48 · 아이콘 24. 묶을 것이 둘 이상이면 [DiaryGlassActions]
 */
@Composable
fun DiaryGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = DiaryTheme.colors.textPrimary,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(DiarySpacing.minTouchTarget)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(DiarySpacing.x0_5)
            .diaryGlassPress(interaction, CircleShape)
            .diaryGlass(CircleShape, DiaryTheme.colors.surface),
        contentAlignment = Alignment.Center
    ) {
        DiaryIcon(
            icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.alpha(if (enabled) 1f else DiaryStateAlpha.DISABLED_CONTENT)
        )
    }
}

/**
 * 유리 하나에 묶은 상단 버튼들. 높이 44 · 버튼 폭 52
 * 어느 버튼을 눌러도 묶음 전체가 함께 커짐(iOS 툴바 묶음과 같음)
 */
@Composable
fun DiaryGlassActions(modifier: Modifier = Modifier, content: @Composable DiaryGlassActionsScope.() -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier
            .padding(vertical = DiarySpacing.x0_5)
            .diaryGlassPress(press, CircleShape)
            .diaryGlass(CircleShape, DiaryTheme.colors.surface),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val scope = remember(this) { DiaryGlassActionsScope(press, this) }
        scope.content()
    }
}

@Stable
class DiaryGlassActionsScope internal constructor(private val group: MutableInteractionSource, row: RowScope) : RowScope by row {
    @Composable
    fun Action(
        icon: ImageVector,
        contentDescription: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        tint: Color = DiaryTheme.colors.textPrimary,
        enabled: Boolean = true
    ) = Part(
        icon,
        contentDescription,
        tint,
        enabled,
        press = { clickable(interactionSource = it, indication = null, enabled = enabled, role = Role.Button, onClick = onClick) },
        modifier = modifier
    )

    /** 켜고 끄는 버튼. 화면 읽기가 켜짐과 꺼짐을 함께 읽음 */
    @Composable
    fun Toggle(
        icon: ImageVector,
        contentDescription: String,
        checked: Boolean,
        onToggle: () -> Unit,
        modifier: Modifier = Modifier,
        tint: Color = DiaryTheme.colors.textPrimary
    ) = Part(
        icon,
        contentDescription,
        tint,
        enabled = true,
        press = { toggleable(checked, interactionSource = it, indication = null, role = Role.Switch) { onToggle() } },
        modifier = modifier
    )

    @Composable
    private fun Part(
        icon: ImageVector,
        contentDescription: String,
        tint: Color,
        enabled: Boolean,
        press: Modifier.(MutableInteractionSource) -> Modifier,
        modifier: Modifier = Modifier
    ) {
        val interaction = remember { MutableInteractionSource() }
        LaunchedEffect(interaction) {
            interaction.interactions.collect { if (it is PressInteraction) group.emit(it) }
        }
        Box(
            modifier
                .size(GlassActionWidth, GlassHeight)
                .diaryGlassPartFocus(interaction, DiaryTheme.colors.textPrimary, CircleShape)
                .press(interaction),
            contentAlignment = Alignment.Center
        ) {
            DiaryIcon(
                icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.alpha(if (enabled) 1f else DiaryStateAlpha.DISABLED_CONTENT)
            )
        }
    }
}

/**
 * 글자가 있는 유리 버튼(저장, 오늘, 고급 통계)
 * 유리 44 · 터치 48 · 좌우 20, 앞 아이콘이 있으면 왼쪽 14·오른쪽 16
 * [emphasized]는 화면의 주 동작이라 글자를 한 단계 크게
 * 쉬고 있는 동안에도 유리는 그대로 두고 글자만 흐려짐
 */
@Composable
fun DiaryGlassTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = DiaryTheme.colors.textPrimary,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = DiarySpacing.minTouchTarget)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick
            )
            .loadingSemantics(loading, stringResource(Res.string.ds_in_progress))
            .padding(vertical = DiarySpacing.x0_5)
            .diaryGlassPress(interaction, CircleShape)
            .diaryGlass(CircleShape, colors.surface)
            .heightIn(min = GlassHeight)
            .padding(
                start = if (icon != null) DiarySpacing.x3_5 else DiarySpacing.x5,
                end = if (icon != null) DiarySpacing.x4 else DiarySpacing.x5
            ),
        contentAlignment = Alignment.Center
    ) {
        // 기다리는 동안 글 자리는 그대로 두고 점만 보임. 버튼 너비가 바뀌지 않게
        Row(
            Modifier.alpha(
                if (loading) {
                    0f
                } else if (enabled) {
                    1f
                } else {
                    DiaryStateAlpha.DISABLED_CONTENT
                }
            ),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) DiaryIcon(icon, contentDescription = null, tint = tint, size = DiaryIconSize.i16)
            val style = (if (emphasized) typography.bodyStrong else typography.label).copy(color = tint).limitFontScale()
            BasicText(
                label,
                Modifier.weight(1f, fill = false),
                style = style,
                autoSize = shrinkToFit(style),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (loading) DiaryLoadingDots(colors.accentIcon)
    }
}

/**
 * 내용 위에 떠 있는 거르는 칩(검색). 유리 36 · 터치 48 · 왼쪽 10 · 오른쪽 12
 * 본문에 놓는 칩은 [DiaryChip]
 */
@Composable
fun DiaryGlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null
) {
    val colors = DiaryTheme.colors
    val content = if (selected) colors.accentText else colors.textPrimary
    GlassChipFrame(
        color = if (selected) colors.selectedFilterGlass() else colors.surface,
        modifier = modifier,
        touch = {
            if (trailingIcon == null) {
                Modifier.toggleable(value = selected, role = Role.Checkbox, interactionSource = it, indication = null) { onClick() }
            } else {
                Modifier.selectable(selected = selected, role = Role.Button, interactionSource = it, indication = null, onClick = onClick)
            }
        }
    ) {
        DiaryIcon(leadingIcon, contentDescription = null, tint = content, size = DiaryIconSize.i16)
        BasicText(text, style = DiaryTheme.typography.label.copy(color = content), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailingIcon != null) DiaryIcon(trailingIcon, contentDescription = null, tint = content, size = DiaryIconSize.i16)
    }
}

/** 칩 줄 안에 놓는 아이콘 동작(찾기 조건 초기화). 이름은 화면 읽기에만 씀 */
@Composable
fun DiaryGlassIconChip(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    GlassChipFrame(
        color = colors.surface,
        modifier = modifier,
        endPadding = DiarySpacing.x2_5,
        touch = { Modifier.clickable(interactionSource = it, indication = null, role = Role.Button, onClick = onClick) }
    ) {
        DiaryIcon(icon, contentDescription = contentDescription, tint = colors.textPrimary, size = DiaryIconSize.i16)
    }
}

@Composable
private fun GlassChipFrame(
    color: Color,
    touch: (MutableInteractionSource) -> Modifier,
    modifier: Modifier = Modifier,
    endPadding: Dp = DiarySpacing.x3,
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.heightIn(min = DiarySpacing.minTouchTarget).then(touch(interaction)), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier
                .diaryGlassPress(interaction, CircleShape)
                .diaryGlass(CircleShape, color)
                .heightIn(min = GlassChipHeight)
                .padding(start = DiarySpacing.x2_5, end = endPadding),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

private val GlassChipHeight = 36.dp
private const val FILTER_SELECTION_WEIGHT = 0.7f

// 고른 칩도 옆 칩과 같은 만큼 비치게 유리의 바탕색만 바꿈
internal fun DiaryColors.selectedFilterGlass(): Color = lerp(surfaceCard, selected, FILTER_SELECTION_WEIGHT)

/** 묶음 안 버튼 하나의 폭. 아이콘 사이가 한 칸만큼 벌어짐(iOS 툴바 묶음과 같음) */
private val GlassActionWidth = 52.dp

/** 유리 부품의 보이는 높이 */
internal val GlassHeight = DiarySpacing.minTouchTarget - DiarySpacing.x1
