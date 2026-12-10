package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupStatus
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.model.RollbackInfo
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.restore_replace_entry
import org.sjhstudio.diary.feature.backup.resources.restore_replace_title
import org.sjhstudio.diary.feature.backup.resources.rollback_action
import org.sjhstudio.diary.feature.backup.resources.rollback_ask_title

/** 화면을 돌려 다시 그려도 띄운 확인 창이 그대로 남는지 확인 */
@OptIn(ExperimentalTestApi::class)
class BackupConfirmKeptUiTest {
    /** 화면을 내렸다 다시 올림. 저장한 상태만 돌아옴 */
    private fun ComposeUiTest.recreated(content: @Composable () -> Unit): () -> Unit {
        var shown by mutableStateOf(true)
        setContent {
            val holder = rememberSaveableStateHolder()
            if (shown) holder.SaveableStateProvider("screen") { DiaryTheme(darkTheme = false) { content() } }
        }
        return {
            shown = false
            waitForIdle()
            shown = true
            waitForIdle()
        }
    }

    @Test
    fun the_undo_confirm_stays_after_recreation() = runComposeUiTest {
        var action = ""
        var ask = ""
        val recreate =
            recreated {
                action = stringResource(Res.string.rollback_action)
                ask = stringResource(Res.string.rollback_ask_title)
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
                    rollback = RollbackInfo(Clock.System.now() + 3.days, 12, 30)
                )
            }

        onNodeWithText(action).performClick()
        onNodeWithText(ask).assertExists()
        recreate()
        onNodeWithText(ask).assertExists()
    }

    @Test
    fun the_replace_confirm_stays_after_recreation() = runComposeUiTest {
        var replace = ""
        var ask = ""
        val entry =
            BackupEntry(
                "a.snapshot", "phone", "Galaxy S24", "android",
                Instant.parse(
                    "2026-10-31T12:30:00Z"
                ),
                40, 0, 0, "2.6.0", BackupEntryState.Ready
            )
        val preview = RestorePreview(10, 0, 0, 30, 0, 0, 0, false, 8_000_000_000, entriesHere = 30)
        val recreate =
            recreated {
                replace = stringResource(Res.string.restore_replace_entry)
                ask = stringResource(Res.string.restore_replace_title)
                RestorePreviewScreen(RestorePreparation.Ready(entry, preview), {}, {}, {})
            }

        onNodeWithText(replace).performClick()
        onNodeWithText(ask).assertExists()
        recreate()
        onNodeWithText(ask).assertExists()
    }
}
