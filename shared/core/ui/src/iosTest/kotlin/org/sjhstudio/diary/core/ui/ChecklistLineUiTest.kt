package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.component.DiaryPreviewText
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.EntryRow
import platform.posix.getenv

@OptIn(ExperimentalTestApi::class, ExperimentalForeignApi::class)
class ChecklistLineUiTest {
    /** 앱에는 받을 때만 생기는 글꼴 파일. 폴더는 build.gradle.kts가 넘김 */
    private fun downloaded(font: DiaryFont): FontFamily {
        val fonts = checkNotNull(getenv("DIARY_FONTS")).toKString()
        return fontFamilyFromFile("$fonts/${font.id}/src/main/assets/fonts/${font.id}.ttf")
    }

    /** 글꼴에 있는 글로 잼. 없는 글자는 글만 있는 줄부터 다른 글꼴로 그려짐 */
    private fun letter(font: DiaryFont) = mapOf("ko" to "가", "ja" to "あ", "zh-Hant" to "天", "zh-Hans" to "天", "de" to "a")
        .entries.first { font in DiaryFont.forLanguage(it.key) }.value

    /** iOS는 두 표시를 서로 다른 글꼴로 그려 줄 높이가 달라짐. 체크할 때 아래 글이 움직이면 안 됨 */
    @Test
    fun checking_an_item_keeps_the_lines_below_in_place() {
        val moved = ArrayList<String>()
        for (font in DiaryFont.entries) {
            val word = letter(font)
            for (size in BodyTextSize.entries) {
                runComposeUiTest {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(3f)) {
                            DiaryTheme(darkTheme = false) {
                                val style = diaryBodyTextStyle(font, size, ::downloaded)
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    for (mark in MARKS) {
                                        key(mark) {
                                            DiaryRichText("<p>$mark$word<br>$mark$word<br>$word</p>", style, Modifier.testTag("[$mark]"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val heights = MARKS.map { onNodeWithTag("[$it]").fetchSemanticsNode().size.height }
                    if (heights.distinct().size > 1) moved += "$font $size $heights"
                }
            }
        }
        assertEquals(emptyList(), moved)
    }

    /** 글꼴에 없는 글머리는 다른 글꼴로 그려져 줄이 높아짐. 글만 있는 줄과 자리가 같아야 함. 안드로이드는 MarkLineTest가 봄 */
    @Test
    fun lines_with_a_mark_sit_where_plain_lines_do() {
        val moved = LinkedHashSet<String>()
        for (font in DiaryFont.entries) {
            val word = letter(font)
            runComposeUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(3f)) {
                        DiaryTheme(darkTheme = false) {
                            val measurer = rememberTextMeasurer()
                            for (size in BodyTextSize.entries) {
                                key(size) {
                                    val style = diaryBodyTextStyle(font, size, ::downloaded)
                                    val indent = rememberMarkIndent(style)
                                    val list = ParagraphStyle(textIndent = TextIndent(firstLine = 38.sp, restLine = 38.sp))
                                    fun line(mark: String): TextLayoutResult {
                                        val text = AnnotatedString("$mark$word")
                                        val nested = buildAnnotatedString { withStyle(list) { append(text) } }
                                        return measurer.measure((if (mark in indent.nested) nested else text).withMarkIndent(indent), style)
                                    }
                                    val plain = line("")
                                    for (mark in listOf("• ", "☐ ", "☑ ") + indent.nested.keys) {
                                        val marked = line(mark)
                                        val off = marked.firstBaseline - plain.firstBaseline
                                        val taller = marked.getLineBottom(0) - plain.getLineBottom(0)
                                        // 줄 끝은 화소로 반올림됨
                                        if (abs(off) > 1f || abs(taller) > 1f) moved += "$font $size $mark $off $taller"
                                    }
                                }
                            }
                        }
                    }
                }
                waitForIdle()
            }
        }
        assertEquals("", moved.joinToString("\n"))
    }

    /** 상세 화면을 보는 중에 다크로 바뀌면 색만 달라져 글을 다시 배치하지 않음. 따로 그리는 글머리도 새 글자색을 따라야 함 */
    @Test
    fun bullets_follow_the_text_color_when_the_theme_changes() {
        for (font in listOf(DiaryFont.DEFAULT, DiaryFont.HAKGYOANSIM_BADASSEUGI)) {
            runComposeUiTest {
                var dark by mutableStateOf(false)
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(3f)) {
                        DiaryTheme(darkTheme = dark) {
                            val background = Modifier.background(if (dark) Color.Black else Color.White)
                            DiaryRichText(
                                "<p>• 가</p>",
                                diaryBodyTextStyle(font, BodyTextSize.entries.first()) {
                                    null
                                },
                                background.testTag(BODY)
                            )
                        }
                    }
                }
                waitForIdle()
                runOnIdle { dark = true }
                waitForIdle()
                val pixels = onNodeWithTag(BODY).captureToImage().toPixelMap()
                val brightest = (0 until pixels.height).maxOf { y -> (0 until BULLET_WIDTH).maxOf { pixels[it, y].red } }
                assertTrue(brightest > 0.7f, "$font $brightest")
            }
        }
    }

