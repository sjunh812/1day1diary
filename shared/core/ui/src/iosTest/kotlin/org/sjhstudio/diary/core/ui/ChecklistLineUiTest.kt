package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BodyTextSize

@OptIn(ExperimentalTestApi::class)
class ChecklistLineUiTest {
    /** iOS는 두 표시를 서로 다른 글꼴로 그려 줄 높이가 달라짐. 체크할 때 아래 글이 움직이면 안 됨 */
    @Test
    fun checking_an_item_keeps_the_lines_below_in_place() {
        val moved = ArrayList<String>()
        for (font in BUNDLED_DIARY_FONTS) {
            for (size in BodyTextSize.entries) {
                runComposeUiTest {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(3f)) {
                            DiaryTheme(darkTheme = false) {
                                val style = diaryBodyTextStyle(font, size) { null }
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    for (mark in MARKS) {
                                        key(mark) {
                                            DiaryRichText("<p>${mark}가<br>${mark}나<br>다</p>", style, Modifier.testTag("[$mark]"))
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

    private companion object {
        val MARKS = listOf("", "☐ ", "☑ ")
    }
}
