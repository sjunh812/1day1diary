package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyNotDefined
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@OptIn(ExperimentalTestApi::class)
class DiaryNoticeTest {
    /** 아이폰은 글을 가진 곳에 단 표시만 읽음 */
    @Test
    fun only_a_failure_is_announced_and_with_its_words() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryNotice("저장하지 못했어요", failure = true)
                DiaryNotice("30일 뒤에 지워져요")
            }
        }
        onNodeWithText("저장하지 못했어요").assert(expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        onNodeWithText("30일 뒤에 지워져요").assert(keyNotDefined(SemanticsProperties.LiveRegion))
    }
}
