package org.sjhstudio.diary.feature.trash

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.TrashedEntry
import org.sjhstudio.diary.core.testing.fakeEntryRow
import org.sjhstudio.diary.core.ui.loadFailedRetryLabel
import org.sjhstudio.diary.feature.trash.resources.Res
import org.sjhstudio.diary.feature.trash.resources.trash_days_left
import org.sjhstudio.diary.feature.trash.resources.trash_delete_forever
import org.sjhstudio.diary.feature.trash.resources.trash_empty
import org.sjhstudio.diary.feature.trash.resources.trash_restore

// 잘못 누르면 일기를 영영 잃는 화면이라 시험을 둠
@OptIn(ExperimentalTestApi::class)
class TrashScreenUiTest {
    private val day = LocalDate(2026, 11, 1)

    private fun item(id: String, text: String) =
        TrashedEntry(fakeEntryRow(id, day, text, false), Instant.fromEpochSeconds(1_800_000_000), 12)

    @Test
    fun row_menu_routes_only_the_chosen_action_to_the_tapped_entry() = runComposeUiTest {
        val restored = mutableListOf<String>()
        val confirmations = mutableListOf<String>()
        var restore = ""
        var delete = ""
        val items = listOf(item("a", "첫 일기"), item("b", "두 번째 일기"))
        setContent {
            DiaryTheme(darkTheme = false) {
                restore = stringResource(Res.string.trash_restore)
                delete = stringResource(Res.string.trash_delete_forever)
                TrashScreen(items, {}, { error("전체 삭제") }, { restored += it }, { confirmations += it })
            }
        }

        onNode(hasText("두 번째 일기", substring = true)).performClick()
        waitForIdle()
        assertEquals(emptyList(), restored)
        assertEquals(emptyList(), confirmations)
        onNode(hasText(restore)).performClick()
        waitForIdle()
        assertEquals(listOf("b"), restored)
        assertEquals(0, onAllNodes(hasText(delete)).fetchSemanticsNodes().size)

        onNode(hasText("첫 일기", substring = true)).performClick()
        onNode(hasText(delete)).performClick()
        waitForIdle()
        assertEquals(listOf("a"), confirmations)
        assertEquals(listOf("b"), restored)
        assertEquals(0, onAllNodes(hasText(restore)).fetchSemanticsNodes().size)
    }

    /** 다시 읽다 실패하면 앞 목록을 두지 않음. 복원하거나 지워도 줄이 그대로 남음 */
    @Test
    fun a_failed_read_hides_the_old_rows() = runComposeUiTest {
        var retried = 0
        var empty = ""
        var retry = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                empty = stringResource(Res.string.trash_empty)
                retry = loadFailedRetryLabel()
                TrashScreen(listOf(item("a", "지운 일기")), {}, {}, {}, {}, failed = true, onRetry = { retried++ })
            }
        }
        waitForIdle()

        assertEquals(0, onAllNodes(hasText("지운 일기", substring = true)).fetchSemanticsNodes().size)
        assertEquals(0, onAllNodes(hasText(empty)).fetchSemanticsNodes().size)
        onNode(hasText(retry)).performClick()
        assertEquals(1, retried)
    }

    /** iOS 화면 읽기는 줄 하나에서 다섯 조각까지만 읽어, 본문과 남은 날을 한 글로 둠 */
    @Test
    fun a_row_reads_its_text_and_days_left_together() = runComposeUiTest {
        var left = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                left = pluralStringResource(Res.plurals.trash_days_left, 12, 12)
                TrashScreen(listOf(item("a", "지운 일기")), {}, {}, {}, {})
            }
        }
        waitForIdle()

        onNode(hasText("지운 일기, $left", substring = true)).assertExists()
    }

    @Test
    fun emptying_asks_through_the_callback_and_deletes_nothing_itself() = runComposeUiTest {
        var emptied = 0
        var action = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                action = stringResource(Res.string.trash_empty)
                TrashScreen(listOf(item("a", "지운 일기")), {}, { emptied++ }, {}, {})
            }
        }

        onNode(hasText(action)).performClick()
        waitForIdle()

        assertEquals(1, emptied)
    }

    @Test
    fun an_empty_trash_offers_no_empty_action() = runComposeUiTest {
        var action = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                action = stringResource(Res.string.trash_empty)
                TrashScreen(emptyList(), {}, {}, {}, {})
            }
        }
        waitForIdle()

        assertEquals(0, onAllNodes(hasText(action)).fetchSemanticsNodes().size)
    }

    /** 설정 오른쪽 칸의 다른 화면과 폭이 같아야 옮겨 다닐 때 내용이 튀지 않음 */
    @Test
    fun a_wide_pane_keeps_the_settings_width() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.requiredSize(1000.dp, 700.dp)) {
                    TrashScreen(listOf(item("a", "지운 일기")), {}, {}, {}, {})
                }
            }
        }
        waitForIdle()

        assertEquals(480.dp, onNode(hasText("지운 일기", substring = true)).getUnclippedBoundsInRoot().width)
    }
}
