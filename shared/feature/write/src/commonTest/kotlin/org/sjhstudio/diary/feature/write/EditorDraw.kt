package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState

/** 화면처럼 입력칸을 다시 그림. 입력칸이 들게 된 글을 돌려줌 */
internal fun EditorInput.draw(state: RichTextState): TextFieldValue = shown(state.keyboardValue).also { lines?.drawn(it) }

/** 편집기 글의 [range]를 [text]로 바꿔 입력칸처럼 넘김. 안드로이드 입력칸의 글에는 둘째 줄부터 줄 앞 표시가 없음 */
internal fun EditorInput.replace(range: TextRange, text: String) {
    val value = draw(state)
    val place = hidden.shown(range)
    apply(TextFieldValue(value.text.replaceRange(place.min, place.max, text), TextRange(place.min + text.length)))
}
