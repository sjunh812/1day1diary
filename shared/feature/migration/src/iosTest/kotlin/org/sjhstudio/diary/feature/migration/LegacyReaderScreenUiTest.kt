package org.sjhstudio.diary.feature.migration

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.migration.resources.Res
import org.sjhstudio.diary.feature.migration.resources.legacy_reader_notice

@OptIn(ExperimentalTestApi::class)
class LegacyReaderScreenUiTest {
    /** 이전 실패 화면(480)에서 들어와도 폭이 바뀌지 않음 */
    @Test
    fun a_wide_window_keeps_the_width_of_the_migration_flow() = runComposeUiTest {
        var notice = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                notice = stringResource(Res.string.legacy_reader_notice)
                Box(Modifier.requiredSize(1000.dp, 700.dp).testTag("창")) {
                    LegacyReaderScreen(LegacyReaderState(loading = false), 2026, {}, {})
                }
            }
        }
        waitForIdle()

        val window = onNode(hasTestTag("창")).getUnclippedBoundsInRoot()
        assertEquals(1000.dp, window.width)
        val text = onNode(hasText(notice)).getUnclippedBoundsInRoot()
        assertTrue(text.left - window.left >= 260.dp, "안내가 480 칸 밖에서 시작함: ${text.left - window.left}")
    }
}
