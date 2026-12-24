package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryActionMenuTest {
    // 폭을 고정하면 큰 글자에서 "Wiederherst / ellen"처럼 끊김
    @Test
    fun the_menu_widens_to_its_longest_line_with_large_text() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.size(48.dp)) {
                        DiaryActionMenu(onDismiss = {}) {
                            DiarySheetAction(DiaryIcons.Restore, "Wiederherstellen", DiaryTheme.colors.textPrimary, onClick = {})
                        }
                    }
                }
            }
        }
        val results = mutableListOf<TextLayoutResult>()
        val label = onNodeWithText("Wiederherstellen", useUnmergedTree = true).fetchSemanticsNode()
        check(label.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) == true)
        assertEquals(1, results.single().lineCount)
    }
}
