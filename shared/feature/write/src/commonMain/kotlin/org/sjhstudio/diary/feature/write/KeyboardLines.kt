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
    private val lines by derivedStateOf { state.lines() }

    /** 둘째 줄부터의 표시. 첫 줄은 글에 남김. 글 맨 앞에서는 키보드가 지우기를 보내지 않아 표시를 지울 수 없음 */
    private val marks by derivedStateOf { HiddenMarks(lines.drop(1).map(state::markOf).filterNot { it.collapsed }) }

    /**
     * 표시 대신 폭이 없는 공백을 넣은 줄. 커서를 항목 맨 앞에 두면 넣음
     * 키보드는 지우기를 누르면 글자 하나가 지워진다고 봄. 지울 글자가 없으면 삼성 키보드는 윗줄과 이어진 것으로 보고 윗줄 낱말을 다시 넣음
     */
    private var spaced: Int? by mutableStateOf(null)

    /** 넘길 글에서 뺀 표시 */
    val hidden by derivedStateOf {
        marks.copy(spaced = spaced?.let(lines::getOrNull)?.let(state::markOf)?.takeUnless { it.collapsed })
    }

    /** 입력칸이 든 글. 편집기가 글머리를 넣거나 빼면 다시 그릴 때까지 편집기의 글과 다름 */
    private var held by mutableStateOf(FieldText(shown(state.keyboardValue), space = null))

    /** [held]를 받았을 때 그린 글. 키보드가 아는 글 */
    private var known = held.value

    /** 마지막에 받은 것이 글자인지. 줄바꿈과 공백, 지우기는 조합이 끝난 뒤에 옴 */
    private var letters = false

    /** 커서를 옮긴 뒤로 글을 치는 중인지 */
    private var typing = false

    /** 바로 앞의 [held]와 [known] */
    private var last = held.value to known

    /** 입력칸에 넘길 값 */
    fun shown(value: TextFieldValue): TextFieldValue = value.shownBy(hidden)

    private fun TextFieldValue.shownBy(hidden: HiddenMarks): TextFieldValue =
        copy(text = hidden.shown(state.withLineBreaks(text)), selection = hidden.shown(selection))

    /**
     * 입력칸을 다시 그릴 값
     * 공백을 넣거나 빼면 뒤의 글이 한 칸 밀림. 치는 중에는 키보드가 센 커서와, 글을 고르는 중에는 끌기를 시작한 자리와 어긋나 그대로 둠
     */
    fun redraw(): TextFieldValue {
        val keeps = (typing || !state.selection.collapsed) && known == shown(state.keyboardValue)
        spaced = itemAtCaret() ?: spaced.takeIf { keeps }
        return draw()
    }

    /** 공백을 뺀 값 */
    fun withoutSpace(): TextFieldValue {
        spaced = null
        return draw()
    }

    private fun draw(): TextFieldValue {
        last = held.value to known
        known = shown(state.keyboardValue)
        held = FieldText(known, hidden.space)
        return known
    }

    /** 커서가 글이 있는 항목의 맨 앞에 있으면 그 줄. 표시 앞과 뒤는 화면에서 같은 자리임 */
    private fun itemAtCaret(): Int? {
        val caret = state.selection
        val mark = marks.marks.firstOrNull { caret.collapsed && caret.min in it.min..it.max } ?: return null
        return lines.indexOfFirst { it.start == mark.min && it.body.max > mark.max }.takeIf { it > 0 }
    }

    /**
     * 편집기가 받은 글로 바꾼 값. 입력칸에 바로 넣어도 되면 돌려줌
     * 조합 중인 글을 바꾸면 입력칸이 키보드를 다시 연결함. 글자는 조합 중일 수 있어 확정할 때 넣음
     * 바로 넣으면 안드로이드는 넣기 전과 다른 커서만 키보드에 알리고, 마지막에 알린 자리면 알리지 않음
     * 커서가 두 자리와 모두 다를 때만 바로 넣고, 아니면 입력칸이 옮긴 커서를 먼저 알리고 다시 그릴 때 넣음
     */
    fun settle(): TextFieldValue? {
        val told = known.selection
        known = shown(state.keyboardValue)
        if (letters || known.selection == told || known.selection == held.value.selection) return null
        held = FieldText(known, hidden.space)
        return known
    }

    /**
     * 입력칸의 글을 화면에 그릴 글로 바꿈
     * 입력칸은 바뀌기 앞뒤의 글을 모두 그려 보고 커서가 다를 때만 키보드에 알리므로, 앞의 글은 그때 그린 글로 돌려줌
     */
    fun drawnFrom(text: String, selection: TextRange): TextFieldValue? = when {
        held.value.text == text && held.value.selection == selection -> shown(state.keyboardValue)
        last.first.text == text && last.first.selection == selection -> last.second
        else -> null
    }

    /** 항목 맨 앞의 지우기와 첫 글자가 함께 오면 표시를 먼저 지우고 같은 줄에 입력 */
    fun endingItem(entered: TextFieldValue): TextFieldValue? {
        val from = held.value
        val at = from.selection.min
        val caret = state.selection.min
        val first = state.markOf(lines.first())
        // 지우면 표시가 없어지는 글자. 첫 줄은 표시의 공백, 둘째 줄부터는 줄바꿈이나 넣어 둔 공백
        val afterMark = if (!first.collapsed && first.max == caret) {
            at == caret
        } else {
            (held.space == at - 1 || from.text.getOrNull(at - 1) == '\n') && marks.marks.any { it.max == caret }
        }
        return when {
            !from.selection.collapsed || !afterMark -> null
            entered.text.length < from.text.length || entered.text.getOrNull(at - 1) == '\n' -> null
            changeOf(from, entered) != TextRange(at - 1, at) -> null
            else -> TextFieldValue(from.text.removeRange(at - 1, at), TextRange(at - 1))
        }
    }

    /** 입력칸이 바꾼 글을 편집기의 글로 바꿈. 입력칸이 들고 있던 글과 다른 곳만 편집기의 같은 자리에 넣음 */
    fun receive(entered: TextFieldValue): TextFieldValue {
        val before = held
        held = before.edited(entered)
        last = before.value to known
        typing = entered.text != before.value.text || (typing && entered.selection == before.value.selection)
        if (held.space == null) spaced = null
        val old = before.bare
        val new = held.typedOn(before)
        val place = Places(old, state.keyboardValue.shownBy(marks), marks, state.selection)
        val text = state.keyboardValue.text
        letters = false
        if (new.text == old.text) {
            return new.copy(text, place.of(new.selection), new.composition?.let(place::of))
        }
        val change = changeOf(old, new)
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

    /** 첫 줄의 표시는 글에 있어, 커서를 옮기거나 윗줄을 지우면 커서가 그 앞에 올 수 있음. 둘째 줄부터처럼 표시 바로 뒤에 둠 */
    fun leaveFirstMark() {
        val mark = state.markOf(lines.first())
        if (state.selection.collapsed && state.selection.min < mark.max) state.selection = TextRange(mark.max)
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

        /** 빈 글머리를 지운 직후에는 본문에만 줄바꿈이 남음. 키보드가 여러 자를 다시 조합해도 줄바꿈 뒤부터 바꿈 */
        private fun now(at: Int): Int {
            val afterBreak = at == same && moved == 1 && to.text.getOrNull(at) == '\n'
            return if (afterBreak || at > same || at >= caret - 1) (at + moved).coerceIn(0, to.text.length) else at
        }
    }
}
