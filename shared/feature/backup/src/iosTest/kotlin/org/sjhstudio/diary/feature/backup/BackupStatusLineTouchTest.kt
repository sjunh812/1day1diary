package org.sjhstudio.diary.feature.backup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BackupStatus

/** 홈 큰 제목 바로 아래의 백업 줄. 넓힌 누르는 곳이 제목을 덮지 않음 */
@OptIn(ExperimentalTestApi::class)
class BackupStatusLineTouchTest {
    @Test
    fun the_lower_part_of_the_title_opens_the_title() = runComposeUiTest {
        var titles = 0
        var backups = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.size(360.dp, 400.dp).testTag(SCREEN)) {
                    Box(Modifier.fillMaxWidth().height(TITLE).clickable { titles++ })
                    // 홈의 제목과 백업 줄 사이
                    Spacer(Modifier.height(DiarySpacing.x1))
                    BackupStatusLine(BackupStatus(), onOpen = { backups++ })
                }
            }
        }

        fun tap(y: Float) = onNodeWithTag(SCREEN).performTouchInput { click(Offset(60.dp.toPx(), y.dp.toPx())) }

        tap(TITLE.value - 4)
        assertEquals(1 to 0, titles to backups)

        // 글줄 가운데와 48을 채우려고 넓힌 아래쪽
        tap(TITLE.value + 4 + 9)
        tap(TITLE.value + 4 + 18 + 20)
        assertEquals(1 to 2, titles to backups)
    }

    private companion object {
        const val SCREEN = "screen"
        val TITLE = 100.dp
    }
}
