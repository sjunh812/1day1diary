package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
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
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.RichTextFeature
import com.mohamedrejeb.richeditor.model.RichTextState
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.richtext.bodyToEditor
import org.sjhstudio.diary.core.model.richtext.editorToBody
import org.sjhstudio.diary.core.ui.HiddenMarks

/**
 * 키보드 입력을 편집기에 넘김
 * iOS 한글 키보드는 공백 뒤 글자를 조합할 때 공백과 글자를 함께 골라 지운 뒤 공백과 새 글자를 다시 넣음
 * 편집기는 줄바꿈과 목록 기호 뒤를 공백으로 들고 있어, 이 순서를 그대로 받으면 줄이 합쳐지고 목록 기호가 깨짐
 * 그래서 공백은 그대로 두고 글자만 바꿈. 키보드에는 줄 사이를 줄바꿈으로 돌려줌([readByKeyboard])
 * 바꿔 넣는 글자의 서식은 [RetypedStyle]이 이어 감
 * 안드로이드는 이 순서로 입력하지 않아 [fixKeyboard]가 꺼져 있고 줄 사이만 바꿔 넘김
 */
internal class EditorInput(
    val state: RichTextState,
    private val fixKeyboard: Boolean = iosInput,
    colors: () -> EditorColors = { EditorColors(diaryColors(dark = false)) },
    private val onKeyEnd: (() -> Unit) -> Unit = {}
) {
    var fingerY: Float? = null

    /** 지금 글의 배치 */
    var layout: () -> TextLayoutResult? = { null }

    /** 지켜야 할 공백 바로 뒤 위치. 키보드가 공백과 글자를 고른 동안만 있음 */
    private var kept: Int? = null

    /** 키보드가 다시 넣을 공백의 위치 */
    private var echoed: Int? = null

    private val style = RetypedStyle(state)

    init {
        state.configureDiaryInput()
    }

    val lines = if (fixKeyboard) null else KeyboardLines(state)
    val field = shown(state.keyboardValue).let { TextFieldState(it.text, it.selection) }

    /** 입력칸의 글에서 뺀 줄 앞 표시. iOS는 빼지 않음 */
    val hidden: HiddenMarks get() = lines?.hidden ?: HiddenMarks.None
    val drawn = DrawnText(state) { hidden }
    val clipboard = EditorClipboard(state, colors) { hidden }
    private val lineKeys = LineKeys(this, movedBySystem = fixKeyboard)

    @OptIn(ExperimentalRichTextApi::class)
    fun apply(value: TextFieldValue) {
        val typed = fingerY?.let { onPressedLine(value, it) } ?: lineKeys.correct(value)
        // 받고 나면 입력칸의 글이 바뀌어 잘라낸 글과 견줄 수 없음
        val picked = if (typed.selection.collapsed) clipboard.selected() else null
        fun receive() {
            val new = lines?.receive(typed) ?: typed
            if (new == state.keyboardValue) return
            clipboard.prepareCopy(picked)
            if (!clipboard.paste(new)) applyInput(new)
            lines?.leaveFirstMark()
        }

        val ending = lines?.endingItem(typed)
        if (ending == null) {
            receive()
        } else {
            // 지우기와 글자가 함께 왔으면 되돌리기도 한 번에 함
            state.history.group {
                applyInput(lines.receive(ending))
                receive()
            }
        }
    }

    fun key(event: KeyEvent): Boolean {
        lineKeys.track(event)
        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) removeSpace()
        val shortcut = if (event.type == KeyEventType.KeyDown) shortcut(event) else null
        if (shortcut == null) return false
        commitComposition()
        shortcut()
        // 바로 이어 친 글자가 옮긴 커서 자리에 들어가게 함
        show(state.keyboardValue)
        return true
    }

    private fun shortcut(event: KeyEvent): (() -> Unit)? = when {
        event.isMetaPressed || event.isCtrlPressed -> when (event.key) {
            // 되돌릴 것이 없어도 키를 넘기지 않음. 입력칸이 스스로 되돌리면 화면의 글이 저장할 글과 달라짐
            Key.Z -> if (event.isShiftPressed) state.history::redo else state.history::undo

            Key.Y -> state.history::redo

            else -> null
        }

        event.key == Key.Tab && !event.isAltPressed && state.isList ->
            if (event.isShiftPressed) state::decreaseListLevel else state::increaseListLevel

        event.isAltPressed -> null

        else -> lineKeys.move(event)
    }

    private fun applyInput(new: TextFieldValue) {
        if (isHandleDrag(state.keyboardValue, new)) {
            // 선택 핸들을 끄는 중이면 일반 입력칸처럼 선택만 바꿈
            // 라이브러리는 선택마다 끌기 끝을 손가락 줄과 문단 시작에 맞춰 고치는데,
            // 그 보정이 끌던 끝을 붙잡아 핸들이 가다가 멈춤
            // 커서를 놓거나 새로 고를 때(길게 누르기)는 라이브러리 보정을 그대로 거침
            state.selection = new.selection
        } else {
            type(new)
        }
    }

    private fun type(new: TextFieldValue) {
        val old = state.keyboardValue
        when {
            new.text == old.text && new.selection == old.selection -> return

            fixKeyboard -> {
                withoutEcho(old, new)?.let { style.change(keepSpace(old, it)) }
                if (kept != null || echoed != null || style.isWaiting) onKeyEnd(::endKey)
            }

            else -> state.applyKeyboardValue(new)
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

    /** 키보드가 다시 넣은 공백을 뺌. 줄 맨 앞 글자였으면 줄바꿈으로 돌아옴. 빼고 나서 달라진 것이 없으면 null */
    private fun withoutEcho(old: TextFieldValue, new: TextFieldValue): TextFieldValue? {
        val at = echoed
        val hasEcho = at != null && new.text.length > old.text.length && new.text.getOrNull(at)?.isWhitespace() == true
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

/** 키보드가 고른 범위가 공백과 한글 한 자인지 */
private fun pickedText(text: String, picked: TextRange) = text[picked.min] == ' ' && text[picked.max - 1].isHangul()

internal expect val iosInput: Boolean

/** 일기에서 번호 목록과 자동 링크는 입력한 글자 그대로 저장 */
@OptIn(ExperimentalRichTextApi::class)
private fun RichTextState.configureDiaryInput() {
    if (isOrderedList) loadBody(bodyToEditor(editorToBody(toHtml())), selection.end, writing = true)
    config.features = RichTextFeature.All - RichTextFeature.OrderedList
    config.autoLinkEnabled = false
}

internal val RichTextState.keyboardValue: TextFieldValue
    get() = TextFieldValue(annotatedString.text, selection)

internal fun EditorInput.accept(buffer: TextFieldBuffer) {
    val entered = buffer.toString()
    apply(TextFieldValue(entered, buffer.selection))
    val value = if (lines == null) state.keyboardValue else lines.settle()
    if (value != null) buffer.show(entered, value)
}

internal fun EditorInput.show(editor: TextFieldValue) {
    // 조합 중에 글머리를 입력칸에 다시 넣으면 한글이 자모로 나뉨. 확정할 때까지 화면에만 표시
    if (lines != null && field.composition != null) return
    draw(lines?.redraw() ?: editor)
}

/** 커서 앞의 폭이 없는 공백을 뺌. 왼쪽으로 가는 키가 공백에 걸리지 않게 함 */
private fun EditorInput.removeSpace() {
    if (lines != null && hidden.space != null && field.composition == null) draw(lines.withoutSpace())
}

private fun EditorInput.draw(value: TextFieldValue) {
    val current = field.text.toString()
    if (current != value.text || field.selection != value.selection) field.edit { show(current, value) }
}

/** 목록 기호처럼 편집기가 더한 부분만 바꿔 조합 중인 나머지 글자와 선택을 유지 */
internal fun TextFieldBuffer.show(current: String, value: TextFieldValue) {
    if (current != value.text) {
        val range = replacement(current, value.text, value.selection.min)
        val end = value.text.length - (current.length - range.max)
        replace(range.min, range.max, value.text.substring(range.min, end))
    }
    if (selection != value.selection) selection = value.selection
}

/** 처음 손가락으로 고를 때만 줄 끝의 공백을 뺌. 키보드와 선택 핸들은 고른 범위를 그대로 씀 */
private fun EditorInput.onPressedLine(new: TextFieldValue, y: Float): TextFieldValue {
    val picked = new.selection
    val lineStart = picked.max > 0 && state.annotatedString.paragraphStyles.any { hidden.shown(it.start) == picked.max }
    if (!lineStart || new.text != shown(state.keyboardValue).text) return new
    val result = layout()
    val caretBelow = result != null && picked.max <= result.layoutInput.text.length &&
        result.getLineForOffset(picked.max) > result.getLineForVerticalPosition(y)
    val range = when {
        picked.collapsed && caretBelow -> TextRange(picked.max - 1)
        picked.collapsed || !state.selection.collapsed -> picked
        picked.reversed -> TextRange(picked.max - 1, picked.min)
        else -> TextRange(picked.min, picked.max - 1)
    }
    return new.copy(selection = range)
}

/** 입력칸에 그린 글의 자리 [at]을 편집기의 자리로 바꿈. 그린 글은 커서 뒤에 둔 공백만큼 길 수 있음 */
internal fun EditorInput.heldAt(at: Int): Int = hidden.held(at).coerceAtMost(state.annotatedString.length)

internal fun EditorInput.shown(value: TextFieldValue): TextFieldValue = lines?.shown(value) ?: value

/** 조합 중인 글을 확정하고 미뤄 둔 글머리를 입력칸에 넣음. 단추와 단축키는 편집기를 바꾸기 전에 부름 */
internal fun EditorInput.commitComposition(range: TextRange? = field.composition) {
    if (range != null) {
        field.edit {
            val caret = selection
            replace(range.min, range.max, asCharSequence().subSequence(range.min, range.max).toString())
            selection = caret
        }
    }
    show(state.keyboardValue)
}
