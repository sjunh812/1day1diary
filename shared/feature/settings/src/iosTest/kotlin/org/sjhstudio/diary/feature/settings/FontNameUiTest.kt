package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.font_download
import org.sjhstudio.diary.feature.settings.resources.font_new_tag

/** 새 글꼴 꼬리표와 받기 표시가 글꼴 이름의 자리를 빼앗지 않음 */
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

    @Test
    fun the_download_size_sits_at_the_end_of_the_row() = runComposeUiTest {
        assertTrue(downloadLeft(360.dp, fontScale = 1f) > 180.dp, "줄 오른쪽이 아님")
    }

    @Test
    fun the_download_size_moves_below_the_name_at_double_text_size() = runComposeUiTest {
        assertTrue(downloadLeft(280.dp, fontScale = 2f) < DiarySpacing.x10, "이름을 자름")
    }

    /** 받기 전 이름 그림은 칸보다 길면 끝이 잘리지 않고 통째로 줄어듦 */
    @Test
    fun a_long_name_picture_shrinks_to_the_row() = runComposeUiTest {
        val font = DiaryFont.BUSAN_DANDI_MYEONGJO
        var size = IntSize.Zero
        var ratio = 0f
        setContent {
            val picture = painterResource(checkNotNull(font.namePreview(korean = diaryLanguage() == "ko")))
            ratio = picture.intrinsicSize.width / picture.intrinsicSize.height
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.width(120.dp)) {
                        Box(Modifier.onSizeChanged { size = it }) { FontName(font, "") }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(ratio, size.width.toFloat() / size.height, absoluteTolerance = 0.1f, "크기 $size")
    }

    private fun ComposeUiTest.downloadLeft(width: Dp, fontScale: Float): Dp {
        var download = ""
        setContent {
            // 받아서 쓰는 글꼴 가운데 이름이 긴 것
            download = stringResource(Res.string.font_download, fontDownloadSize(DiaryFont.BUSAN_DANDI_MYEONGJO))
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.size(width, 3000.dp)) { FontSettingsScreen(FontUiState(AppSettings()), {}, {}) }
                }
            }
        }
        waitForIdle()
        return onNode(hasText(download), useUnmergedTree = true).getUnclippedBoundsInRoot().left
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
