package org.sjhstudio.diary.feature.backup

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupStatus
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.model.RestoreResult
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.restore_done_also_updated
import org.sjhstudio.diary.feature.backup.resources.restore_done_body
import org.sjhstudio.diary.feature.backup.resources.restore_replace_earlier
import org.sjhstudio.diary.feature.backup.resources.restore_replace_entry
import org.sjhstudio.diary.feature.backup.resources.rollback_until

/** 복원과 되돌리기 안내가 실제로 일어나는 일과 같은지 확인 */
@OptIn(ExperimentalTestApi::class)
class RestoreTruthUiTest {
    /** 마지막 날에도 남은 시각까지 알림 */
    @Test
    fun the_last_day_shows_the_time_the_undo_ends() = runComposeUiTest {
        val until = Clock.System.now() + 5.minutes
        var expected = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                expected = stringResource(Res.string.rollback_until, whenText(until))
                BackupSettingsScreen(
                    BackupStatus(connection = BackupConnection.Connected("diary@gmail.com")),
                    false,
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    rollback = RollbackInfo(until, 12, 30)
                )
            }
        }

        onNodeWithText(expected).assertExists()
    }

    @Test
    fun replacing_again_says_the_earlier_copy_goes_away() = runComposeUiTest {
        val earlier = openReplaceConfirm(replacedBefore = true)

        onNodeWithText(earlier, substring = true).assertExists()
    }

    @Test
    fun the_first_replace_says_nothing_about_an_earlier_copy() = runComposeUiTest {
        val earlier = openReplaceConfirm(replacedBefore = false)

        onNodeWithText(earlier, substring = true).assertDoesNotExist()
    }

    /** 제목이 추가한 편수만 알리므로 바뀐 편수는 본문이 알림 */
    @Test
    fun a_merge_that_adds_and_updates_tells_both() = runComposeUiTest {
        var body = ""
        var updated = ""
        var kept = ""
        setContent {
            body = resultBody(RestoreResult(10, 3, 0, 0, 0, 0))
            updated = pluralStringResource(Res.plurals.restore_done_also_updated, 3, "3")
            kept = stringResource(Res.string.restore_done_body)
        }
        waitForIdle()

        assertEquals("$updated $kept", body)
    }

    private fun ComposeUiTest.openReplaceConfirm(replacedBefore: Boolean): String {
        val made = Instant.parse("2026-10-31T12:30:00Z")
        val entry = BackupEntry("a.snapshot", "phone", "Galaxy S24", "android", made, 40, 0, 0, "2.6.0", BackupEntryState.Ready)
        val preview = RestorePreview(10, 0, 0, 30, 0, 0, 0, false, 8_000_000_000, entriesHere = 30)
        var replace = ""
        var earlier = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                replace = stringResource(Res.string.restore_replace_entry)
                earlier = stringResource(Res.string.restore_replace_earlier)
                RestorePreviewScreen(RestorePreparation.Ready(entry, preview), {}, {}, {}, replacedBefore = replacedBefore)
            }
        }
        onNodeWithText(replace).performClick()
        waitForIdle()
        return earlier
    }
}
