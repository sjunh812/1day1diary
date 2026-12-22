package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiarySelectedFillTest {
    /** 바탕색으로만 알리면 화면 읽기로는 어느 줄을 열었는지 알 수 없음 */
    @Test
    fun opened_settings_row_is_read_as_selected() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Column {
                    DiarySettingsRow("글꼴", onClick = {}, selected = true)
                    DiarySettingsRow("테마", onClick = {})
                }
            }
        }
        onNode(isSelected()).assert(hasText("글꼴"))
    }
}
