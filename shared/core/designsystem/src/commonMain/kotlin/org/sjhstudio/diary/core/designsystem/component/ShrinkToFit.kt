package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit

/**
 * 넘치거나 낱말이 줄 끝에서 쪼개질 때만 글자를 줄임. 들어가면 토큰 크기 그대로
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
        // 고른 크기로 재고 끝내야 Compose가 글자 캐시를 원래 크기로 되돌림
        // 아니면 다음 최소 폭이 줄인 크기에서 다시 줄여 잡혀 글이 잘림
        return (full * minScale).also { performLayout(constraints, text, it) }
    }
}

// 한 줄의 높이는 글자를 줄여도 낮아지지 않아 높이는 여러 줄일 때만 봄
private fun TextLayoutResult.overflowed(): Boolean = didOverflowWidth || multiParagraph.didExceedMaxLines ||
    (lineCount > 1 && didOverflowHeight) || splitsWord() ||
    (layoutInput.overflow == TextOverflow.Ellipsis && lineCount > 0 && isLineEllipsized(lineCount - 1))

/** [width] 안에서 [maxLines]줄을 넘지 않고 낱말 중간에서도 끊기지 않음 */
fun TextMeasurer.fitsWords(text: String, style: TextStyle, width: Int, maxLines: Int, direction: LayoutDirection): Boolean =
    measure(text, style, maxLines = maxLines, constraints = Constraints(maxWidth = width.coerceAtLeast(0)), layoutDirection = direction)
        // Android는 넘친 줄을 세지 않아 끊긴 자리가 보이지 않음
        .run { !hasVisualOverflow && !splitsWord() }

/** 줄이 낱말 안에서 바뀜. iOS는 띄어쓰기 없는 글의 최소 폭을 글 전체로 재어 폭 대신 줄 끝을 봄 */
internal fun TextLayoutResult.splitsWord(): Boolean {
    val text = layoutInput.text.text
    return (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && !canBreak(text[end - 1], text[end])
    }
}

/**
 * 공백·하이픈 뒤와 한자·가나 앞뒤만 줄을 바꿔도 됨
 * 가타카나 사이는 외래어 한 낱말이라 안 됨("バック/アップ")
 */
private fun canBreak(before: Char, after: Char): Boolean = when {
    before in BREAK_AFTER -> true
    before.isKatakana() && after.isKatakana() -> false
    else -> before.isCjk() || after.isCjk()
}

private fun Char.isCjk(): Boolean = this in KANA || this in HAN

private fun Char.isKatakana(): Boolean = this in KATAKANA && this != KATAKANA_DOT

private const val BREAK_AFTER = " \n-"
private val KANA = '\u3040'..'\u30FF'
private val KATAKANA = '\u30A1'..'\u30FF'
private const val KATAKANA_DOT = '\u30FB'
private val HAN = '\u3400'..'\u9FFF'

/** 12sp를 0.7까지 줄일 때 한 단계가 0.36sp */
private const val STEPS = 10

/** 더 작으면 읽히지 않는 한계 */
private const val MIN_SCALE = 0.7f
