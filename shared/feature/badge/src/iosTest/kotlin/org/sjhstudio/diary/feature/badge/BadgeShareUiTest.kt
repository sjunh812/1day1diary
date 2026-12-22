package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.badge.BadgeShareStyle
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_share
import org.sjhstudio.diary.feature.badge.resources.badge_share_sticker_note

@OptIn(ExperimentalTestApi::class)
class BadgeShareUiTest {
    private var name = ""

    @Test
    fun the_sticker_note_sits_right_below_the_preview() = runComposeUiTest {
        var note = ""
        setContent {
            note = stringResource(Res.string.badge_share_sticker_note)
            Sticker()
        }
        waitForIdle()

        val gap = onNodeWithText(note).getUnclippedBoundsInRoot().top - preview().bottom
        assertTrue(abs((gap - DiarySpacing.x4).value) < 1f, "미리보기와 설명 사이 $gap")
    }

    @Test
    fun the_checkerboard_stays_inside_the_preview() = runComposeUiTest {
        setContent { Sticker() }
        waitForIdle()

        val preview = preview()
        val pixels = onRoot().captureToImage().toPixelMap()
        // 미리보기 바로 바깥 4dp
        val right = with(density) { (preview.right + 4.dp).roundToPx() }
        val bottom = with(density) { (preview.bottom + 4.dp).roundToPx() }
        val page = pixels[1, bottom]
        val rows = with(density) { preview.top.roundToPx()..preview.bottom.roundToPx() }
        val columns = with(density) { preview.left.roundToPx()..preview.right.roundToPx() }
        assertTrue(rows.all { pixels[right, it] == page }, "체크무늬가 오른쪽으로 넘침")
        assertTrue(columns.all { pixels[it, bottom] == page }, "체크무늬가 아래로 넘침")
    }

    @Test
    fun the_share_button_keeps_the_bottom_bar_margin() = runComposeUiTest {
        var share = ""
        setContent {
            share = stringResource(Res.string.badge_share)
            Sticker()
        }
        waitForIdle()

        val button = onNode(hasText(share) and hasClickAction()).getUnclippedBoundsInRoot()
        val gap = onNodeWithTag(PAGE).getUnclippedBoundsInRoot().bottom - button.bottom
        assertTrue(abs((gap - DiarySpacing.x3).value) < 1f, "버튼 아래 $gap")
    }

    @Composable
    private fun Sticker() {
        val days = listOf(LocalDate(2026, 12, 3))
        val view = BadgeView(BadgeStatus(Badge.FIRST_ENTRY, days, progress = 1, goal = 1), days, fresh = false)
        name = badgeName(Badge.FIRST_ENTRY)
        DiaryTheme(darkTheme = false) {
            Box(Modifier.requiredSize(400.dp, 860.dp).testTag(PAGE).consumeWindowInsets(WindowInsets.systemBars)) {
                BadgeShareScreen(BadgeShareUiState(view, BadgeShareStyle.Sticker), false, rememberGraphicsLayer(), {}, {}, {})
            }
        }
    }

    private fun ComposeUiTest.preview(): DpRect = onNode(hasContentDescription(name, substring = true)).getUnclippedBoundsInRoot()
}

private const val PAGE = "page"
