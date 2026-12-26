package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.YearMonth
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import platform.Foundation.NSLocale

/** 폭 360 폰의 날짜 시트 안쪽 폭 */
private val SHEET_WIDTH = 292.dp

/** 시트 제목 줄에서 달 화살표 둘과 닫기를 뺀 연월 자리 */
private val TITLE_WIDTH = 140.dp

/** 폭 320(화면 크게 보기)의 연월 자리 */
private val NARROW_TITLE_WIDTH = 100.dp

private val NARROW_PHONE = Size(320f, 640f)
private const val YEAR = 2026

@OptIn(ExperimentalTestApi::class)
class DatePickerLargeTextUiTest {
    /** 영어 200%에서 "Tu/e"로 꺾이던 것 */
    @Test
    fun weekdays_stay_on_one_line() = runComposeUiTest {
        setLargeText { DiaryWeekdayRow(Modifier.width(SHEET_WIDTH), IosDateFormat(NSLocale(localeIdentifier = "en"), false)) }
        val weekdays = textLayouts()
        assertEquals("Sun", weekdays.first().layoutInput.text.text)
        weekdays.forEach {
            assertEquals(1, it.lineCount, it.layoutInput.text.text)
            assertEquals(false, it.didOverflowWidth, it.layoutInput.text.text)
        }
    }

    /** 영어 200%에서 "Dece/mber/2026"으로 꺾이던 것. 줄 수가 달마다 다르면 시트 높이가 바뀜 */
    @Test
    fun month_title_stays_on_one_line() = runComposeUiTest {
        setLargeText { MonthTitle("Sept.\u00a02026", open = false, DiaryTheme.typography.title2, {}, Modifier.width(TITLE_WIDTH)) }
        val title = textLayouts().single()
        assertEquals(1, title.lineCount)
        assertEquals(true, title.multiParagraph.intrinsics.maxIntrinsicWidth <= title.size.width + 1f, "글이 잘림")
    }

    /** 폭 320에서 "2026년 1…"로 잘려 몇 월인지 안 보이던 것 */
    @Test
    fun month_title_shows_the_month_on_a_narrow_phone() {
        for (fontScale in listOf(1f, 2f)) {
            runComposeUiTest {
                setLargeText(fontScale) {
                    MonthTitle("2026년\u00a012월", open = false, DiaryTheme.typography.title2, {}, Modifier.width(NARROW_TITLE_WIDTH))
                }
                val title = textLayouts().single()
                assertEquals(true, title.multiParagraph.intrinsics.maxIntrinsicWidth <= title.size.width + 1f, "글자 $fontScale 배에서 잘림")
            }
        }
    }

    /** 폭 320에서 글자를 가장 크게 하면 연월 고르기의 제목이 "2026/년"으로, 해 고르기의 칸이 "202…"로 끊기던 것 */
    @Test
    fun month_and_year_sheets_keep_the_year_whole_on_a_narrow_phone() {
        val sheets =
            listOf<@Composable () -> Unit>(
                { DiaryMonthSheet("", YEAR, YearMonth(YEAR, 12), listOf(YEAR), { true }, {}, {}) },
                { DiaryYearSheet("", YEAR - 3..YEAR, YEAR, {}, {}) }
            )
        for (sheet in sheets) {
            runSkikoComposeUiTest(NARROW_PHONE, Density(1f, 2f)) {
                setContent { DiaryTheme(darkTheme = false) { sheet() } }
                waitForIdle()
                val texts = textLayouts().filter { it.layoutInput.text.isNotEmpty() }
                assertEquals(true, texts.any { "$YEAR" in it.layoutInput.text.text })
                texts.forEach {
                    val whole = it.lineCount == 1 && it.multiParagraph.intrinsics.maxIntrinsicWidth <= it.size.width + 1f
                    assertEquals(true, whole, "${it.layoutInput.text.text} 끊김")
                }
            }
        }
    }

    private fun ComposeUiTest.setLargeText(fontScale: Float = 2f, content: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            DiaryTheme(darkTheme = false) { content() }
        }
    }

    private fun ComposeUiTest.textLayouts(): List<TextLayoutResult> = onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
        useUnmergedTree = true
    ).fetchSemanticsNodes().map { node ->
        buildList<TextLayoutResult> {
            check(node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(this) == true)
        }.first()
    }
}
