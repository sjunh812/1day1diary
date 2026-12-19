package org.sjhstudio.diary.feature.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpRect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.resources.Res as DsRes
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.mood_theme_clay_tag
import org.sjhstudio.diary.feature.settings.resources.mood_theme_preview_body
import org.sjhstudio.diary.feature.settings.resources.settings_plus_action

@OptIn(ExperimentalTestApi::class)
class MoodThemePreviewTest {
    private val DpRect.centerY: Float get() = (top.value + bottom.value) / 2

    @Test
    fun doodleTitleSharesTheCloseButtonRow() = checkPreview(MoodTheme.DOODLE)

    @Test
    fun clayKeepsItsCustomizationHintAboveTheButton() = checkPreview(MoodTheme.CLAY)

    private fun checkPreview(theme: MoodTheme) = runComposeUiTest {
        val name = runBlocking { getString(theme.label()) }
        val close = runBlocking { getString(DsRes.string.ds_close) }
        val description = runBlocking { getString(Res.string.mood_theme_preview_body) }
        val tag = runBlocking { getString(Res.string.mood_theme_clay_tag) }
        val plus = runBlocking { getString(Res.string.settings_plus_action) }
        var purchases = 0
        setContent {
            DiaryTheme(darkTheme = theme == MoodTheme.CLAY) {
                MoodThemeSettingsScreen(
                    look = MoodLook(),
                    canPlus = false,
                    onTheme = { error("미리보기에서는 테마를 바꾸지 않는다") },
                    onSticker = {},
                    onClayLook = {},
                    onPlus = { purchases++ },
                    onBack = {}
                )
            }
        }
        onNodeWithContentDescription(name).performScrollTo().performClick()
        val title = onNodeWithText(name).getUnclippedBoundsInRoot()
        val dismiss = onNodeWithContentDescription(close).getUnclippedBoundsInRoot()
        val body = onNodeWithText(description).getUnclippedBoundsInRoot()
        val button = onNodeWithText(plus)
        assertEquals(title.left, body.left)
        assertTrue(abs(title.centerY - dismiss.centerY) < 1f)
        assertTrue(title.right <= dismiss.left)
        assertTrue(title.bottom < body.top)
        val last = if (theme == MoodTheme.CLAY) {
            onNodeWithText(tag).getUnclippedBoundsInRoot().also { assertTrue(it.top > body.bottom) }
        } else {
            onNodeWithText(tag).assertDoesNotExist()
            body
        }
        assertTrue((button.getUnclippedBoundsInRoot().top - last.bottom).value >= 23.5f)
        button.performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, purchases)
        onNodeWithText(description).assertDoesNotExist()
    }
}
