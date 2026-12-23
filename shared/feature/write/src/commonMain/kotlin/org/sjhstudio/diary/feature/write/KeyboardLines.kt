package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState

/**
 * 안드로이드 입력칸과 편집기 사이에서 글을 옮김
 * 편집기는 줄 사이를 공백으로 들고 있음. 그대로 넘기면 줄을 바꿀 때마다 키보드가 든 글과 달라
 * 입력칸이 키보드를 다시 연결하고, 그사이 친 글자를 버림. 그래서 줄 사이를 줄바꿈으로 바꿔 넘김
 */
internal class KeyboardLines(private val state: RichTextState) {
    /** 입력칸이 든 글. 편집기가 글머리를 넣거나 빼면 다시 그릴 때까지 편집기의 글과 다름 */
    var held: TextFieldValue by mutableStateOf(shown(state.keyboardValue))
        private set

    /** 입력칸에 넘길 값. 편집기의 글과 길이가 같음 */
    fun shown(value: TextFieldValue): TextFieldValue {
        val text = value.text.toCharArray()
        for (line in state.annotatedString.paragraphStyles) {
            if (line.start in 1..text.size) text[line.start - 1] = '\n'
        }
        return value.copy(text = text.concatToString())
    }

    /** 입력칸을 [value]로 다시 그림 */
    fun drawn(value: TextFieldValue) {
        held = value
    }

    /** 입력칸이 바꾼 글을 편집기의 글로 바꿈. 입력칸이 들고 있던 글과 다른 곳만 편집기의 같은 자리에 넣음 */
    fun receive(new: TextFieldValue): TextFieldValue {
        val old = held
        held = new
        val place = Places(old, shown(state.keyboardValue))
        val text = state.keyboardValue.text
        if (new.text == old.text) {
            return new.copy(text, place.of(new.selection), new.composition?.let(place::of))
        }
        val change = changeOf(old, new.text)
        val start = place.of(change.min)
        val end = place.of(change.max)
        val typedEnd = new.text.length - (old.text.length - change.max)
        val typed = text.take(start) + new.text.substring(change.min, typedEnd) + text.drop(end)

        fun moved(at: Int) = when {
            at < change.min -> place.of(at)
            at <= typedEnd -> start + at - change.min
            else -> typed.length - (new.text.length - at)
        }

        fun TextRange.moved() = TextRange(moved(this.start), moved(this.end))
        return TextFieldValue(typed, new.selection.moved(), new.composition?.moved())
    }

    /**
     * [old]에서 바뀐 범위. 글자는 커서 자리에서 바뀌므로 커서 뒤가 그대로면 거기까지로 봄
     * 줄바꿈 옆에 줄바꿈을 치거나 겹친 글자를 지우면 글만 견주어서는 어느 것이 바뀌었는지 알 수 없음
     */
    private fun changeOf(old: TextFieldValue, new: String): TextRange {
        val picked = old.selection
        val after = old.text.drop(picked.max)
        if (new.endsWith(after)) {
            return TextRange(old.text.take(picked.min).commonPrefixWith(new.dropLast(after.length)).length, picked.max)
        }
        val start = old.text.commonPrefixWith(new).length
        val same = old.text.drop(start).commonSuffixWith(new.drop(start)).length
        return TextRange(start, old.text.length - same)
    }

    /** 입력칸이 든 글 [from]의 자리를 편집기의 글 [to]의 자리로 바꿈. 편집기가 바꾼 글머리는 두 글이 같은 앞부분과 커서 사이에 있음 */
    private class Places(from: TextFieldValue, to: TextFieldValue) {
        private val caret = from.selection.min
        private val same = from.text.commonPrefixWith(to.text).length
        private val moved = if (from.text == to.text &&
            (!from.selection.collapsed || !to.selection.collapsed)
        ) {
            0
        } else {
            to.selection.min - caret
        }

        fun of(range: TextRange) = TextRange(of(range.start), of(range.end))

        /** 커서 바로 앞 글자는 커서에서 셈. 새 글머리 뒤에서 지우면 글머리를 지움 */
        fun of(at: Int): Int = if (at > same || at >= caret - 1) (at + moved).coerceAtLeast(0) else at
    }
}
