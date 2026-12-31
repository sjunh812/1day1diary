package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.background
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.ui.checklistMarks
import org.sjhstudio.diary.core.ui.diaryBodyTextStyle

// 형광펜 위를 골라도 고른 곳은 선택 색, 나머지는 형광펜. 고르는 동안 글을 다시 배치하지 않음
@OptIn(ExperimentalTestApi::class)
class HighlightSelectionUiTest {
    private val yellow = Color(0xFFFFE066)
    private val pick = Color(0xFF3366FF)

    @Test
    fun the_selection_shows_over_a_mark_without_a_new_layout() = runComposeUiTest {
        val state = RichTextState()
        state.setText("aaaa bbbb cccc dddd")
        state.selection = TextRange(0, 19)
        state.addSpanStyle(SpanStyle(background = yellow))
        state.selection = TextRange(19)
        val input = EditorInput(state)
        var layout: TextLayoutResult? = null
        var layouts = 0
        setContent {
            CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(pick, pick)) {
                DiaryRichEditor(
                    input = input,
                    readOnly = false,
                    textStyle = TextStyle(fontSize = 24.sp, color = Color.Black),
                    cursorBrush = SolidColor(Color.Black),
                    onTextLayout = {
                        layout = it
                        layouts++
                    },
                    modifier = Modifier.testTag(EDITOR).background(Color.White)
                )
            }
        }
        onNodeWithTag(EDITOR).performClick()
        waitForIdle()
        val settled = layouts

        for (range in listOf(TextRange(5, 9), TextRange(5, 12), TextRange(5, 16), TextRange(5, 7))) {
            runOnIdle { state.selection = range }
            waitForIdle()
            val pixels = onNodeWithTag(EDITOR).captureToImage().toPixelMap()
            fun at(offset: Int): Color {
                val box = layout!!.getBoundingBox(offset)
                return pixels[(box.left + 1).toInt(), (box.top + 1).toInt()]
            }
            assertNear(yellow, at(0), "고르지 않은 형광펜 $range")
            assertNear(yellow, at(17), "고르지 않은 형광펜 $range")
            val picked = at(range.min + 1)
            assertTrue(picked.blue > picked.red && picked.blue > picked.green, "고른 곳은 선택 색 $range: $picked")
        }
        assertEquals(settled, layouts, "고르는 동안 다시 배치")

