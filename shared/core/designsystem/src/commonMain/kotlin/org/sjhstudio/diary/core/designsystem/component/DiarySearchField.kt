package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 이보다 긴 글을 붙여 넣으면 DB가 찾기 조건으로 받지 못함 */
private const val MAX_QUERY = 200

/**
 * 찾기 입력 칸(`docs/design.md` 검색 칸, Figma "찾기 (S1-a)")
 * 떠 있는 유리 알약. 높이 44, 글이 있으면 지우기 버튼이 나옴
 * 지우기는 원 16에 누르는 곳 48.
 * 누르는 곳이 칸 높이 44보다 커 칸을 `clip`하지 않고 모양은 바탕으로만 그림
 */
@Composable
fun DiarySearchField(state: TextFieldState, hint: String, clearLabel: String, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val focus = LocalFocusManager.current
    PasteMenu { menu ->
        BasicTextField(
            state = state,
            modifier = modifier.fieldName(hint) { state.text.isEmpty() }.then(menu),
            inputTransformation = InputTransformation.keepFirst(MAX_QUERY),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = typography.body.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accentIcon),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { focus.clearFocus() },
            decorator = { inner ->
                Row(
                    Modifier
                        .heightIn(min = GlassHeight)
                        .diaryGlass(CircleShape, colors.surface)
                        .padding(horizontal = DiarySpacing.x3_5),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
                ) {
                    DiaryIcon(DiaryIcons.Search, contentDescription = null, tint = colors.textSecondary, size = DiaryIconSize.i20)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            val hintStyle = typography.body.copy(color = colors.placeholder)
                            // 낭독기는 입력칸의 이름으로 읽음
                            BasicText(
                                hint,
                                Modifier.clearAndSetSemantics {},
                                style = hintStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                autoSize = shrinkToFit(hintStyle)
                            )
                        }
                        SteadyMenu(inner)
                    }
                    if (state.text.isNotEmpty()) ClearSearchButton(clearLabel) { state.clearText() }
                }
            }
        )
    }
}

@Composable
private fun ClearSearchButton(clearLabel: String, onClear: () -> Unit) {
    val colors = DiaryTheme.colors
    val interaction = remember { MutableInteractionSource() }
    // 바깥 칸은 원 크기만 차지해 입력 칸 높이를 밀어 올리지 않고, 누르는 곳만 넘쳐 48이 됨
    Box(Modifier.size(DiaryIconSize.i16), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .requiredSize(DiarySpacing.minTouchTarget)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClear),
            contentAlignment = Alignment.Center
        ) {
            // 누름 면은 입력 칸 안에 들어가게 원 둘레 8까지만
            Box(
                Modifier.size(DiaryIconSize.i16 + DiarySpacing.x4).diaryPress(interaction, colors.textPrimary, DiaryShapes.full),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(DiaryIconSize.i16).clip(DiaryShapes.full).background(colors.textTertiary)) {
                    // X는 원보다 한 단계 작게. 같은 크기면 X가 원을 꽉 채워 커 보임
                    // (iOS 검색칸 지우기도 X가 원의 3분의 1 남짓)
                    DiaryIcon(
                        DiaryIcons.Close,
                        contentDescription = clearLabel,
                        tint = colors.canvas,
                        modifier = Modifier.align(Alignment.Center),
                        size = DiaryIconSize.i12
                    )
                }
            }
        }
    }
}
