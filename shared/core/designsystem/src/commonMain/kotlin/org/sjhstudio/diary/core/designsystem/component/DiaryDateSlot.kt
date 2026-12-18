package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 기간 고르기에서 다음에 채울 칸 */
enum class DiaryDateSlot { Start, End }

/**
 * 기간 달력 위의 시작일·종료일 두 칸
 * 두 날짜를 나란히 놓고 다음에 고를 칸에만 테마색을 입힌다.
 * Material 3 기간 달력의 머리, 숙소 앱의 체크인·체크아웃 칸과 같은 방식
 * 고른 날짜는 그 칸에 바로 들어감
 * [onEnd]가 null이면 종료일 칸을 누를 수 없음(시작일을 고르기 전)
 */
@Composable
fun DiaryDateSlots(
    startLabel: String,
    start: String?,
    endLabel: String,
    end: String?,
    placeholder: String,
    active: DiaryDateSlot?,
    onStart: () -> Unit,
    onEnd: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        Slot(startLabel, start, placeholder, active == DiaryDateSlot.Start, onStart, Modifier.weight(1f).fillMaxHeight())
        Slot(endLabel, end, placeholder, active == DiaryDateSlot.End, onEnd, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun Slot(
    label: String,
    value: String?,
    placeholder: String,
    active: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val shape = DiaryShapes.r16
    Column(
        modifier
            .diaryPress(interaction, colors.textPrimary, shape)
            .clip(shape)
            .background(if (active) colors.selected else colors.sunken)
            .semantics { selected = active }
            .clickable(enabled = onClick != null, interactionSource = interaction, indication = null, role = Role.Button) {
                onClick?.invoke()
            }
            .padding(DiarySpacing.x4),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x0_5)
    ) {
        val labelColor = if (active) colors.accentText else colors.textSecondary
        val valueColor = when {
            active -> colors.accentText
            value == null -> colors.textSecondary
            else -> colors.textPrimary
        }
        BasicText(label, style = typography.captionStrong.copy(color = labelColor))
        BasicText(
            (value ?: placeholder).replace('\u00a0', ' '),
            style = (if (active || value != null) typography.bodyStrong else typography.body).copy(color = valueColor)
        )
    }
}
