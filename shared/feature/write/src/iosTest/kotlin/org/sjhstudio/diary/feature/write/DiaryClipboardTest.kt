@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.NativeClipboard
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.cinterop.BetaInteropApi
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.UIKit.UIPasteboard

// 다른 앱 글을 읽으면 iOS가 붙여넣기 허용을 물어 붙여넣기를 누를 때만 읽어야 함
@OptIn(ExperimentalComposeUiApi::class, BetaInteropApi::class)
class DiaryClipboardTest {
    private val pasteboard = UIPasteboard.pasteboardWithUniqueName()

    /** 시스템 클립보드와 같이 글은 꺼낼 때 읽음 */
    private val platform = object : Clipboard {
        override val nativeClipboard: NativeClipboard = pasteboard
        override suspend fun getClipEntry(): ClipEntry? = ClipEntry().apply {
            getPlainTextLambda = { pasteboard.string }
            hasPlainText = pasteboard.hasStrings
        }
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    }

    @AfterTest
    fun tearDown() = UIPasteboard.removePasteboardWithName(pasteboard.name)

    private fun copy(html: String, text: String) {
        val htmlData = NSString.create(string = html).dataUsingEncoding(NSUTF8StringEncoding)!!
        val textData = NSString.create(string = text).dataUsingEncoding(NSUTF8StringEncoding)!!
        pasteboard.items = listOf(mapOf("public.html" to htmlData, "public.utf8-plain-text" to textData))
    }

    @Test
    fun checkingForTextDoesNotReadTheContents() = runTest {
        val state = RichTextState()
        copy("<b>a</b>", "a")
        val entry = diaryClipboard(state, platform) { null }.getClipEntry()
        assertEquals(true, entry?.hasPlainText())
        assertNull(state.pendingClipboardHtml)
    }

    @Test
    fun pastingPicksUpTheHtml() = runTest {
        val state = RichTextState()
        copy("<b>a</b>", "a")
        val text = diaryClipboard(state, platform) { null }.getClipEntry()?.getPlainText()
        assertEquals("a", text)
        assertEquals("<b>a</b>", state.pendingClipboardHtml)
        assertEquals("a", state.pendingClipboardPlainText)
    }
}
