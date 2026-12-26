package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.assertEquals

/** 키보드 흉내. 커서 자리의 글을 바꿔 입력칸처럼 편집기에 넘김 */
internal class TestKeyboard(html: String, fixKeyboard: Boolean) {
    val state = RichTextState().apply { setHtml(html) }
    val input = EditorInput(state, fixKeyboard) {}

    fun pick(from: Int, to: Int = from) {
        state.selection = TextRange(from, to)
    }

    fun type(text: String) = replace(state.selection, text)

    /** 고른 글이 없으면 입력칸의 커서 앞 한 글자를 지움 */
    fun backspace() {
        val value = input.draw(state)
        val picked = value.selection
        val start = if (picked.collapsed) picked.min - 1 else picked.min
        input.apply(TextFieldValue(value.text.removeRange(start, picked.max), TextRange(start)))
    }

    fun paste(copied: ClipboardText) {
        input.clipboard.preparePaste(copied)
        type(copied.plain)
    }

    /** 고르지 않고 [range]를 바꿈 */
    fun replace(range: TextRange, text: String) = input.replace(range, text)

    fun text() = state.toText().replace("\n", "/")
}

/** iOS와 안드로이드의 입력 방식에서 모두 [expected]가 되는지. 줄은 `/`로 나눔 */
internal fun typing(html: String, expected: String, edit: TestKeyboard.() -> Unit) {
    for (fixKeyboard in listOf(false, true)) assertEquals(expected, TestKeyboard(html, fixKeyboard).apply(edit).text(), "iOS $fixKeyboard")
}
