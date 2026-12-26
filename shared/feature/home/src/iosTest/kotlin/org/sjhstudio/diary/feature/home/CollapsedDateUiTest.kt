package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Entry

/** 폭 360 폰에서 뒤로 단추와 단추 셋을 뺀 날짜 자리 */
private val DATE_WIDTH = 98.dp

/** 접힌 날짜 "2025년 12월 21일"이 기본 글자 크기에서도 잘리던 것 */
@OptIn(ExperimentalTestApi::class)
class CollapsedDateUiTest {
    private val entry = Entry(
        id = "a",
        date = LocalDate(2025, 12, 21),
        time = LocalTime(9, 0),
        bodyHtml = "",
        plainText = "",
        mood = null,
        weather = null,
        placeName = null,
        isFavorite = false,
        createdAt = Instant.fromEpochMilliseconds(0),
        updatedAt = Instant.fromEpochMilliseconds(0)
    )

    private fun dateIsCut(fontScale: Float): Boolean {
        var cut = true
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    DiaryTheme(darkTheme = false) { Box(Modifier.width(DATE_WIDTH)) { CollapsedTitle(entry, { 1f }) } }
                }
            }
            val layouts = mutableListOf<TextLayoutResult>()
            val measured = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .fetchSemanticsNodes().first().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            check(measured == true)
            // iOS는 말줄임된 줄도 아니라고 답해 글의 폭과 칸을 견줌
            cut = layouts.single().run { multiParagraph.intrinsics.maxIntrinsicWidth > size.width + 1f }
        }
        return cut
    }

    @Test
    fun the_year_and_day_are_never_cut() = listOf(1f, 1.3f, 2f).forEach { assertEquals(false, dateIsCut(it), "글자 $it") }
}
