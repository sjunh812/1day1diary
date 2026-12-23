package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 폭 360 폰에서 닫기와 "Enregistrer"를 뺀 날짜 단추 자리 */
private val DATE_WIDTH = 120.dp
private const val DATE = "30\u00a0sept.\u00a02025"

/** 지난해 날짜가 글자 200%에서 "30 sept. 2…"로 잘리던 것 */
@OptIn(ExperimentalTestApi::class)
class DateTitleUiTest {
    @Test
    fun the_year_is_never_cut() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) { Box(Modifier.width(DATE_WIDTH)) { DateTitle(DATE, onClick = {}) } }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        val measured = onNodeWithText(DATE, useUnmergedTree = true).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        check(measured == true)
        // iOS는 말줄임된 줄도 아니라고 답해 글의 폭과 칸을 견줌
        assertTrue(layouts.single().run { multiParagraph.intrinsics.maxIntrinsicWidth <= size.width + 1f })
    }
}
