package org.sjhstudio.diary.feature.write

import android.os.Build
import android.text.TextUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.SurroundingText
import android.view.inputmethod.TextSnapshot
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.text.TextRange

@Composable
internal actual fun KeyboardReading(input: EditorInput, content: @Composable () -> Unit) {
    InterceptPlatformTextInput(remember(input) { LineReading(input) }, content)
}

private class LineReading(private val input: EditorInput) : PlatformTextInputInterceptor {
    override suspend fun interceptStartInputMethod(
        request: PlatformTextInputMethodRequest,
        nextHandler: PlatformTextInputSession
    ): Nothing = nextHandler.startInputMethod { attributes ->
        LineReadingConnection(request.createInputConnection(attributes), input).also { it.describe(attributes) }
    }
}

/** 키보드가 글을 읽는 길마다 줄 사이를 줄바꿈으로 돌려줌. 쓰는 길은 그대로 넘김 */
private class LineReadingConnection(connection: InputConnection, private val input: EditorInput) :
    InputConnectionWrapper(connection, false) {
    private val picked: TextRange get() = input.shown(input.state.keyboardValue).selection

    /** 연결할 때 미리 넘기는 커서 둘레의 글 */
    fun describe(attributes: EditorInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        super.getExtractedText(ExtractedTextRequest(), 0)?.let {
            attributes.setInitialSurroundingText(input.readByKeyboard(it.text, it.startOffset))
        }
    }

    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? =
        super.getTextBeforeCursor(n, flags)?.let { input.readByKeyboard(it, picked.min - it.length) }

    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? =
        super.getTextAfterCursor(n, flags)?.let { input.readByKeyboard(it, picked.max) }

    override fun getSelectedText(flags: Int): CharSequence? = super.getSelectedText(flags)?.let { input.readByKeyboard(it, picked.min) }

    override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? =
        super.getExtractedText(request, flags)?.apply { text = input.readByKeyboard(text, startOffset) }

    override fun getCursorCapsMode(reqModes: Int): Int {
        val value = input.shown(input.state.keyboardValue)
        return TextUtils.getCapsMode(value.text, value.selection.min, reqModes)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    override fun getSurroundingText(beforeLength: Int, afterLength: Int, flags: Int): SurroundingText? =
        super.getSurroundingText(beforeLength, afterLength, flags)?.asRead()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun takeSnapshot(): TextSnapshot? = super.takeSnapshot()?.let {
        TextSnapshot(it.surroundingText.asRead(), it.compositionStart, it.compositionEnd, it.cursorCapsMode)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun SurroundingText.asRead(): SurroundingText {
        val from = picked.min - minOf(selectionStart, selectionEnd)
        return SurroundingText(input.readByKeyboard(text, from), selectionStart, selectionEnd, offset)
    }
}
