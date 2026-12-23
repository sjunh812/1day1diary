@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.platform.currentPlatform

private const val SHOWN_TAG = "shown"

/**
 * 키보드 입력을 편집기에 넘김
 * iOS 한글 키보드는 공백 뒤 글자를 조합할 때 공백과 글자를 함께 골라 지운 뒤 공백과 새 글자를 다시 넣음
 * 편집기는 줄바꿈과 목록 기호 뒤를 공백으로 들고 있어, 이 순서를 그대로 받으면 줄이 합쳐지고 목록 기호가 깨짐
 * 그래서 공백은 그대로 두고 글자만 바꿈
 * 바꿔 넣는 글자의 서식은 [RetypedStyle]이 이어 감
 * 이 순서는 키 한 번 안에서 끝남. [onKeyEnd]는 그 키의 입력을 모두 받은 뒤에 넘긴 일을 부름
 * 안드로이드는 이 순서로 입력하지 않아 [fixKeyboard]가 꺼져 있고 줄 사이만 바꿔 넘김([lines])
 */
internal class EditorInput(
    private val state: RichTextState,
    private val fixKeyboard: Boolean = currentPlatform.isIOS,
    private val onKeyEnd: (() -> Unit) -> Unit
) {
    /** 안드로이드 입력칸의 줄. iOS는 없음 */
    val lines: KeyboardLines? = if (fixKeyboard) null else KeyboardLines(state)

    /** 입력칸에 닿은 손가락의 자리. 뗀 이벤트가 끝나면 비움 */
    var finger: Offset? = null

    /** 지켜야 할 공백 바로 뒤 위치. 키보드가 공백과 글자를 고른 동안만 있음 */
    private var kept: Int? = null

    /** 키보드가 다시 넣을 공백의 위치 */
    private var echoed: Int? = null

    private val style = RetypedStyle(state)

    /** 풀리거나 지워지기 직전에 고른 글. 입력칸은 복사하면 고른 것을 풀고, 잘라내면 글을 지운 뒤에 클립보드에 넣음 */
    private var picked: CopiedText? = null

    /** 복사하거나 잘라낸 글 */
    fun copied(): CopiedText? = if (state.selection.collapsed) picked else state.textIn(state.selection)

    fun apply(value: TextFieldValue) {
        // 라이브러리는 휴대폰의 선택을 모두 손가락으로 끈 것으로 보아, 키보드로 줄을 골라도 끝의 줄바꿈을 뺌
        state.treatSelectionChangesAsGesture = finger != null
        val typed = lines?.receive(value) ?: value
        val new = finger?.let { state.onPressedLine(typed, it.y) } ?: typed
        // [shown]으로 입력칸의 거르기를 끄면 그대로인 값도 들어옴
        if (new == state.textFieldValue) return
        picked = if (new.selection.collapsed && !state.selection.collapsed) state.textIn(state.selection) else null
        if (isHandleDrag(state.textFieldValue, new)) {
            // 선택 핸들을 끄는 중이면 일반 입력칸처럼 선택만 바꿈
            // 라이브러리는 선택마다 끌기 끝을 손가락 줄과 문단 시작에 맞춰 고치는데,
            // 그 보정이 끌던 끝을 붙잡아 핸들이 가다가 멈춤
            // 커서를 놓거나 새로 고를 때(길게 누르기)는 라이브러리 보정을 그대로 거침
            state.selection = new.selection
        } else {
            type(new)
        }
    }

    /**
     * 입력칸에 넘길 값
     * BasicTextField는 마지막으로 그린 값과 같은 변경을 넘기지 않음
     * 맥·iPad 하드웨어 키보드 한글은 키 한 번에 음절 선택, 같은 음절로 확정, 다음 자모를 그리기 없이 이어 보냄
     * 가운데 확정이 걸러지면 선택이 남아 다음 자모가 앞 음절을 덮음("안ㄴ"이 "ㄴ")
     * 입력칸이 내는 값에는 표시가 없어, 표시를 단 그린 값과 같다고 보지 않음
     */
    fun shown(value: TextFieldValue): TextFieldValue = lines?.shown(value) ?: value.copy(
        annotatedString = buildAnnotatedString {
            append(value.text)
            addStringAnnotation(SHOWN_TAG, "", 0, value.text.length)
        }
    )

    /** 하드웨어 키 입력(되돌리기·다시 하기 포함)을 편집기에 넘김. 기록이 되살린 문단도 이 앱의 모양으로 맞춤 */
    fun key(event: KeyEvent): Boolean = state.onPreviewKeyEvent(event).also { state.normalize() }

    private fun type(new: TextFieldValue) {
        val old = state.textFieldValue
        when {
            new.text == old.text && new.selection == old.selection -> state.changeComposition(new)

            fixKeyboard -> {
                withoutEcho(old, new)?.let { style.change(keepSpace(old, it)) }
                if (kept != null || echoed != null || style.isWaiting) onKeyEnd(::endKey)
            }

            else -> state.input(new)
        }
    }

    private fun endKey() {
        kept = null
        echoed = null
        style.endKey()
    }

    /** 공백과 글자를 고르면 글자만 고르고, 그 범위를 지우면 글자만 지움 */
    private fun keepSpace(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
        val start = kept
        kept = null
        return when {
            start != null && removesPick(old, new, start) -> {
                echoed = start
                TextFieldValue(old.text.removeRange(start, old.selection.max), TextRange(start))
            }

            isKeyboardPick(old, new) -> {
                kept = new.selection.min + 1
                new.copy(selection = TextRange(new.selection.min + 1, new.selection.max))
            }

            else -> new
        }
    }

    private fun removesPick(old: TextFieldValue, new: TextFieldValue, start: Int): Boolean {
        val caret = new.selection
        val shorter = new.text.length < old.text.length && caret.collapsed && caret.min <= start
        return shorter && new.text == old.text.removeRange(caret.min, old.selection.max)
    }

    private fun isKeyboardPick(old: TextFieldValue, new: TextFieldValue): Boolean {
        val picked = new.selection
        val sameText = new.text == old.text && old.selection.collapsed
        return sameText && picked.length == 2 && picked.max == old.selection.max && pickedText(old.text, picked)
    }

    /** 키보드가 다시 넣은 공백을 뺌. 빼고 나서 달라진 것이 없으면 null */
    private fun withoutEcho(old: TextFieldValue, new: TextFieldValue): TextFieldValue? {
        val at = echoed
        val hasEcho = at != null && new.text.length > old.text.length && new.text.getOrNull(at) == ' '
        if (at == null || !hasEcho) {
            echoed = null
            return new
        }
        val text = new.text.removeRange(at, at + 1)
        if (text != old.text) echoed = null
        return if (text == old.text) null else new.copy(text = text, selection = TextRange(new.selection.min - 1))
    }

    /** 글은 그대로이고 이미 고른 범위의 끝만 움직임 */
    private fun isHandleDrag(old: TextFieldValue, new: TextFieldValue): Boolean = new.text == old.text &&
        new.composition == old.composition &&
        !old.selection.collapsed &&
        !new.selection.collapsed &&
        new.selection != old.selection
}