        runOnIdle { state.setText("새 본문") }
        waitForIdle()
        assertTrue(layouts > settled, "본문이 바뀌면 다시 배치")
        assertEquals("새 본문", layout!!.layoutInput.text.text)
    }

    /** 덮개가 줄보다 낮으면 칸 사이에 고른 색이 얇은 선으로 남음 */
    @Test
    fun check_boxes_leave_no_selection_color_between_them() {
        for (fixKeyboard in listOf(false, true)) {
            runComposeUiTest {
                val state = RichTextState().apply { setHtml("<p>☐ 가나<br>☑ 다<br>☐ <br>☐ 라<br>☑ 마</p>") }
                val input = EditorInput(state, fixKeyboard)
                var layout: TextLayoutResult? = null
                setContent {
                    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(pick, pick)) {
                        DiaryRichEditor(
                            input = input,
                            readOnly = false,
                            textStyle = TextStyle(fontSize = 17.sp, lineHeight = 28.7.sp, color = Color.Black),
                            cursorBrush = SolidColor(Color.Black),
                            onTextLayout = { layout = it },
                            modifier = Modifier.testTag(EDITOR).background(Color.White)
                                .checklistMarks({ state.toText() }, { layout }, Color.White) { input.hidden }
                        )
                    }
                }
                onNodeWithTag(EDITOR).performClick()
                runOnIdle { state.selection = TextRange(0, state.annotatedString.length) }
                waitForIdle()
                val pixels = onNodeWithTag(EDITOR).captureToImage().toPixelMap()
                val drawn = checkNotNull(layout)
                val x = drawn.getHorizontalPosition(2, usePrimaryDirection = true).toInt() - 3
                val colors = (0 until drawn.size.height).map { pixels[x, it] }
                val left = colors.indices.filter { colors[it].blue - colors[it].red > 0.03f }
                assertEquals(emptyList(), left, "iPhone=$fixKeyboard ${left.map { colors[it] }}")
            }
        }
    }

    /** 안드로이드는 둘째 줄부터 글머리를 글 밖에 그림. 고르면 첫 줄 글머리에만 선택 색이 칠해지면 안 됨 */
    @Test
    fun every_picked_bullet_has_the_selection_color() {
        for (fixKeyboard in listOf(false, true)) {
            runComposeUiTest {
                val state = RichTextState().apply { setHtml("<ul><li>가나</li><li><b>다</b></li><li>라</li></ul>") }
                val input = EditorInput(state, fixKeyboard)
                var layout: TextLayoutResult? = null
                setContent {
                    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(pick, pick)) {
                        DiaryRichEditor(
                            input = input,
                            readOnly = false,
                            textStyle = TextStyle(fontSize = 17.sp, lineHeight = 28.7.sp, color = Color.Black),
                            cursorBrush = SolidColor(Color.Black),
                            onTextLayout = { layout = it },
                            modifier = Modifier.testTag(EDITOR).background(Color.White)
                        )
                    }
                }
                onNodeWithTag(EDITOR).performClick()
                fun picked(range: TextRange): List<Boolean> {
                    runOnIdle { state.selection = range }
                    waitForIdle()
                    val pixels = onNodeWithTag(EDITOR).captureToImage().toPixelMap()
                    val drawn = checkNotNull(layout)
                    return (0 until 3).map { line ->
                        val color = pixels[1, ((drawn.getLineTop(line) + drawn.getLineBottom(line)) / 2).toInt()]
                        color.blue - color.red > 0.03f
                    }
                }
                val text = state.annotatedString.text
                assertEquals(listOf(true, true, true), picked(TextRange(0, text.length)), "iPhone=$fixKeyboard")
                assertEquals(listOf(false, true, false), picked(TextRange(text.indexOf('나'), text.indexOf('다') + 1)), "iPhone=$fixKeyboard")
                assertEquals(listOf(false, false, false), picked(TextRange(text.length)), "iPhone=$fixKeyboard")
            }
        }
    }

    /** 쓰는 중에 다크로 바뀌면 색만 달라져 글을 다시 배치하지 않음. 글머리도 새 글자색을 따라야 함 */
    @Test
    fun bullets_follow_the_text_color_without_a_new_layout() {
        for (fixKeyboard in listOf(false, true)) {
            runComposeUiTest {
                val state = RichTextState().apply { setHtml("<ul><li>가</li><li>나</li></ul>") }
                val input = EditorInput(state, fixKeyboard)
                var dark by mutableStateOf(false)
                var layout: TextLayoutResult? = null
                setContent {
                    DiaryTheme(darkTheme = dark) {
                        // 글머리가 없는 글꼴은 첫 줄 글머리도 따로 그림
                        val style = diaryBodyTextStyle(DiaryFont.HAKGYOANSIM_BADASSEUGI, BodyTextSize.DEFAULT) { null }
                        DiaryRichEditor(
                            input = input,
                            readOnly = true,
                            textStyle = style.copy(color = if (dark) Color.White else Color.Black),
                            cursorBrush = SolidColor(Color.Transparent),
                            onTextLayout = { layout = it },
                            modifier = Modifier.testTag(EDITOR).background(if (dark) Color.Black else Color.White)
                        )
                    }
                }
                waitForIdle()
                runOnIdle { dark = true }
                waitForIdle()
                val pixels = onNodeWithTag(EDITOR).captureToImage().toPixelMap()
                val drawn = checkNotNull(layout)
                val bright = (0 until 2).map { line ->
                    val rows = (0 until pixels.height).filter { it >= drawn.getLineTop(line) && it < drawn.getLineBottom(line) }
                    rows.maxOf { y -> (0 until BULLET_WIDTH).maxOf { pixels[it, y].red } } > 0.8f
                }
                assertEquals(listOf(true, true), bright, "iPhone=$fixKeyboard")
            }
        }
    }

    private fun assertNear(expected: Color, actual: Color, message: String) {
        val near =
            abs(expected.red - actual.red) < 0.03f && abs(expected.green - actual.green) < 0.03f && abs(expected.blue - actual.blue) < 0.03f
        assertTrue(near, "$message: $actual")
    }

    private companion object {
        const val EDITOR = "editor"

        /** 글자를 빼고 글머리만 든 폭 */
        const val BULLET_WIDTH = 5
    }
}
