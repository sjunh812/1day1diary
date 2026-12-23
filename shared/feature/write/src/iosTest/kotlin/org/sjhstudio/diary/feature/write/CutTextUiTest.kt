@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.UIKit.UIPasteboard

/** 입력칸은 잘라낼 때 글을 먼저 지우고 클립보드에 넣음. 그래도 지운 글이 그대로 들어가야 함 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class, BetaInteropApi::class)
class CutTextUiTest {
    private val pasteboard = UIPasteboard.pasteboardWithUniqueName()
    private val platform = object : Clipboard {
        override val nativeClipboard: NativeClipboard = pasteboard
        override suspend fun getClipEntry(): ClipEntry? = null
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    }
    private val html
        get() = pasteboard.dataForPasteboardType("public.html")?.let {
            NSString.create(data = it, encoding = NSUTF8StringEncoding).toString()
        }

    @AfterTest
    fun tearDown() = UIPasteboard.removePasteboardWithName(pasteboard.name)

    @Test
    fun cutting_the_first_word_keeps_that_word() = editing("<p>하나 둘 셋</p>") { state ->
        cut(state, 0, 2)
        assertEquals("하나", pasteboard.string)
        assertEquals(" 둘 셋", state.toText())
    }

    @Test
    fun cutting_the_last_word_keeps_that_word() = editing("<p>하나 둘 셋</p>") { state ->
        cut(state, 5, 6)
        assertEquals("셋", pasteboard.string)
        assertEquals("하나 둘 ", state.toText())
    }

    @Test
    fun cutting_everything_keeps_every_line_and_style() = editing("<p><b>굵게</b> 글</p><p>둘째 줄</p>") { state ->
        cut(state, 0, state.annotatedString.text.length)
        assertEquals("굵게 글\n둘째 줄", pasteboard.string)
        assertEquals("<b>굵게</b> 글<br>둘째 줄", html)
        assertEquals("", state.toText())
    }

    @Test
    fun copying_after_deleting_takes_the_new_pick() = editing("<p>하나 둘 셋</p>") { state ->
        cut(state, 0, 3)
        pick(state, 0, 1)
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.CopyText)
        waitForIdle()
        assertEquals("둘", pasteboard.string)
        assertEquals("둘 셋", state.toText())
    }

    private fun editing(body: String, block: ComposeUiTest.(RichTextState) -> Unit) = runComposeUiTest {
        val state = RichTextState()
        state.setHtml(body)
        setContent {
            CompositionLocalProvider(LocalClipboard provides platform) {
                DiaryRichEditor(
                    state = state,
                    readOnly = false,
                    textStyle = TextStyle(),
                    cursorBrush = SolidColor(Color.Black),
                    onTextLayout = {},
                    modifier = Modifier.testTag(EDITOR)
                )
            }
        }
        onNodeWithTag(EDITOR).performClick()
        waitForIdle()
        block(state)
    }

    private fun ComposeUiTest.pick(state: RichTextState, start: Int, end: Int) {
        runOnIdle { state.selection = TextRange(start, end) }
        waitForIdle()
    }

    private fun ComposeUiTest.cut(state: RichTextState, start: Int, end: Int) {
        pick(state, start, end)
        onNodeWithTag(EDITOR).performSemanticsAction(SemanticsActions.CutText)
        waitForIdle()
    }

    private companion object {
        const val EDITOR = "editor"
    }
}