/**
 * 누른 줄의 오른쪽 빈 곳이면 그 줄 끝에 커서를 둠. [y]는 누른 높이
 * 편집기는 줄 사이를 공백으로 들고 있어, 입력칸은 그 공백 뒤인 다음 줄 맨 앞으로 계산함
 * 라이브러리는 누른 지 0.3초까지만 고쳐, 길게 누르면 다음 줄에 놓임
 */
private fun RichTextState.onPressedLine(new: TextFieldValue, y: Float): TextFieldValue {
    val layout = textLayoutResult
    val caret = new.selection.start
    val moved = new.text == textFieldValue.text && new.selection.collapsed
    val startsLine = caret > 0 && annotatedString.paragraphStyles.any { it.start == caret }
    if (layout == null || !moved || !startsLine) return new
    val isBelow = layout.getLineForOffset(caret) > layout.getLineForVerticalPosition(y)
    return if (isBelow) new.copy(selection = TextRange(caret - 1)) else new
}

/** 키보드가 고른 범위가 공백과 한글 한 자인지 */
private fun pickedText(text: String, picked: TextRange) = text[picked.min] == ' ' && text[picked.max - 1].isHangul()

/**
 * 키보드가 조합 중인 글자를 확정
 * 한글 키보드는 낱말 전체를 조합 중으로 잡음. 그대로 서식을 바꾸면 다음 입력이 조합 낱말을 통째로 다시 넣어 서식이 되돌아감
 * 조합 범위를 비우면 입력칸이 키보드를 다시 붙여 조합이 끝남
 */
internal fun RichTextState.commitComposition() {
    if (composition != null) changeComposition(textFieldValue.copy(composition = null))
}

/**
 * 글과 커서는 두고 조합 범위만 바꿈
 * 삼성 키보드는 확정한 낱말을 다시 조합으로 잡고 이어 씀. 편집기는 이때도 고른 서식을 비우므로 다시 맞춤
 */
private fun RichTextState.changeComposition(new: TextFieldValue) {
    val picked = currentSpanStyle
    input(new)
    typeWith(picked)
}
