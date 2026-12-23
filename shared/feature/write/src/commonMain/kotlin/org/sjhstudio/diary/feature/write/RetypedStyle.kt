@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState

/**
 * iOS 한글 키보드가 음절을 바꿔 넣는 동안 서식을 이어 감
 * 키보드는 앞 글자와 쓰던 음절을 함께 골라 지운 뒤, 앞 글자와 새 음절을 차례로 다시 넣음
 * 받침이 넘어가면 새 음절이 두 자가 됨(`한` 다음 `ㅏ`는 `하나`)
 * 편집기는 글자를 지우면 그 글자의 서식과 고른 서식을 함께 비움
 * 그래서 다시 넣는 글자는 지우기 전 서식을, 새로 시작하는 글자는 고른 서식을 따르게 함
 * 이 순서는 키 한 번 안에서 끝남. 키가 끝나면 [endKey]로 비움
 */
internal class RetypedStyle(private val state: RichTextState) {
    private var step: Step? = null

    val isWaiting get() = step != null

    fun change(new: TextFieldValue) {
        val old = state.textFieldValue
        val typed = typed(old, new)
        val last = step
        step = when {
            last is Step.Picked && last.range == old.selection ->
                if (removes(old, new)) remove(old, new, last.next) else replace(old, new, last.next)

            last is Step.Removed && typed.startsWith(last.kept) -> restore(new, last)

            last is Step.Waiting && typed.isNotEmpty() -> compose(new, last.next)

            else -> pass(old, new, last?.next ?: state.currentSpanStyle)
        }
    }

    /** 지우기만 하고 끝난 키는 고른 서식을 그대로 둠 */
    fun endKey() {
        val last = step ?: return
        step = null
        if (last !is Step.Picked) state.typeWith(last.next)
    }

    private fun pass(old: TextFieldValue, new: TextFieldValue, next: SpanStyle): Step? {
        state.input(new)
        return if (isPick(old, state.textFieldValue)) Step.Picked(state.selection, next) else null
    }

    private fun remove(old: TextFieldValue, new: TextFieldValue, next: SpanStyle): Step {
        val (start, end) = old.selection.min to old.selection.max
        val kept = old.text.substring(start, end - 1)
        val keptStyle = state.getSpanStyle(TextRange(start, start + 1))
        val syllable = state.getSpanStyle(TextRange(end - 1, end))
        state.input(new)
        return if (kept.isEmpty()) wait(syllable, next) else Step.Removed(kept, keptStyle, syllable, next)
    }

    /** 앞 글자를 다시 넣음. 새 음절까지 한 번에 오면 이어서 넣음 */
    private fun restore(new: TextFieldValue, removed: Step.Removed): Step? {
        val end = state.selection.min + removed.kept.length
        insert(new, end, removed.keptStyle)
        val waiting = wait(removed.syllable, removed.next)
        return if (new.selection.max > end) compose(new, waiting.next) else waiting
    }

    private fun wait(syllable: SpanStyle, next: SpanStyle): Step.Waiting {
        state.typeWith(syllable)
        return Step.Waiting(next)
    }

    /** 첫 음절은 쓰던 음절이고 그 뒤는 새로 시작하는 음절. 추천에서 고른 이모지는 쓰던 음절이 아님 */
    private fun compose(new: TextFieldValue, next: SpanStyle): Step? {
        val start = state.selection.min
        val end = if (new.text[start].isHangul()) start + 1 else start
        if (end > start) insert(new, end, state.currentSpanStyle)
        if (new.selection.max > end) insert(new, new.selection.max, next)
        state.typeWith(next)
        return null
    }

    /** 하드웨어 키보드는 고른 음절을 지우지 않고 바로 바꿈. 같은 음절로 확정하면 글이 그대로임 */
    private fun replace(old: TextFieldValue, new: TextFieldValue, next: SpanStyle): Step? {
        state.input(new)
        val now = state.textFieldValue
        if (now.text != old.text || now.selection == TextRange(old.selection.max)) state.typeWith(next)
        return null
    }

    /** 커서부터 [end]까지의 글자를 [style]로 넣음 */
    private fun insert(new: TextFieldValue, end: Int, style: SpanStyle) {
        state.typeWith(style)
        val rest = new.text.substring(new.selection.max)
        state.input(TextFieldValue(new.text.substring(0, end) + rest, TextRange(end)))
    }

    /** [next]는 새로 시작하는 글자의 서식 */
    private sealed interface Step {
        val next: SpanStyle

        /** 바꿀 글자를 고름 */
        class Picked(val range: TextRange, override val next: SpanStyle) : Step

        /** 지움. 앞 글자([kept])가 돌아오기를 기다림 */
        class Removed(val kept: String, val keptStyle: SpanStyle, val syllable: SpanStyle, override val next: SpanStyle) : Step

        /** 새 음절을 기다림 */
        class Waiting(override val next: SpanStyle) : Step
    }
}

/** 커서 바로 앞의 한글 한 자를 고름. 앞 글자가 있으면 그 글자까지 고름 */
private fun isPick(old: TextFieldValue, now: TextFieldValue): Boolean {
    val picked = now.selection
    val endsAtCaret = old.selection == TextRange(picked.max) && !picked.collapsed
    if (now.text != old.text || !endsAtCaret) return false
    return now.text[picked.max - 1].isHangul() && isOneLetter(now.text.substring(picked.min, picked.max - 1))
}

/** 이모지는 한 글자가 여러 칸이지만 첫 칸 뒤에 글자나 공백이 없음 */
private fun isOneLetter(text: String) = text.drop(1).none { it.isLetter() || it.isWhitespace() }

/** 고른 글자만 지움 */
private fun removes(old: TextFieldValue, new: TextFieldValue) = new.selection == TextRange(old.selection.min) &&
    new.text.length == old.text.length - old.selection.length

/** 커서 자리에 새로 넣은 글자. 자동 수정처럼 글이 짧아지면 넣은 것이 아님 */
internal fun typed(old: TextFieldValue, new: TextFieldValue): String {
    val grown = new.text.length - old.text.length
    val inserts = grown > 0 && new.selection == TextRange(old.selection.min + grown)
    return if (inserts) new.text.substring(old.selection.min, new.selection.max) else ""
}

/** 한글 자모나 완성된 음절. 두 범위 사이에는 한자가 있음 */
internal fun Char.isHangul() = this in 'ㄱ'..'ㆎ' || this in '가'..'힣'
