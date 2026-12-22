package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.model.ClaySkin
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.clay_skin_title

@OptIn(ExperimentalTestApi::class)
class ClayLookUiTest {
    @Test
    fun skin_dots_start_where_the_title_starts_on_a_wide_phone() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                ClayLookSettingsScreen(
                    look = MoodLook(themeId = "clay"),
                    onHair = {},
                    onSkin = {},
                    onGlasses = {},
                    onBack = {},
                    modifier = Modifier.requiredSize(430.dp, 900.dp)
                )
            }
        }
        waitForIdle()
        val title = onNodeWithText(runBlocking { getString(Res.string.clay_skin_title) }).getUnclippedBoundsInRoot()
        val first = onNodeWithContentDescription(runBlocking { getString(ClaySkin.entries.first().label()) }).getUnclippedBoundsInRoot()
        val inset = (DiaryWriteSize.claySkinTouch - DiaryWriteSize.claySkinDot) / 2
        assertTrue(abs((first.left + inset - title.left).value) < 1f, "제목 ${title.left}, 첫 원 ${first.left + inset}")
    }
}
