package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.heightIn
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

    // Android는 큰 글자에서 글자를 줄이면 줄 높이가 조금 늘어 자리보다 높아짐
    @Test
    fun aLineTallerThanItsBoxShrinksOnlyToTheWidth() {
        val free = layoutOf("Gemeinsame Jahre", width = 115.dp, maxLines = 1)
        val low = layoutOf("Gemeinsame Jahre", width = 115.dp, height = 10.dp, maxLines = 1)
        // 한계 크기(0.7배)까지 내려가지 않는 폭이어야 두 결과가 갈림
        assertTrue(free.layoutInput.style.fontSize.value in 12f..15f, "${free.layoutInput.style.fontSize}")
        assertEquals(free.layoutInput.style.fontSize, low.layoutInput.style.fontSize)
    }

    private fun TextLayoutResult.firstLine(): String = layoutInput.text.text.substring(0, getLineEnd(0)).trim()

    private fun layoutOf(text: String, width: Dp, height: Dp = Dp.Unspecified, maxLines: Int = 3): TextLayoutResult {
        var result: TextLayoutResult? = null
        runComposeUiTest {
            setContent {
                PhraseText(
                    text,
                    style,
                    Modifier.width(width).heightIn(max = height),
                    maxLines = maxLines,
                    onTextLayout = { result = it },
                    autoSize = shrinkToFit(style)
                )
            }
        }
        return checkNotNull(result)
    }
}
