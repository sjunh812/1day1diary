package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/**
 * 넘칠 때만 글자를 줄임. 들어가면 토큰 크기 그대로
 * 줄여도 안 들어가면 말줄임과 함께 써서 잘린 것을 보임
 */
fun shrinkToFit(style: TextStyle, minScale: Float = MIN_SCALE): TextAutoSize = ShrinkToFit(style.fontSize, minScale)

// 큰 크기부터 재어 처음 들어가는 크기를 씀
// TextAutoSize.StepBased는 말줄임 여부만 보는데, iOS는 말줄임된 줄도 아니라고 답해 글자가 줄지 않음
private data class ShrinkToFit(private val full: TextUnit, private val minScale: Float) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        for (step in 0 until STEPS) {
            val size = full * (1f - (1f - minScale) * step / STEPS)
            if (!performLayout(constraints, text, size).overflowed()) return size
        }
        return full * minScale
    }
}

private fun TextLayoutResult.overflowed(): Boolean = didOverflowWidth || didOverflowHeight ||
    (layoutInput.overflow == TextOverflow.Ellipsis && lineCount > 0 && isLineEllipsized(lineCount - 1))

/** 12sp를 0.7까지 줄일 때 한 단계가 0.36sp */
private const val STEPS = 10

/** 더 작으면 읽히지 않는 한계 */
private const val MIN_SCALE = 0.7f
