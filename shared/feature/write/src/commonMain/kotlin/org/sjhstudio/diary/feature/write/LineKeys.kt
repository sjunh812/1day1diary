package org.sjhstudio.diary.feature.write

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * 연결한 키보드로 줄을 오르내림
 * 입력칸은 줄 사이 공백도 글자로 세어, 짧은 줄로 가면 그다음 줄 맨 앞에 커서를 두거나 본문 밖으로 내보냄
 * iOS는 앱이 위아래 키를 처리해도 커서를 스스로 옮기므로([movedBySystem]) 옮긴 자리를 바로잡음
 */
internal class LineKeys(private val input: EditorInput, private val movedBySystem: Boolean) {
    /** 짧은 줄을 지나도 지킬 가로 자리와, 그 자리로 옮긴 선택 */
    private var x = 0f
    private var moved: TextRange? = null

    /** 마지막에 누른 위아래 키의 방향. iOS는 빨리 치면 키를 뗀 뒤에 커서를 옮겨 다음 키까지 기억 */
    private var step = 0

    fun track(event: KeyEvent) {
        if (event.type != KeyEventType.KeyDown || event.key == Key.ShiftLeft || event.key == Key.ShiftRight) return
        step = if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) 0 else directionOf(event.key)
    }

    /** 키가 옮길 선택. 갈 줄이 없으면 null이고, 글의 처음과 끝은 입력칸이 처리 */
    fun move(event: KeyEvent): (() -> Unit)? {
        val layout = input.layout()
        val line = layout?.targetOf(event.key)
        return if (line == null) null else ({ go(layout, line, event.isShiftPressed) })
    }

    private fun TextLayoutResult.targetOf(key: Key): Int? = when {
        key == Key.PageUp -> 0
        key == Key.PageDown -> lineCount - 1
        movedBySystem || directionOf(key) == 0 -> null
        else -> (getLineForOffset(shown().selection.end) + directionOf(key)).takeIf { it in 0 until lineCount }
    }

    private fun go(layout: TextLayoutResult, line: Int, extend: Boolean) {
        val value = shown()
        val selection = value.selection
        if (selection != moved) x = layout.getCursorRect(selection.end).left
        val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2
        val caret = layout.within(line, layout.getOffsetForPosition(Offset(x, y)).coerceAtMost(value.text.length))
        input.apply(value.copy(selection = TextRange(if (extend) selection.start else caret, caret)))
        moved = shown().selection
    }

    /** 입력칸에 그린 글과 자리가 같은 값 */
    private fun shown() = input.shown(input.state.keyboardValue)

    /** iOS가 가려던 줄을 넘겨 그다음 줄 맨 앞에 둔 커서를 가려던 줄 끝으로 되돌림 */
    fun correct(new: TextFieldValue): TextFieldValue {
        val state = input.state
        val layout = if (movedBySystem && step != 0 && new.text == state.annotatedString.text) input.layout() else null
        if (layout == null) return new
        val picked = new.selection
        val caret = picked.endNotIn(state.selection)
        val line = layout.getLineForOffset(state.selection.endNotIn(picked)) + step
        val passed = line >= 0 && layout.startsLine(line + 1, caret)
        return if (passed) new.copy(selection = picked.withEnd(caret, layout.within(line, caret))) else new
    }
}

private fun directionOf(key: Key): Int = when (key) {
    Key.DirectionUp -> -1
    Key.DirectionDown -> 1
    else -> 0
}

/** [other]에 없는 쪽 끝. 고른 범위에서 움직인 끝을 찾음 */
private fun TextRange.endNotIn(other: TextRange): Int = if (start == other.start || start == other.end) end else start

/** [from]에 있던 끝을 [to]로 옮김 */
private fun TextRange.withEnd(from: Int, to: Int) = TextRange(if (start == from) to else start, if (end == from) to else end)

/** iOS의 getLineStart는 글 끝 빈 줄에서 한 글자 앞을 돌려줘, 앞 글자의 줄과 비교 */
private fun TextLayoutResult.startsLine(line: Int, offset: Int): Boolean =
    getLineForOffset(offset) == line && getLineForOffset(offset - 1) < line

/** [offset]이 [line] 다음 줄 맨 앞이면 [line]의 끝 */
private fun TextLayoutResult.within(line: Int, offset: Int): Int = when {
    getLineForOffset(offset) <= line -> offset

    layoutInput.text[offset - 1].isWhitespace() -> offset - 1

    // 띄어쓰기 없이 넘어간 줄의 끝은 다음 줄 맨 앞과 같은 자리라 마지막 글자 앞에 둠
    else -> {
        val last = getBoundingBox(offset - 1)
        getOffsetForPosition(Offset(last.left, last.center.y))
    }
}
