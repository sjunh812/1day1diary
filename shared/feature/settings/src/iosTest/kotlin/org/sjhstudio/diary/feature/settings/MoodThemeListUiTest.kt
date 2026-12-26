package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme

/** 이름 한 줄과 얼굴이 나란한 줄. 얼굴이 이름 아래로 내려가면 이보다 높음 */
private val ONE_LINE_ROW = 56.dp

@OptIn(ExperimentalTestApi::class)
class MoodThemeListUiTest {
    @Test
    fun faces_stay_beside_names_on_a_wide_screen() {
        assertEquals(List(MoodTheme.entries.size) { ONE_LINE_ROW }, rowHeights(width = 480.dp, fontScale = 1f))
    }

    /** 폭 320과 글자 200%에서 "비눗방/울"로 끊기던 것 */
    @Test
    fun every_row_drops_its_faces_when_a_name_does_not_fit() {
        for ((width, fontScale) in listOf(320.dp to 1f, 360.dp to 2f)) {
            val heights = rowHeights(width, fontScale)
            assertTrue(heights.all { it > ONE_LINE_ROW }, "폭 $width 글자 $fontScale: $heights")
        }
    }

    private fun rowHeights(width: Dp, fontScale: Float): List<Dp> {
        var heights = emptyList<Dp>()
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    DiaryTheme(darkTheme = false) {
                        Box(Modifier.size(width, 2000.dp)) {
                            MoodThemeSettingsScreen(
                                look = MoodLook(),
                                canPlus = false,
                                onTheme = {},
                                onSticker = {},
                                onClayLook = {},
                                onPlus = {},
                                onBack = {}
                            )
                        }
                    }
                }
            }
            val rows = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).fetchSemanticsNodes()
            heights = rows.map { with(density) { it.size.height.toDp() } }
        }
        return heights
    }
}
