@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState

/** 화면처럼 입력칸을 다시 그림. 입력칸이 들게 된 글을 돌려줌 */
internal fun EditorInput.draw(state: RichTextState): TextFieldValue = shown(state.textFieldValue).also { lines?.drawn(it) }
