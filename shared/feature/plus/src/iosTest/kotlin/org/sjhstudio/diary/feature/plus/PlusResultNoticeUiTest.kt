package org.sjhstudio.diary.feature.plus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.plus.resources.Res
import org.sjhstudio.diary.feature.plus.resources.plus_restore
import org.sjhstudio.diary.feature.plus.resources.plus_restore_none
import org.sjhstudio.diary.feature.plus.resources.plus_restored

private const val TOAST_MILLIS = 3_000L
private const val PART_MILLIS = 1_000L
private const val FADE_MILLIS = 1_000L

@OptIn(ExperimentalTestApi::class)
class PlusResultNoticeUiTest {
    private var message by mutableStateOf<PlusMessage?>(null)
    private var screen by mutableIntStateOf(0)

    private fun text(res: StringResource) = runBlocking { getString(res) }

    private fun run(check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            DiaryTheme(darkTheme = false) {
                // 회전처럼 화면만 다시 만들어지고 화면 모델의 값은 남음
                key(screen) {
                    val toast = remember { DiaryToastState() }
                    PlusResultNotice(message, toast) { message = null }
                    DiaryToastHost(toast)
                }
            }
        }
        check()
    }

    private fun ComposeUiTest.pass(millis: Long) {
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    @Test
    fun result_survives_a_rotation() = run {
        message = PlusMessage.Restored
        pass(PART_MILLIS)
        onNodeWithText(text(Res.string.plus_restored)).assertIsDisplayed()

        screen++
        pass(PART_MILLIS)
        onNodeWithText(text(Res.string.plus_restored)).assertIsDisplayed()
    }

    @Test
    fun result_is_told_once() = run {
        message = PlusMessage.Restored
        pass(PART_MILLIS)
        pass(TOAST_MILLIS + FADE_MILLIS)
        onNodeWithText(text(Res.string.plus_restored)).assertDoesNotExist()
        assertEquals(null, message)

        screen++
        pass(PART_MILLIS)
        onNodeWithText(text(Res.string.plus_restored)).assertDoesNotExist()
    }

    /** 복원 중에는 버튼이 눌리지 않고 진행 중으로 읽힘. 결제 중에는 진행 표시 없이 눌리지 않기만 함 */
    @Test
    fun restore_button_tells_what_is_going_on() = runComposeUiTest {
        var task by mutableStateOf<PlusTask?>(null)
        setContent {
            DiaryTheme(darkTheme = false) {
                PaywallScreen(
                    PlusUiState(loading = false, task = task),
                    adFreeOwned = false,
                    onClose = {},
                    onRestore = {},
                    onRetry = {},
                    onSelect = {},
                    onBuy = {}
                )
            }
        }
        val restore = onNodeWithText(text(Res.string.plus_restore))
        val loading = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)
        restore.assertIsEnabled().assert(!loading)

        task = PlusTask.Restore
        waitForIdle()
        restore.assertIsNotEnabled().assert(loading)

        task = PlusTask.Buy
        waitForIdle()
        restore.assertIsNotEnabled().assert(!loading)
    }

    @Test
    fun next_result_replaces_the_one_on_screen() = run {
        message = PlusMessage.Restored
        pass(PART_MILLIS)
        message = PlusMessage.RestoreNone
        pass(PART_MILLIS)
        onNodeWithText(text(Res.string.plus_restore_none)).assertIsDisplayed()
    }
}
