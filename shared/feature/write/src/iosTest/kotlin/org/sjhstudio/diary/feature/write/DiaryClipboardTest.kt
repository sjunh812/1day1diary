package org.sjhstudio.diary.feature.write

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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

    private val platform = object : Clipboard {
        override suspend fun getClipEntry(): ClipEntry? = pasteboard.string?.let { ClipEntry.withPlainText(it) }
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
    fun checkingForTextDoesNotReadTheContents() {
        val input = EditorInput(RichTextState())
        copy("<b>a</b>", "a")
        assertTrue(pasteboard.hasStrings)
        input.apply(TextFieldValue("a", TextRange(1)))
        assertFalse(input.state.toHtml().contains("<b>"))
    }

    @Test
    fun pastingPicksUpTheHtml() = runTest {
        val input = EditorInput(RichTextState())
        copy("<b>a</b>", "a")
        val entry = DiaryIosClipboard(input.clipboard, platform, pasteboard).getClipEntry()
        assertEquals("a", entry?.getPlainText())
        input.apply(TextFieldValue("a", TextRange(1)))
        assertTrue(input.state.toHtml().contains("<b>a</b>"))
    }
}
