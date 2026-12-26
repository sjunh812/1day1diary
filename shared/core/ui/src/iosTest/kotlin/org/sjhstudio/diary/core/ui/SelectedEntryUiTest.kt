package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.testing.fakeEntryRow

@OptIn(ExperimentalTestApi::class)
class SelectedEntryUiTest {
    private fun row(text: String) = fakeEntryRow(text, LocalDate(2026, 12, 22), text, false)

    /** 넓은 화면에서 옆 칸에 연 일기. 바탕색으로만 알리면 화면 읽기로는 알 수 없음 */
    @Test
    fun opened_card_is_read_as_selected() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                val dates = rememberDiaryDateFormat()
                Column {
                    DiaryEntryCard(row("연 일기"), DiaryTheme.typography.body, dates, selected = true, onClick = {})
                    DiaryEntryCard(row("다른 일기"), DiaryTheme.typography.body, dates, onClick = {})
                }
            }
        }
        onNode(isSelected()).assert(hasText("연 일기", substring = true))
    }
}
