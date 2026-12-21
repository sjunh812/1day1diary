package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/**
 * 넘치거나 낱말이 줄 끝에서 쪼개질 때만 글자를 줄임. 들어가면 토큰 크기 그대로
 * 줄여도 안 들어가면 말줄임과 함께 써서 잘린 것을 보임
 */
fun shrinkToFit(style: TextStyle, minScale: Float = MIN_SCALE): TextAutoSize = ShrinkToFit(style.fontSize, minScale)

/** 한 줄로 고정한 칸에서 글자뿐 아니라 줄 높이도 함께 맞춤 */
@Composable
fun TextStyle.fixedLabelStyle(): TextStyle {
    val scale = (MAX_LABEL_SCALE / LocalDensity.current.fontScale).coerceAtMost(1f)
    return if (scale == 1f) this else copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
}

private const val MAX_LABEL_SCALE = 1.3f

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

private fun TextLayoutResult.overflowed(): Boolean = didOverflowWidth || didOverflowHeight || splitsWord() ||
    (layoutInput.overflow == TextOverflow.Ellipsis && lineCount > 0 && isLineEllipsized(lineCount - 1))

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