    /** 직접 친 글머리에 준 글자색은 저장되므로 화면에도 보여야 함 */
    @Test
    fun a_typed_bullet_keeps_its_own_color() {
        for (font in listOf(DiaryFont.DEFAULT, DiaryFont.HAKGYOANSIM_BADASSEUGI)) {
            fun bullet(body: String): List<Color> {
                val colors = ArrayList<Color>()
                runComposeUiTest {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(6f)) {
                            DiaryTheme(darkTheme = false) {
                                val style = diaryBodyTextStyle(font, BodyTextSize.entries.first()) { null }
                                DiaryRichText(body, style, Modifier.background(Color.White).testTag(BODY))
                            }
                        }
                    }
                    waitForIdle()
                    val pixels = onNodeWithTag(BODY).captureToImage().toPixelMap()
                    for (y in 0 until pixels.height) for (x in 0 until BULLET_WIDTH * 2) colors += pixels[x, y]
                }
                return colors
            }
            val plain = bullet("<p>• 가</p>")
            val red = bullet("<p><span style=\"color:#b91c1c\">• 가</span></p>")
            assertTrue(plain.none { it.red - it.blue > 0.3f } && red.any { it.red - it.blue > 0.3f }, "$font")
        }
    }

    /** 목록 미리보기에서 할 일이 있는 일기만 줄 사이가 벌어지면 안 됨 */
    @Test
    fun preview_lines_are_as_tall_as_plain_text() {
        val taller = ArrayList<String>()
        // □가 없는 글꼴은 기기 언어마다 다른 글꼴로 대신 그려 줄 높이도 언어를 따름
        for (font in BUNDLED_DIARY_FONTS - DiaryFont.NANUM_CHEER) {
            // ✓가 없는 글꼴은 대신 그리는 글꼴 탓에 줄이 높아짐. 맞추면 ✓가 글보다 떠 보여 그대로 둠
            val marks = if (font == DiaryFont.DEFAULT) PREVIEW_MARKS + "✓ " else PREVIEW_MARKS
            runComposeUiTest {
                setContent {
                    DiaryTheme(darkTheme = false) {
                        val style = diaryPreviewTextStyle(font, BodyTextSize.DEFAULT) { null }
                        Column {
                            for (mark in marks) {
                                key(mark) { DiaryPreviewText(rememberPreview(row(mark)), style, maxLines = 3, Modifier.testTag("[$mark]")) }
                            }
                        }
                    }
                }
                val heights = marks.map { onNodeWithTag("[$it]").fetchSemanticsNode().size.height }
                // 화소에 맞추며 생기는 1dp 안쪽 차이는 눈에 보이지 않음
                if (heights.max() - heights.min() > density.density) taller += "$font $heights"
            }
        }
        assertEquals(emptyList(), taller)
    }

    private fun row(mark: String) = EntryRow(
        id = mark,
        date = LocalDate(2026, 12, 24),
        time = LocalTime(9, 0),
        preview = "${mark}가\n${mark}나",
        mood = null,
        weather = null,
        placeName = null,
        isFavorite = false,
        photos = emptyList()
    )

    private companion object {
        const val BODY = "body"

        /** 글자를 빼고 글머리만 든 폭 */
        const val BULLET_WIDTH = 18
        val PREVIEW_MARKS = listOf("", "☐ ")

        val MARKS = listOf("", "☐ ", "☑ ")
    }
}
