package org.sjhstudio.diary.app.ads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.reward_not_saved
import org.sjhstudio.diary.core.data.RewardResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/** 받은 보상을 못 적으면 토스트가 실제로 보이고, 한 번만 알림 */
@OptIn(ExperimentalTestApi::class)
class RewardNotSavedNoticeUiTest {
    @Test
    fun the_notice_survives_a_rotation_and_is_told_once() = runComposeUiTest {
        val scope = MainScope()
        val removal = AdRemoval(scope) { RewardResult.EarnedNotSaved }
        val viewModel = AdRemovalViewModel(removal)
        var message = ""
        var screen by mutableIntStateOf(0)
        setContent {
            message = stringResource(Res.string.reward_not_saved)
            DiaryTheme(darkTheme = false) {
                key(screen) {
                    val toast = remember { DiaryToastState() }
                    RewardNotSavedNotice(viewModel, toast)
                    DiaryToastHost(toast)
                }
            }
        }

        removal.watch()
        fun visible() = onAllNodes(hasText(message)).fetchSemanticsNodes().isNotEmpty()
        waitUntil(timeoutMillis = 2_000) { visible() }
        assertTrue(removal.state.value.notSaved, "다 보이기 전에는 지우지 않음")

        screen++
        waitUntil(timeoutMillis = 2_000) { visible() }
        waitUntil(timeoutMillis = 10_000) { !visible() }
        assertFalse(removal.state.value.notSaved, "한 번 알리면 다시 띄우지 않음")
        scope.cancel()
    }
}
