package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** Android 시트 창은 시트의 글자색을 보고 상태 표시줄을 검게 할지 희게 할지 정함 */
@OptIn(ExperimentalTestApi::class)
class DiarySheetContentColorTest {
    @Test
    fun sheet_content_is_bright_in_dark_mode() = runComposeUiTest {
        var color = Color.Unspecified
        setContent {
            DiaryTheme(darkTheme = true) {
                DiaryBottomSheet(onDismiss = {}, title = "제목") { color = LocalContentColor.current }
            }
        }
        waitForIdle()
        assertTrue(color.luminance() > 0.5f, "다크 $color")
    }

    @Test
    fun sheet_content_is_dark_in_light_mode() = runComposeUiTest {
        var color = Color.Unspecified
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryBottomSheet(onDismiss = {}, title = "제목") { color = LocalContentColor.current }
            }
        }
        waitForIdle()
        assertTrue(color.luminance() < 0.5f, "라이트 $color")
    }
}
