package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ShrinkToFitTest {
    private val style = TextStyle(fontSize = 16.sp)

    @Test
    fun longWordShrinksInsteadOfBreaking() {
        val layout = layoutOf("Gemeinsame Jahre", width = 80.dp)
        assertTrue(layout.layoutInput.style.fontSize.value < style.fontSize.value)
        assertEquals("Gemeinsame", layout.firstLine())
    }

    @Test
    fun wordsThatFitKeepTheirSize() {
        val layout = layoutOf("Alle Jahre", width = 60.dp)
        assertEquals(style.fontSize, layout.layoutInput.style.fontSize)
        assertEquals("Alle", layout.firstLine())
    }

    @Test
    fun namesWithoutSpacesWrapAtFullSize() {
        listOf("一年後的同一天", "100張照片紀念", "あの日と同じ場所").forEach { name ->
            val layout = layoutOf(name, width = 80.dp)
            assertEquals(style.fontSize, layout.layoutInput.style.fontSize, name)
            assertEquals(2, layout.lineCount, name)
        }
    }

    @Test
    fun katakanaWordShrinksInsteadOfBreaking() {
        listOf("リマインダー" to 80.dp, "自動バックアップ" to 110.dp).forEach { (name, width) ->
            val layout = layoutOf(name, width = width)
            assertTrue(layout.layoutInput.style.fontSize.value < style.fontSize.value, name)
            assertEquals(1, layout.lineCount, name)
        }
    }

    @Test
    fun hyphenIsAPlaceToBreak() {
        val layout = layoutOf("Emoji-Millionär", width = 80.dp)
        assertEquals(style.fontSize, layout.layoutInput.style.fontSize)
        assertEquals("Emoji-", layout.firstLine())
    }

    @Test
    fun koreanWordShrinksInsteadOfBreaking() {
        val layout = layoutOf("처음부터끝까지 모두", width = 90.dp)
        assertTrue(layout.layoutInput.style.fontSize.value < style.fontSize.value)
        assertEquals("처음부터끝까지", layout.firstLine().filter { it in '가'..'힣' })
    }

    @Test
    fun punctuationStaysWithItsWord() {
        listOf("Exclamation!!!", "Exclamation\u202F!!!").forEach { name ->
            val layout = layoutOf(name, width = 95.dp)
            assertTrue(layout.layoutInput.style.fontSize.value < style.fontSize.value, name)
            assertEquals(1, layout.lineCount, name)
        }
    }

    private fun TextLayoutResult.firstLine(): String = layoutInput.text.text.substring(0, getLineEnd(0)).trim()

    private fun layoutOf(text: String, width: Dp): TextLayoutResult {
        var result: TextLayoutResult? = null
        runComposeUiTest {
            setContent {
                PhraseText(text, style, Modifier.width(width), maxLines = 3, onTextLayout = { result = it }, autoSize = shrinkToFit(style))
            }
        }
        return checkNotNull(result)
    }
}
