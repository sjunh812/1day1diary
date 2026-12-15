package org.sjhstudio.diary.app.scaffold

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.streak_toast
import org.sjhstudio.diary.app.resources.streak_toast_action
import org.sjhstudio.diary.app.resources.streak_toast_restart
import org.sjhstudio.diary.app.resources.streak_toast_three
import org.sjhstudio.diary.app.resources.streak_toast_two
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.NewBadge

/** 연속 토스트 문구를 일수에 맞게 고르고, [기록 보기]를 눌렀을 때만 시트를 열게 넘김 */
@OptIn(ExperimentalTestApi::class)
class StreakNewsHostUiTest {
    private class RecordingNews : StreakNews {
        val shown = MutableStateFlow<ShownNews?>(null)
        val closed = mutableListOf<Pair<Long, Boolean>>()

        override val news: StateFlow<ShownNews?> = shown
        override val card: StateFlow<AnniversaryCardState?> = MutableStateFlow(null)
        override val sheet: StateFlow<Boolean> = MutableStateFlow(false)
        override val badgeCard: StateFlow<List<NewBadge>?> = MutableStateFlow(null)

        override fun newsClosed(id: Long, openSheet: Boolean) {
            closed += id to openSheet
            shown.value = null
        }

        override fun cardClosed() = Unit

        override fun badgeCardClosed() = Unit

        override fun openSheet() = Unit

        override fun sheetClosed() = Unit
    }

    @Test
    fun streak_toast_picks_the_text_and_opens_the_sheet_only_on_its_action() = runComposeUiTest {
        val news = RecordingNews()
        val toast = DiaryToastState()
        var two = ""
        var three = ""
        var five = ""
        var plainThree = ""
        var restart = ""
        var action = ""
        setContent {
            two = stringResource(Res.string.streak_toast_two)
            three = stringResource(Res.string.streak_toast_three)
            five = pluralStringResource(Res.plurals.streak_toast, 5, "5")
            plainThree = pluralStringResource(Res.plurals.streak_toast, 3, "3")
            restart = stringResource(Res.string.streak_toast_restart)
            action = stringResource(Res.string.streak_toast_action)
            DiaryTheme(darkTheme = false) {
                StreakNewsHost(news, toast)
                DiaryToastHost(toast, reduceMotion = true)
            }
        }

        news.shown.value = ShownNews(0, SaveNews.Streak(2))
        waitUntil(timeoutMillis = 2_000) { onAllNodes(hasText(two)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(action).performClick()
        waitUntil(timeoutMillis = 2_000) { news.closed.size == 1 }

        news.shown.value = ShownNews(1, SaveNews.Streak(3))
        waitUntil(timeoutMillis = 2_000) { onAllNodes(hasText(three)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { news.closed.size == 2 }

        news.shown.value = ShownNews(2, SaveNews.Streak(5))
        waitUntil(timeoutMillis = 2_000) { onAllNodes(hasText(five)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { news.closed.size == 3 }

        // 힘든 기분인 날 3일째는 농담 없이 기본 문구
        news.shown.value = ShownNews(3, SaveNews.Streak(3, hardDay = true))
        waitUntil(timeoutMillis = 2_000) { onAllNodes(hasText(plainThree)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { news.closed.size == 4 }

        news.shown.value = ShownNews(4, SaveNews.Restart)
        waitUntil(timeoutMillis = 2_000) { onAllNodes(hasText(restart)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { news.closed.size == 5 }

        assertEquals(listOf(0L to true, 1L to false, 2L to false, 3L to false, 4L to false), news.closed)
    }
}
