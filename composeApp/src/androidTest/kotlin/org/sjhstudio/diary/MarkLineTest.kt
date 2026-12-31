package org.sjhstudio.diary

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.PreviewActivity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.ui.NO_WIDTH
import org.sjhstudio.diary.core.ui.diaryBodyTextStyle
import org.sjhstudio.diary.core.ui.rememberMarkIndent
import org.sjhstudio.diary.core.ui.withMarkIndent

/** 글꼴에 없는 표시는 다른 글꼴로 그려져 줄 자리가 밀림. iOS는 ChecklistLineUiTest가 봄 */
@RunWith(AndroidJUnit4::class)
class MarkLineTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun lines_with_a_mark_sit_where_plain_lines_do() {
        val moved = ArrayList<String>()
        val done = CountDownLatch(1)
        val intent = Intent(instrumentation.targetContext, PreviewActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val screen = instrumentation.startActivitySync(intent) as ComponentActivity
        instrumentation.runOnMainSync {
            screen.setContent {
                DiaryTheme(darkTheme = false) {
                    for (scale in FONT_SCALES) {
                        CompositionLocalProvider(LocalDensity provides Density(DENSITY, scale)) {
                            for (font in DiaryFont.entries) {
                                for (language in LANGUAGES) {
                                    for (size in BodyTextSize.entries) {
                                        key(font, language, size) {
                                            // 표시를 대신 그리는 글꼴은 언어마다 다름
                                            val style = diaryBodyTextStyle(font, size, ::downloaded).copy(localeList = LocaleList(language))
                                            moved += movedMarks(style, words(font)).map { "$scale $font $language $size $it" }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                done.countDown()
            }
        }
        assertTrue(done.await(60, TimeUnit.SECONDS))
        instrumentation.runOnMainSync { screen.finish() }
        assertEquals("", moved.joinToString("\n"))
    }

    /** 받는 글꼴. 개발 빌드는 자산에 모두 들어 있음. 앱처럼 파일로 읽어야 여러 글꼴에도 메모리가 모자라지 않음 */
    private fun downloaded(font: DiaryFont): FontFamily {
        val context = instrumentation.targetContext
        val file = File(context.cacheDir, "${font.id}.ttf")
        if (!file.exists()) context.assets.open("fonts/${font.id}.ttf").use { asset -> file.outputStream().use(asset::copyTo) }
        return FontFamily(Font(file))
    }

    /** 글만 있는 줄과 높이나 기준선이 다르거나, 글이 시작하는 자리가 어긋난 표시 */
    @Composable
    private fun movedMarks(style: TextStyle, words: String): List<String> {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val indent = rememberMarkIndent(style)
        fun px(size: TextUnit) = with(density) { size.toPx() }
        fun line(text: AnnotatedString) = measurer.measure(text, style, constraints = Constraints(maxWidth = WIDTH), density = density)
        val plain = line(AnnotatedString(words))
        val list = ParagraphStyle(textIndent = TextIndent(firstLine = LIST_INDENT, restLine = LIST_INDENT))
        return (MARKS + indent.nested.keys + NO_WIDTH).mapNotNull { mark ->
            val nested = indent.nested[mark]
            val text = when {
                nested != null -> buildAnnotatedString { withStyle(list) { append(mark + words) } }.withMarkIndent(indent)

                // 편집기가 커서 앞에 넣는 공백
                mark == NO_WIDTH -> AnnotatedString(
                    mark + words,
                    listOfNotNull(
                        indent.fit(NO_WIDTH.single())?.let {
                            AnnotatedString.Range(it, 0, 1)
                        }
                    )
                )

                else -> AnnotatedString(mark + words).withMarkIndent(indent)
            }
            val marked = line(text)
            val off = marked.firstBaseline - plain.firstBaseline
            val taller = marked.getLineBottom(0) - plain.getLineBottom(0)
            val start = marked.getHorizontalPosition(mark.length, true)
            val aside = start - when {
                nested != null -> px(LIST_INDENT) + px(nested)
                mark == NO_WIDTH -> 0f
                else -> px(indent.bulletAt(mark, 0) ?: indent.check)
            }
            val second = if (mark == NO_WIDTH) 0f else marked.getHorizontalPosition(marked.getLineStart(1), true) - start
            // 글자 폭과 들여쓰기는 화소로 따로 반올림됨
            "$mark 기준선 $off 높이 $taller 글 $aside 둘째 줄 $second"
                .takeIf { off != 0f || taller != 0f || abs(aside) > 2f || abs(second) > 2f }
        }
    }

    private companion object {
        const val DENSITY = 2.625f
        const val WIDTH = 900
        val FONT_SCALES = listOf(1f, 1.3f, 2f)
        val LIST_INDENT = 38.sp
        val MARKS = listOf("• ", "☐ ", "☑ ")
        val LANGUAGES = listOf("ko", "en", "ja")

        /** 글꼴에 있는 글로 잼. 없는 글자는 글만 있는 줄부터 다른 글꼴로 그려짐 */
        val WORDS = mapOf("ko" to "가나 다라 ", "ja" to "あい うえ ", "zh-Hant" to "天天 天天 ", "zh-Hans" to "天天 天天 ", "de" to "ab cd ")

        fun words(font: DiaryFont) = WORDS.entries.first { font in DiaryFont.forLanguage(it.key) }.value.repeat(20)
    }
}
