package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.sjhstudio.diary.core.ui.NO_WIDTH

/** 입력칸이 든 글. [space]는 앱이 넣은 [NO_WIDTH]의 자리. 편집기에는 없는 글자라 [bare]로 견줌 */
internal class FieldText(val value: TextFieldValue, val space: Int?) {
    /** 공백을 뺀 글 */
    val bare = value.without(space)

    /** 입력칸이 [entered]로 바꾼 뒤 */
    fun edited(entered: TextFieldValue) = FieldText(entered, space?.let { movedTo(entered, it) })

    /** [before]에서 바뀐 글. 공백만 지웠으면 줄 맨 앞에서 지우기를 누른 것 */
    fun typedOn(before: FieldText): TextFieldValue {
        val erased = before.space?.takeIf { space == null && bare.text == before.bare.text }
        return if (erased == null) bare else bare.backspace(erased)
    }

    /** [entered]에서 공백의 자리. 지워졌으면 null */
    private fun movedTo(entered: TextFieldValue, at: Int): Int? {
        if (entered.text == value.text) return at
        val change = changeOf(value, entered)
        val end = change.max + entered.text.length - value.text.length
        return when {
            change.max <= at -> at + entered.text.length - value.text.length
            change.min > at -> at
            else -> entered.text.substring(change.min, end).indexOf(NO_WIDTH).takeIf { it >= 0 }?.plus(change.min)
        }
    }
}

/** [old]에서 바뀐 범위. 고른 글을 덮어쓰면 앞뒤에 같은 글자가 있어도 고른 범위가 모두 바뀜 */
internal fun changeOf(old: TextFieldValue, new: TextFieldValue): TextRange {
    val picked = old.selection
    val before = old.text.take(picked.min)
    val after = old.text.drop(picked.max)
    val overwritten = !picked.collapsed && new.text.length >= before.length + after.length &&
        new.text.startsWith(before) && new.text.endsWith(after)
    return if (overwritten) TextRange(picked.min, picked.max) else replacement(old.text, new.text, new.selection.min)
}

/** [at] 앞의 글자를 지운 값 */
private fun TextFieldValue.backspace(at: Int): TextFieldValue {
    val start = (at - 1).coerceAtLeast(0)
    return TextFieldValue(text.removeRange(start, at), TextRange(start))
}

/** [at]의 글자 하나를 뺀 값 */
private fun TextFieldValue.without(at: Int?): TextFieldValue {
    if (at == null) return this

    fun moved(place: Int) = if (place > at) place - 1 else place

    fun TextRange.moved() = TextRange(moved(this.start), moved(this.end))
    return TextFieldValue(text.removeRange(at, at + 1), selection.moved(), composition?.moved())
}
