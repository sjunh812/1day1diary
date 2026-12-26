package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 하위 화면 제목이 폭 360, 글자 200%에서 잘리던 것 */
@OptIn(ExperimentalTestApi::class)
class DiaryTopBarTest {
    private fun assertWhole(title: String, action: String?) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.width(360.dp)) {
                        DiaryTopBar(title, onBack = {}, action = action?.let { DiaryTopBarAction(it) {} })
                    }
                }
            }
        }
        val node = onNodeWithText(title, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        check(node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true)
        // iOS는 말줄임된 줄도 아니라고 답해 글의 폭과 칸을 견줌
        assertTrue(layouts.single().run { multiParagraph.intrinsics.maxIntrinsicWidth <= size.width + 1f }, "$title 잘림")
        if (action != null) {
            val button = onNodeWithText(action, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue(node.getUnclippedBoundsInRoot().right <= button.left, "$title 겹침")
        }
    }

    @Test
    fun a_long_title_shrinks_to_stay_whole() = assertWhole("Resultado de la transferencia", action = null)

    @Test
    fun a_title_beside_a_wide_button_moves_to_the_free_side() = assertWhole("Papierkorb", action = "Leeren alles")
}
