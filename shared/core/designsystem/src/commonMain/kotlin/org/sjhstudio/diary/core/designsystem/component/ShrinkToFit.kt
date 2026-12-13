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
fun shrinkToFit(style: TextStyle, minScale: Float = MIN_SCALE): TextAutoSize =
    ShrinkToFit(style.fontSize, TextAutoSize.StepBased(minFontSize = style.fontSize * minScale, maxFontSize = style.fontSize))

// 단계 계산의 소수 오차로 다 들어가는 글이 한 단계 작아지지 않게 원래 크기부터 잼
private data class ShrinkToFit(private val full: TextUnit, private val steps: TextAutoSize) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        if (!performLayout(constraints, text, full).overflowed()) return full
        return with(steps) { getFontSize(constraints, text) }
    }
}

private fun TextLayoutResult.overflowed(): Boolean = when (layoutInput.overflow) {
    TextOverflow.Ellipsis -> lineCount > 0 && isLineEllipsized(lineCount - 1)
    else -> didOverflowWidth || didOverflowHeight
}

/** 더 작으면 읽히지 않는 한계 */
private const val MIN_SCALE = 0.7f
