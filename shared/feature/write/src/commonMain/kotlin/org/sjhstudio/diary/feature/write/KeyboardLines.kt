package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.ui.HiddenMarks

/**
 * 안드로이드 입력칸과 편집기 사이에서 글을 옮김
 * 키보드는 친 글자만큼만 커서가 옮겨 갈 것으로 봄. 앱이 글을 더 바꾸면 조합 중인 한글을 놓쳐 자모가 나뉘거나 빠짐
 * 그래서 편집기가 공백으로 든 줄 사이는 줄바꿈으로 바꾸고, 줄 앞에 넣는 글머리와 체크리스트 표시는 빼고 넘김([hidden])
 */
internal class KeyboardLines(private val state: RichTextState) {
    /** 넘길 글에서 뺀 표시. 첫 줄은 남김. 글 맨 앞에서는 키보드가 지우기를 보내지 않아 표시를 지울 수 없음 */
    val hidden by derivedStateOf { HiddenMarks(state.lines().drop(1).map(state::markOf).filterNot { it.collapsed }) }

    /** 입력칸이 든 글. 편집기가 글머리를 넣거나 빼면 다시 그릴 때까지 편집기의 글과 다름 */
    private var held: TextFieldValue by mutableStateOf(shown(state.keyboardValue))

    /** [held]를 받았을 때 그린 글. 키보드가 아는 글 */
    private var known = held

    /** 마지막에 받은 것이 글자인지. 줄바꿈과 공백, 지우기는 조합이 끝난 뒤에 옴 */
    private var letters = false

    /** 바로 앞의 [held]와 [known] */
    private var last = held to known

    /** 입력칸에 넘길 값 */
    fun shown(value: TextFieldValue): TextFieldValue {
        val text = value.text.toCharArray()
        for (line in state.annotatedString.paragraphStyles) {
            if (line.start in 1..text.size) text[line.start - 1] = '\n'
        }
        return value.copy(text = hidden.shown(text.concatToString()), selection = hidden.shown(value.selection))
    }

    /** 입력칸을 [value]로 다시 그림 */
    fun drawn(value: TextFieldValue) {
        last = held to known
        held = value
        known = value
    }

    /**
     * 편집기가 받은 글로 바꾼 값. 입력칸에 바로 넣어도 되면 돌려줌
     * 조합 중인 글을 바꾸면 입력칸이 키보드를 다시 연결함. 글자는 조합 중일 수 있어 확정할 때 넣음
     * 안드로이드는 커서가 마지막에 알린 자리로 돌아오면 알리지 않음. 키보드가 옮긴 커서를 먼저 알리고 다시 그릴 때 넣음
     */
    fun settle(): TextFieldValue? {
        val told = known.selection
        known = shown(state.keyboardValue)
        val returned = known.selection == told && held.selection != told
        if (letters || returned) return null
        held = known
        return known
    }

    /**
     * 입력칸의 글을 화면에 그릴 글로 바꿈
     * 입력칸은 바뀌기 앞뒤의 글을 모두 그려 보고 커서가 다를 때만 키보드에 알리므로, 앞의 글은 그때 그린 글로 돌려줌
     */
    fun drawnFrom(text: String, selection: TextRange): TextFieldValue? = when {
        held.text == text && held.selection == selection -> shown(state.keyboardValue)
        last.first.text == text && last.first.selection == selection -> last.second
        else -> null
    }

    /** 입력칸이 바꾼 글을 편집기의 글로 바꿈. 입력칸이 들고 있던 글과 다른 곳만 편집기의 같은 자리에 넣음 */
    fun receive(new: TextFieldValue): TextFieldValue {
        val old = held
        last = old to known
        held = new
        val place = Places(old, shown(state.keyboardValue), hidden, state.selection)
        val text = state.keyboardValue.text
        letters = false
        if (new.text == old.text) {
            return new.copy(text, afterFirstMark(place.of(new.selection)), new.composition?.let(place::of))
        }
        val change = changeOf(old, new.text)
        val typedEnd = new.text.length - (old.text.length - change.max)
        val added = new.text.substring(change.min, typedEnd)
        letters = added.isNotEmpty() && !added.last().isWhitespace()
        val replaced = when {
            old.selection != TextRange(change.max) -> place.of(change)
            added.isEmpty() && old.text.substring(change.min, change.max) == "\n" -> place.beforeCaret(change.max)
            else -> TextRange(place.of(change.min), place.of(change.max))
        }
        val typed = text.replaceRange(replaced.min, replaced.max, added)

        fun moved(at: Int) = when {
            at < change.min -> place.of(at)
            at <= typedEnd -> replaced.min + at - change.min
            else -> place.of(at - new.text.length + old.text.length) + typed.length - text.length
        }

        fun TextRange.moved() = TextRange(moved(this.start), moved(this.end))
        return TextFieldValue(typed, new.selection.moved(), new.composition?.moved())
    }

    /** 첫 줄의 표시는 글에 있어 커서가 그 앞에 올 수 있음. 둘째 줄부터처럼 표시 바로 뒤에 둠 */
    private fun afterFirstMark(picked: TextRange): TextRange =
        if (picked.collapsed) TextRange(maxOf(picked.start, state.markOf(state.lines().first()).max)) else picked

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

    /**
     * 입력칸이 든 글 [from]의 자리를 편집기의 자리로 바꿈. [to]는 지금 넘길 글
     * 편집기가 바꾼 곳은 두 글이 같은 앞부분과 커서 사이에 있음. [picked]는 편집기가 고른 범위
     */
    private class Places(
        from: TextFieldValue,
        private val to: TextFieldValue,
        private val hidden: HiddenMarks,
        private val picked: TextRange
    ) {
        private val caret = from.selection.min
        private val same = from.text.commonPrefixWith(to.text).length
        private val moved = if (from.text == to.text &&
            (!from.selection.collapsed || !to.selection.collapsed)
        ) {
            0
        } else {
            to.selection.min - caret
        }

        fun of(range: TextRange): TextRange {
            val shown = TextRange(now(range.start), now(range.end))
            if (shown == to.selection) return picked
            // 줄 맨 앞에서 끝나면 그 앞줄까지 줄째 고른 것
            val wholeLines = shown.max > 0 && to.text[shown.max - 1] == '\n'
            return hidden.held(shown, wholeLines, toEnd = shown.max == to.text.length)
        }

        fun of(at: Int) = of(TextRange(at)).start

        /** 줄 맨 앞에서 지운 글자. 뺀 표시가 있으면 줄을 잇지 않고 표시를 지움 */
        fun beforeCaret(at: Int) = hidden.held(now(at)).let { TextRange((it - 1).coerceAtLeast(0), it) }

        /** 커서 바로 앞 글자는 커서에서 셈. 새 글머리 뒤에서 지우면 글머리를 지움 */
        private fun now(at: Int): Int = if (at > same || at >= caret - 1) (at + moved).coerceIn(0, to.text.length) else at
    }
}
