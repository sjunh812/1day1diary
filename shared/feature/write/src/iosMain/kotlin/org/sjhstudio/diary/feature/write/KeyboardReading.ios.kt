package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.text.input.TextEditorState
import androidx.compose.ui.text.input.TextFieldValue

@Composable
internal actual fun KeyboardReading(input: EditorInput, content: @Composable () -> Unit) {
    InterceptPlatformTextInput(remember(input) { LineReading(input) }, content)
}

private class LineReading(private val input: EditorInput) : PlatformTextInputInterceptor {
    override suspend fun interceptStartInputMethod(
        request: PlatformTextInputMethodRequest,
        nextHandler: PlatformTextInputSession
    ): Nothing = nextHandler.startInputMethod(LineReadingRequest(request, input))
}

/** 키보드가 읽는 글만 바꿈. 쓰는 길은 그대로 넘김 */
@OptIn(ExperimentalComposeUiApi::class)
private class LineReadingRequest(private val request: PlatformTextInputMethodRequest, private val input: EditorInput) :
    PlatformTextInputMethodRequest by request {
    override val state: TextEditorState = LineReadingState(request.state, input)
    override val value: () -> TextFieldValue = { request.value().let { it.copy(text = input.readByKeyboard(it.text, 0)) } }
}

@OptIn(ExperimentalComposeUiApi::class)
private class LineReadingState(private val drawn: TextEditorState, private val input: EditorInput) : TextEditorState by drawn {
    override val text: String get() = input.readByKeyboard(drawn.text, 0)
    override val length: Int get() = text.length

    override fun get(index: Int): Char = text[index]

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = text.subSequence(startIndex, endIndex)
}
