package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete

/**
 * 입력칸 글을 앞 [max]자만 남김
 * 기본 `maxLength`는 넘치는 붙여넣기를 통째로 버려 앞부분을 남기려고 둠
 */
fun InputTransformation.Companion.keepFirst(max: Int): InputTransformation = KeepFirst(max)

private class KeepFirst(private val max: Int) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (length <= max) return
        // 이모지가 반쪽만 남지 않게
        val end = if (charAt(max - 1).isHighSurrogate()) max - 1 else max
        delete(end, length)
    }
}
