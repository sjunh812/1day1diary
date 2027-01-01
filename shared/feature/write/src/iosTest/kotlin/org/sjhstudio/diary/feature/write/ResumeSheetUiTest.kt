package org.sjhstudio.diary.feature.write

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_continue_failed

@OptIn(ExperimentalTestApi::class)
class ResumeSheetUiTest {
    /** 화면 아래 토스트는 시트에 가려 실패를 시트 안에서 알림 */
    @Test
    fun a_failure_is_shown_inside_the_sheet() = runComposeUiTest {
        var message = ""
        val offer = ResumeOffer(DraftKey.New(), LocalDate(2026, 11, 3), LocalTime(21, 30), "쓰던 글", failed = WriteFailure.CONTINUE)
        setContent {
            message = stringResource(Res.string.write_continue_failed)
            DiaryTheme(darkTheme = false) { ResumeSheet(offer, onContinue = {}, onFresh = {}, onDiscard = {}, onDismiss = {}) }
        }
        waitForIdle()

        onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun a_draft_without_text_tells_its_mood_and_photos() = runComposeUiTest {
        var mood = ""
        val offer = ResumeOffer(DraftKey.New(), LocalDate(2026, 11, 3), LocalTime(21, 30), "", Mood.GOOD, photos = 2)
        setContent {
            mood = moodName(Mood.GOOD)
            DiaryTheme(darkTheme = false) { ResumeSheet(offer, onContinue = {}, onFresh = {}, onDiscard = {}, onDismiss = {}) }
        }
        waitForIdle()

        onNodeWithText("기분 $mood · 사진 2장").assertIsDisplayed()
    }
}
