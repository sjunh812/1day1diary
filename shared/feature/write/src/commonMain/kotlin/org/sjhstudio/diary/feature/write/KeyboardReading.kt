package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.Composable
import com.mohamedrejeb.richeditor.model.RichTextState

/** 키보드가 [input]의 글을 읽을 때 줄 사이를 줄바꿈으로 보게 함 */
@Composable
internal expect fun KeyboardReading(input: EditorInput, content: @Composable () -> Unit)

/**
 * 입력칸에서 [from]부터 읽은 글 [text]를 키보드에 돌려줄 글로 바꿈
 * 입력칸은 줄 사이를 공백으로 들고 있거나 그려, 그대로 읽으면 키보드가 줄 끝에 이미 띄어 쓴 것으로 봄
 * 추천 단어를 고를 때 안드로이드는 그 공백을 건너뛰어 커서가 다음 줄로 내려가고, iOS는 공백까지 바꿔 두 줄이 합쳐짐
 */
internal fun EditorInput.readByKeyboard(text: CharSequence, from: Int): String {
    val lines = state.withLineBreaks(state.annotatedString.text).let(hidden::shown)
    // 표시만 있는 마지막 줄에서 커서 뒤에 그린 공백은 글이 아님
    val read = text.take((lines.length - from).coerceAtLeast(0))
    return buildString(read.length) {
        read.forEachIndexed { i, letter -> append(if (letter == ' ' && lines.getOrNull(from + i) == '\n') '\n' else letter) }
    }
}

/** 편집기가 공백으로 든 줄 사이를 줄바꿈으로 바꾼 [text] */
internal fun RichTextState.withLineBreaks(text: String): String {
    val letters = text.toCharArray()
    for (line in annotatedString.paragraphStyles) {
        if (line.start in 1..letters.size) letters[line.start - 1] = '\n'
    }
    return letters.concatToString()
}
