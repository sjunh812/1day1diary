package org.sjhstudio.diary.core.ui.share

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.testing.FakeShareRewards
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.share_remove_ads
import org.sjhstudio.diary.core.ui.resources.share_reward_title
import org.sjhstudio.diary.core.ui.resources.share_reward_watch

// 공유 차례: 무료는 광고 안내 시트, 광고 없는 사용자는 바로 공유
@OptIn(ExperimentalTestApi::class)
class ShareGateHostUiTest {
    private class Words {
        var title = ""
        var watch = ""
        var remove = ""
    }

    private var asking = false

    private lateinit var gate: ShareGate

    // 차례를 화면 범위에서 돌려 시험 시계가 기다리게 함
    private fun ComposeUiTest.show(rewards: FakeShareRewards, onShared: () -> Unit): Words {
        val words = Words()
        setContent {
            val scope = rememberCoroutineScope()
            gate = remember { ShareGate(scope, rewards) }
            words.title = stringResource(Res.string.share_reward_title)
            words.watch = stringResource(Res.string.share_reward_watch)
            words.remove = stringResource(Res.string.share_remove_ads)
            val state by gate.state.collectAsStateWithLifecycle()
            // 공유 창 대신 연 것으로 알림
            LaunchedEffect(state.sharing) {
                if (state.sharing) {
                    onShared()
                    gate.shareOpened(opened = true)
                }
            }
            DiaryTheme(darkTheme = false) {
                ShareGateSheets(
                    gate,
                    adFreeSheet = {},
                    askConsent = {
                        DisposableEffect(Unit) {
                            asking = true
                            onDispose { asking = false }
                        }
                    }
                )
            }
        }
        waitForIdle()
        return words
    }

    @Test
    fun free_user_sees_the_reward_sheet_then_shares_after_the_ad() = runComposeUiTest {
        var shared = 0
        val words = show(FakeShareRewards()) { shared++ }
        gate.share()
        waitForIdle()
        onNode(hasText(words.title), useUnmergedTree = true).assertExists()
        onNode(hasText(words.remove), useUnmergedTree = true).assertExists()
        assertEquals(0, shared)
        onNode(hasText(words.watch), useUnmergedTree = true).performClick()
        waitForIdle()
        assertEquals(1, shared)
    }

    // 아직 동의에 답하지 않은 사람은 광고를 받는 동안 동의 창이 떠야 받기가 끝남
    @Test
    fun asks_for_ad_consent_only_while_the_ad_is_loading() = runComposeUiTest {
        val loading = CompletableDeferred<Unit>()
        val words = show(FakeShareRewards().apply { this.loading = loading }) {}
        assertFalse(asking)
        gate.share()
        waitForIdle()
        assertTrue(asking)
        loading.complete(Unit)
        waitForIdle()
        assertFalse(asking)
        onNode(hasText(words.title), useUnmergedTree = true).assertExists()
    }

    // 광고를 보지 않는 사람에게는 동의 창 자리를 열지 않음
    @Test
    fun ad_free_user_shares_directly() = runComposeUiTest {
        var shared = 0
        val words = show(FakeShareRewards(freeUser = false).apply { loading = CompletableDeferred() }) { shared++ }
        gate.share()
        waitForIdle()
        onNode(hasText(words.title), useUnmergedTree = true).assertDoesNotExist()
        assertFalse(asking)
        assertEquals(1, shared)
    }

    @Test
    fun an_ad_that_cannot_be_shown_still_shares() = runComposeUiTest {
        var shared = 0
        val words = show(FakeShareRewards(shows = false)) { shared++ }
        gate.share()
        waitForIdle()
        onNode(hasText(words.watch), useUnmergedTree = true).performClick()
        waitForIdle()
        assertEquals(1, shared)
    }
}
