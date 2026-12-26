package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.streak_share_background
import org.sjhstudio.diary.feature.home.resources.streak_share_button
import org.sjhstudio.diary.feature.home.resources.streak_share_lavender
import org.sjhstudio.diary.feature.home.resources.streak_share_ratio
import org.sjhstudio.diary.feature.home.resources.streak_share_story

@OptIn(ExperimentalTestApi::class)
class StreakShareUiTest {
    private var background = ""
    private var lavender = ""
    private var ratio = ""
    private var story = ""
    private var share = ""

    @Test
    fun both_option_names_sit_at_the_same_distance() = runComposeUiTest {
        show()

        // 견본과 칩은 누르는 높이가 48로 같음
        val swatches = onNodeWithContentDescription(lavender).getUnclippedBoundsInRoot().top - bottomOf(background)
        val chips = onNode(hasText(story) and hasClickAction()).getUnclippedBoundsInRoot().top - bottomOf(ratio)
        assertTrue(abs((swatches - chips).value) < 1f, "배경 $swatches, 비율 $chips")
    }

    @Test
    fun the_share_button_keeps_the_bottom_bar_margin() = runComposeUiTest {
        show()

        val button = onNode(hasText(share) and hasClickAction()).getUnclippedBoundsInRoot()
        val gap = onNodeWithTag(PAGE).getUnclippedBoundsInRoot().bottom - button.bottom
        assertTrue(abs((gap - DiarySpacing.x3).value) < 1f, "버튼 아래 $gap")
    }

    private fun ComposeUiTest.show() {
        setContent {
            background = stringResource(Res.string.streak_share_background)
            lavender = stringResource(Res.string.streak_share_lavender)
            ratio = stringResource(Res.string.streak_share_ratio)
            story = stringResource(Res.string.streak_share_story)
            share = stringResource(Res.string.streak_share_button)
            DiaryTheme(darkTheme = false) {
                Box(Modifier.requiredSize(400.dp, 860.dp).testTag(PAGE).consumeWindowInsets(WindowInsets.systemBars)) {
                    StreakShareScreen(StreakShareUiState(), false, rememberGraphicsLayer(), {}, {}, {}, {})
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.bottomOf(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot().bottom
}

private const val PAGE = "page"
