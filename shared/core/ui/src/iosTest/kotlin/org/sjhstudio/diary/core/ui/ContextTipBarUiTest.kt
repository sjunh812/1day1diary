package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.ContextTips
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.RecordingTelemetrySink
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.tip_close

// 탭을 오가 다시 그려도 팁 자리가 첫 프레임부터 같음
// 밖에서 끝내도 떠날 때까지 남음
@OptIn(ExperimentalTestApi::class)
class ContextTipBarUiTest {
    private class FakeTips(var open: Set<ContextTip>?) : ContextTips {
        /** 읽기가 끝나지 않으면 화면이 기다리는지 봄 */
        val loaded = CompletableDeferred<Unit>()
        val done = mutableListOf<ContextTip>()

        override fun isOpen(tip: ContextTip): Boolean? = open?.contains(tip)

        override suspend fun load() {
            loaded.await()
            if (open == null) open = ContextTip.entries.toSet()
        }

        override fun done(tip: ContextTip) {
            done += tip
            open = open?.minus(tip)
        }
    }

    private val sink = RecordingTelemetrySink()
    private var tips = FakeTips(ContextTip.entries.toSet())
    private val text = "기분을 누르면 그 기분의 일기를 모아볼 수 있어요."

    @BeforeTest
    fun setUp() {
        startKoin {
            modules(
                module {
                    single<ContextTips> { tips }
                    single { Telemetry(sink, strict = true) }
                }
            )
        }
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun an_open_tip_shows_without_waiting_for_a_read() = runComposeUiTest {
        // 읽기를 끝내지 않아도 이미 쥔 값으로 바로 그림
        setContent { DiaryTheme(darkTheme = false) { ContextTipBar(ContextTip.INSIGHT_OPEN, text) } }
        onNodeWithText(text).assertExists()
    }

    @Test
    fun the_content_below_a_tip_never_moves_when_drawn_again() = runComposeUiTest {
        // 팁 아래 내용의 위치를 그릴 때마다 모음
        // 첫 프레임에 팁이 없으면 다른 값이 섞임
        val ys = mutableListOf<Float>()
        var drawn by mutableStateOf(true)
        setContent {
            DiaryTheme(darkTheme = false) {
                if (drawn) {
                    Column {
                        ContextTipBar(ContextTip.INSIGHT_OPEN, text)
                        Box(Modifier.size(1.dp).onGloballyPositioned { ys += it.positionInRoot().y })
                    }
                }
            }
        }
        waitForIdle()
        // 탭을 옮겼다 돌아옴
        drawn = false
        waitForIdle()
        drawn = true
        waitForIdle()
        assertEquals(listOf("shown"), sink.events.map { it.second["action"] })
        assertEquals(1, ys.distinct().size, "위치: $ys")
        assertTrue(ys.first() > 0f, "팁 높이만큼 내려가 있음")
    }

    @Test
    fun a_tip_not_read_yet_shows_after_the_read() = runComposeUiTest {
        tips.open = null
        setContent { DiaryTheme(darkTheme = false) { ContextTipBar(ContextTip.INSIGHT_OPEN, text) } }
        onNodeWithText(text).assertDoesNotExist()
        tips.loaded.complete(Unit)
        waitUntil(timeoutMillis = 5_000) { onAllNodesText().isNotEmpty() }
    }

    @Test
    fun offscreen_card_is_counted_only_when_it_enters_the_window() = runComposeUiTest {
        var visible by mutableStateOf(false)
        setContent {
            val analytics = rememberGuideAnalytics(AnalyticsEvents.FEEDBACK_CARD)
            Box(Modifier.offset(y = if (visible) 0.dp else 10_000.dp).size(24.dp).then(analytics.impression))
        }
        waitForIdle()
        assertTrue(sink.events.isEmpty())
        visible = true
        waitForIdle()
        assertEquals(listOf("feedback_card" to mapOf("action" to "shown")), sink.events)
    }

    @Test
    fun list_tip_counts_one_impression_and_the_button_even_after_recomposition() = runComposeUiTest {
        var message by mutableStateOf("첫 안내")
        var clicks = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                ContextTipBar(ContextTip.HOME_LIST_STYLE, message, action = "목록 보기") { clicks++ }
            }
        }
        waitForIdle()
        message = "목록 안내"
        waitForIdle()
        onNodeWithText("목록 보기").performClick()
        waitForIdle()
        assertEquals(1, clicks)
        assertEquals(
            listOf("shown", "click").map { "context_tip" to mapOf("tip" to "home_list_style", "action" to it) },
            sink.events
        )
    }

    @Test
    fun closing_hides_it_at_once_and_records_once() = runComposeUiTest {
        setContent { DiaryTheme(darkTheme = false) { ContextTipBar(ContextTip.INSIGHT_OPEN, text) } }
        val close = runBlocking { getString(Res.string.tip_close) }
        onNodeWithContentDescription(close).performClick()
        onNodeWithText(text).assertDoesNotExist()
        assertEquals(listOf(ContextTip.INSIGHT_OPEN), tips.done)
        assertEquals(listOf("shown", "dismiss"), sink.events.map { it.second["action"] })
    }

    @Test
    fun finished_elsewhere_stays_until_the_screen_leaves() = runComposeUiTest {
        var drawn by mutableStateOf(true)
        setContent { DiaryTheme(darkTheme = false) { if (drawn) ContextTipBar(ContextTip.INSIGHT_OPEN, text) } }
        // 돌아보기에서 칸을 눌러 끝냄
        // 넘어가는 동안은 그대로
        tips.done(ContextTip.INSIGHT_OPEN)
        waitForIdle()
        assertEquals(listOf("shown"), sink.events.map { it.second["action"] })
        onNodeWithText(text).assertExists()

        drawn = false
        waitForIdle()
        drawn = true
        waitForIdle()
        onNodeWithText(text).assertDoesNotExist()
    }

    private fun ComposeUiTest.onAllNodesText() = onAllNodes(hasText(text)).fetchSemanticsNodes()
}
