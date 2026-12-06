package org.sjhstudio.diary.core.ui.streak

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.YearWritten
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.anniversary_confirm
import org.sjhstudio.diary.core.ui.resources.anniversary_share
import org.sjhstudio.diary.core.ui.resources.anniversary_streak_title
import org.sjhstudio.diary.core.ui.resources.anniversary_week_line
import org.sjhstudio.diary.core.ui.resources.anniversary_week_line_hard
import org.sjhstudio.diary.core.ui.resources.anniversary_written_line
import org.sjhstudio.diary.core.ui.resources.anniversary_written_title

// 기념일 카드: 제목·한 줄·[공유하기]·[확인]이 보이고 버튼이 각자 할 일을 부르는지
@OptIn(ExperimentalTestApi::class)
class AnniversaryCardUiTest {
    @Test
    fun week_card_shows_title_line_and_buttons() = runComposeUiTest {
        var shares = 0
        var confirms = 0
        var title = ""
        var line = ""
        var share = ""
        var confirm = ""
        setContent {
            title = pluralStringResource(Res.plurals.anniversary_streak_title, 7, "7")
            line = stringResource(Res.string.anniversary_week_line)
            share = stringResource(Res.string.anniversary_share)
            confirm = stringResource(Res.string.anniversary_confirm)
            DiaryTheme(darkTheme = false) {
                AnniversaryCardContent(
                    Anniversary.StreakDays(7, LocalDate(2026, 11, 29)),
                    StreakArt.Days(listOf(Mood.GOOD, null, Mood.SAD, Mood.GOOD, Mood.GOOD, null, Mood.CALM)),
                    onShare = { shares++ },
                    onConfirm = { confirms++ }
                )
            }
        }
        onNode(hasText(title)).assertExists()
        onNode(hasText(line)).assertExists()
        onNode(hasText(share)).performClick()
        onNode(hasText(confirm)).performClick()
        assertEquals(1, shares)
        assertEquals(1, confirms)
    }

    /** 그날 힘든 기분이면 7일 한 줄만 차분한 문구 */
    @Test
    fun hard_day_week_card_uses_the_gentle_line() = runComposeUiTest {
        var hard = ""
        var week = ""
        setContent {
            hard = stringResource(Res.string.anniversary_week_line_hard)
            week = stringResource(Res.string.anniversary_week_line)
            DiaryTheme(darkTheme = false) {
                AnniversaryCardContent(Anniversary.StreakDays(7, LocalDate(2026, 11, 29)), art = null, onShare = {
                }, onConfirm = {}, hardDay = true)
            }
        }
        onNode(hasText(hard)).assertExists()
        onNode(hasText(week)).assertDoesNotExist()
    }

    /** 그림을 못 읽어도 글과 버튼은 그대로 */
    @Test
    fun written_card_without_art_still_shows_words() = runComposeUiTest {
        var title = ""
        var line = ""
        setContent {
            title = pluralStringResource(Res.plurals.anniversary_written_title, 1000, "1,000")
            line = stringResource(Res.string.anniversary_written_line)
            DiaryTheme(darkTheme = false) {
                AnniversaryCardContent(Anniversary.WrittenDays(1000), art = null, onShare = {}, onConfirm = {})
            }
        }
        onNode(hasText(title)).assertExists()
        onNode(hasText(line)).assertExists()
    }

    /** 다 찬 그림부터 그리면 바로 끝남. 공유에서 돌아오거나 화면을 돌려도 다시 차오르지 않음 */
    @Test
    fun a_filled_card_does_not_fill_again() = runComposeUiTest {
        mainClock.autoAdvance = false
        var filledEnds = 0
        var freshEnds = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                Column {
                    WeekCard(filled = true) { filledEnds++ }
                    WeekCard(filled = false) { freshEnds++ }
                }
            }
        }

        mainClock.advanceTimeByFrame()
        assertEquals(1, filledEnds)
        assertEquals(0, freshEnds)

        mainClock.advanceTimeBy(FILL_TIME)
        assertEquals(1, freshEnds)
    }

    /** 해가 많은 그림도 카드가 주어진 높이 안에 다 들어감. 그림만 줄어듦 */
    @Test
    fun long_art_shrinks_so_the_card_fits() = runComposeUiTest {
        var confirm = ""
        var limit by mutableStateOf(Dp.Infinity)
        setContent {
            confirm = stringResource(Res.string.anniversary_confirm)
            LongCard(limit)
        }
        val natural = onNodeWithTag(CARD).getBoundsInRoot().height
        assertTrue(natural > 640.dp, "줄이기 전 $natural")

        limit = 640.dp
        waitForIdle()
        val card = onNodeWithTag(CARD).getBoundsInRoot().height
        assertTrue(card <= 640.dp, "카드 $card")
        onNode(hasText(confirm)).assertIsDisplayed()
    }

    /** 낮은 화면은 그림을 절반까지만 줄이고 그림 칸만 스크롤. 카드는 주어진 높이 안이고 버튼이 보임 */
    @Test
    fun art_scrolls_in_its_box_on_a_short_screen() = runComposeUiTest {
        var confirm = ""
        var limit by mutableStateOf(Dp.Infinity)
        setContent {
            confirm = stringResource(Res.string.anniversary_confirm)
            LongCard(limit)
        }

        limit = 360.dp
        waitForIdle()
        val card = onNodeWithTag(CARD).getBoundsInRoot().height
        assertTrue(card <= 360.dp, "카드 $card")
        onNode(hasText(confirm)).assertIsDisplayed()
        val range = onNode(hasScrollAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(range.maxValue() > 0f, "그림 칸 스크롤 ${range.maxValue()}")
    }

    /** 글과 버튼이 화면을 다 써도 그림 칸은 가장 작은 그림 칸 높이를 지킴 */
    @Test
    fun art_box_keeps_its_least_height_when_words_fill_the_screen() = runComposeUiTest {
        var limit by mutableStateOf(Dp.Infinity)
        setContent { LongCard(limit) }

        limit = 120.dp
        waitForIdle()
        val window = onNode(hasScrollAction()).getBoundsInRoot().height
        assertTrue(window >= DiaryStreakSize.artWindowMin - 1.dp, "그림 칸 $window")
    }

    @Composable
    private fun WeekCard(filled: Boolean, onFillEnd: () -> Unit) = AnniversaryCardContent(
        Anniversary.StreakDays(7, LocalDate(2026, 11, 29)),
        StreakArt.Days(List(7) { Mood.GOOD }),
        onShare = {},
        onConfirm = {},
        filled = filled,
        onFillEnd = onFillEnd
    )

    @Composable
    private fun LongCard(maxHeight: Dp) = DiaryTheme(darkTheme = false) {
        AnniversaryCardContent(
            Anniversary.WrittenDays(10_000),
            StreakArt.Written((1999..2018).map { YearWritten(it, days = 300, length = 365) }),
            onShare = {},
            onConfirm = {},
            modifier = Modifier.width(DiaryStreakSize.card).testTag(CARD),
            maxHeight = maxHeight
        )
    }

    private companion object {
        const val CARD = "card"

        /** 채우기(900ms)보다 넉넉히 */
        const val FILL_TIME = 2_000L
    }
}
