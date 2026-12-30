package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.LocalTopBarBackHidden
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.file_action
import org.sjhstudio.diary.feature.backup.resources.file_create_no_space
import org.sjhstudio.diary.feature.backup.resources.file_made
import org.sjhstudio.diary.feature.backup.resources.file_place_action
import org.sjhstudio.diary.feature.backup.resources.restore_count_entries
import org.sjhstudio.diary.feature.backup.resources.restore_count_photos

/** 파일로 백업하기의 안내 글 */
@OptIn(ExperimentalTestApi::class)
class FileBackupScreenUiTest {
    @Test
    fun entries_without_photos_are_described_without_a_photo_count() = runComposeUiTest {
        show(photos = 0)
        assertEquals(true, says(runBlocking { getPluralString(Res.plurals.restore_count_entries, 3, "3") }))
        assertEquals(false, says(runBlocking { getPluralString(Res.plurals.restore_count_photos, 0, "0") }))
    }

    @Test
    fun entries_with_photos_show_both_counts() = runComposeUiTest {
        show(photos = 2)
        assertEquals(true, says(runBlocking { getPluralString(Res.plurals.restore_count_entries, 3, "3") }))
        assertEquals(true, says(runBlocking { getPluralString(Res.plurals.restore_count_photos, 2, "2") }))
    }

    /** 저장 창을 닫은 뒤에도 만든 파일을 다시 저장할 수 있음 */
    @Test
    fun a_file_made_first_offers_to_choose_a_place() = runComposeUiTest {
        show(photos = 0, FileBackupUi.Made("a.zip", 5))
        assertEquals(true, says(runBlocking { getString(Res.string.file_made) }))
        assertEquals(true, says(runBlocking { getString(Res.string.file_place_action) }))
        assertEquals(false, says(runBlocking { getString(Res.string.file_action) }))
    }

    /** 두 칸 오른쪽에서는 첫 화면의 뒤로 단추를 숨기지만, 만들기를 멈추거나 나가는 단추는 남김 */
    @Test
    fun a_started_file_can_be_left_beside_the_list() = runComposeUiTest {
        var state by mutableStateOf<FileBackupUi>(FileBackupUi.Idle)
        var backs = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalTopBarBackHidden provides true) {
                    FileBackupScreen(BundleEstimate(entries = 3, photos = 0, bytes = 1), state, {}, {}, { backs++ })
                }
            }
        }
        val back = onNode(keyIsDefined(SemanticsProperties.ContentDescription) and hasClickAction())

        back.assertDoesNotExist()
        listOf(FileBackupUi.Writing(1, 3), FileBackupUi.Made("a.zip", 5), FileBackupUi.Saved("a.zip", 5)).forEachIndexed { index, started ->
            state = started
            back.performClick()
            assertEquals(index + 1, backs)
        }
    }

    private fun ComposeUiTest.show(photos: Int, state: FileBackupUi = FileBackupUi.Idle) {
        setContent {
            DiaryTheme(darkTheme = false) {
                FileBackupScreen(BundleEstimate(entries = 3, photos = photos, bytes = 96 * 1024L), state, {}, {}, {})
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.says(words: String): Boolean = onAllNodes(keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        .any { words in it.text.replace(WORD_JOINER, "") }

    private companion object {
        /** 줄이 낱말 가운데서 끊기지 않게 넣는 글자 */
        const val WORD_JOINER = "\u2060"
    }

    /** 버튼이 스크롤 위에 겹쳐 있어, 보이게 올린 안내가 버튼 뒤에 남으면 안 됨 */
    @Test
    fun a_failed_file_is_told_on_a_low_screen() = runComposeUiTest {
        var failed = ""
        var action = ""
        var state by mutableStateOf<FileBackupUi>(FileBackupUi.Idle)
        setContent {
            failed = stringResource(Res.string.file_create_no_space)
            action = stringResource(Res.string.file_action)
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                DiaryTheme(darkTheme = false) { FileBackupScreen(BundleEstimate(entries = 3, photos = 0, bytes = 1), state, {}, {}, {}) }
            }
        }
        state = FileBackupUi.WriteFailed(UnfinishedFile.NO_SPACE)
        waitForIdle()
        val notice = onNodeWithText(failed).assertIsDisplayed().getUnclippedBoundsInRoot()
        val button = onNodeWithText(action).getUnclippedBoundsInRoot()
        assertTrue(notice.bottom <= button.top, "안내 ${notice.bottom}, 버튼 ${button.top}")
    }
}
