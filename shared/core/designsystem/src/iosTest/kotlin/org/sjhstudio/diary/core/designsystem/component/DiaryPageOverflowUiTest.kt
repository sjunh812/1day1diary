package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily

/** 긴 일기의 미리보기 쪽. 글이 쪽 꼬리를 덮거나 반쯤 잘려 보이지 않아야 함 */
@OptIn(ExperimentalTestApi::class)
class DiaryPageOverflowUiTest {
    @Test
    fun long_text_ends_with_a_whole_line_above_the_footer() = runComposeUiTest {
        page { DiaryBasicPage(sample(LONG), footer = "", icon = null) }
        assertFilledWithWholeLines()
    }

    @Test
    fun long_text_ends_with_a_whole_line_above_the_page_number() = runComposeUiTest {
        // 쪽 번호가 늘 "1"이라 그 자리는 빼고 봄
        page { DiaryDecoratedPage(sample(LONG), "", pretendardFamily()) { _, _ -> } }
        assertFilledWithWholeLines()
    }

    @Test
    fun a_long_text_file_page_ends_with_a_whole_line() = runComposeUiTest {
        page { DiaryTextPage(LONG) }
        val lines = inkRows().runs()
        assertTrue(lines.last().last > 145 * SCALE, "글이 ${lines.last().last / SCALE}dp에서 끝남")
        assertWhole(lines.first(), lines.last())
    }

    @Test
    fun photos_that_do_not_fit_go_to_the_next_page() = runComposeUiTest {
        val photos = DiaryPageBlock.Photos(tall = true, photos = listOf(ColorPainter(Color.Red)))
        page { DiaryBasicPage(sample("가\n".repeat(16) + "가", photos), footer = "", icon = null) }
        assertFalse(hasRed(), "잘린 사진이 보임")
    }

    @Test
    fun photos_that_fit_stay() = runComposeUiTest {
        val photos = DiaryPageBlock.Photos(tall = true, photos = listOf(ColorPainter(Color.Red)))
        page { DiaryBasicPage(sample("가\n".repeat(5) + "가", photos), footer = "", icon = null) }
        assertTrue(hasRed())
    }

    @Test
    fun nothing_of_the_second_entry_shows_after_a_full_page() = runComposeUiTest {
        val red = DiaryPageBlock.Photos(photos = listOf(ColorPainter(Color.Red)))
        val second = DiaryPageSampleEntry("날짜", "시각", listOf(DiaryPageBlock.Paragraph(AnnotatedString(LONG)), red))
        val first = sample(LONG)
        page { DiaryBasicPage(first.copy(entries = first.entries + second), footer = "", icon = null) }
        assertFilledWithWholeLines()
        assertFalse(hasRed())
    }

    private fun sample(text: String, vararg after: DiaryPageBlock) = DiaryPageSample(
        "",
        "",
        listOf(DiaryPageSampleEntry(null, null, listOf(DiaryPageBlock.Paragraph(AnnotatedString(text))) + after))
    )

    private fun ComposeUiTest.page(content: @Composable () -> Unit) = setContent {
        DiaryTheme(darkTheme = false) {
            CompositionLocalProvider(LocalDensity provides Density(SCALE.toFloat())) { DiaryPageSheet(content = content) }
        }
    }

    private fun ComposeUiTest.assertFilledWithWholeLines() {
        val rows = inkRows()
        // 꼬리 글자(아래 10.5~15dp) 위 한 칸을 비움
        val footer = rows.runs().filter { it.first >= FOOTER_TOP * SCALE }
        assertTrue(footer.all { it.last < (PAGE - 10) * SCALE }, "쪽 아래까지 글이 넘침")
        val body = rows.runs().filter { it.first < FOOTER_TOP * SCALE && it.count() > SCALE }
        assertTrue(body.last().last < BODY_END * SCALE, "글이 ${body.last().last / SCALE}dp에서 끝나 꼬리에 붙음")
        assertTrue(body.last().last > 140 * SCALE, "글이 ${body.last().last / SCALE}dp에서 끝나 쪽이 비어 보임")
        assertWhole(body.first(), body.last())
    }

    /** 같은 글자만 쓴 줄이라 높이가 같아야 함. 픽셀 반올림으로 1px은 다를 수 있음 */
    private fun assertWhole(first: IntRange, last: IntRange) =
        assertTrue(abs(first.count() - last.count()) <= 1, "마지막 줄이 잘림(${first.count()}px, ${last.count()}px)")

    /** 본문 폭 안에 글자나 선이 있는 가로줄 */
    private fun ComposeUiTest.inkRows(): BooleanArray {
        val pixels = onRoot().captureToImage().toPixelMap()
        return BooleanArray(PAGE * SCALE) { y ->
            (SIDE * SCALE until (WIDTH - SIDE) * SCALE).any { x -> pixels[x, y].run { red + green + blue } < INK }
        }
    }

    private fun ComposeUiTest.hasRed(): Boolean {
        val pixels = onRoot().captureToImage().toPixelMap()
        return (0 until pixels.height).any { y -> (0 until pixels.width).any { x -> pixels[x, y].run { red > 0.9f && green < 0.1f } } }
    }

    private fun BooleanArray.runs(): List<IntRange> {
        val starts = indices.filter { this[it] && (it == 0 || !this[it - 1]) }
        return starts.map { from -> from until ((from until size).firstOrNull { !this[it] } ?: size) }
    }

    private companion object {
        val LONG = "가".repeat(2_000)

        // 시험 창(높이 768px)에 쪽이 다 들어가는 배율
        const val SCALE = 4
        const val WIDTH = 120
        const val SIDE = 14
        const val PAGE = 170
        const val FOOTER_TOP = 155
        const val BODY_END = 152
        const val INK = 2.2f
    }
}
