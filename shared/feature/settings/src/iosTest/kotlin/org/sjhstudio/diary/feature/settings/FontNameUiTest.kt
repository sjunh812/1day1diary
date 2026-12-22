package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.font_new_tag

/** 새 글꼴 꼬리표가 글꼴 이름의 자리를 빼앗지 않음 */
@OptIn(ExperimentalTestApi::class)
class FontNameUiTest {
    @Test
    fun the_new_tag_sits_beside_the_name() = runComposeUiTest {
        assertTrue(tagLeft(360.dp, fontScale = 1f) > DiarySpacing.x10, "이름 옆이 아님")
    }

    @Test
    fun the_new_tag_moves_below_the_name_at_double_text_size() = runComposeUiTest {
        assertTrue(tagLeft(280.dp, fontScale = 2f) < DiarySpacing.x10, "이름을 밀어냄")
    }

    private fun ComposeUiTest.tagLeft(width: Dp, fontScale: Float): Dp {
        var tag = ""
        setContent {
            tag = stringResource(Res.string.font_new_tag)
            // 어느 언어에서나 목록에 있는 글꼴
            val newFont = DiaryFont.defaultFor(diaryLanguage())
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.size(width, 3000.dp)) {
                        FontSettingsScreen(FontUiState(AppSettings()), {}, {}, newFonts = setOf(newFont))
                    }
                }
            }
        }
        waitForIdle()
        return onNode(hasText(tag), useUnmergedTree = true).getUnclippedBoundsInRoot().left
    }
}
