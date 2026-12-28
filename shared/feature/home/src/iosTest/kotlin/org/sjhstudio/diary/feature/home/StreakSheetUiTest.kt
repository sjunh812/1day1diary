package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.resources.Res as DesignRes
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.home_empty_action
import org.sjhstudio.diary.feature.home.resources.streak_day_open
import org.sjhstudio.diary.feature.home.resources.streak_days
import org.sjhstudio.diary.feature.home.resources.streak_days_written
import org.sjhstudio.diary.feature.home.resources.streak_every_day
import org.sjhstudio.diary.feature.home.resources.streak_longest

// 최근 7일 칸: 쓴 날은 얼굴이 보이는 일기, 안 쓴 날은 그 날짜로 쓰기
@OptIn(ExperimentalTestApi::class)
class StreakSheetUiTest {
    private val today = LocalDate(2026, 12, 6)
    private val days =
        (6 downTo 0).map { back ->
            val date = LocalDate.fromEpochDays(today.toEpochDays() - back)
            RecentDay(date, if (back == 1 || back == 0) null else DayEntry("entry-$back", Mood.GOOD))
        }
    private val streak =
        Streak(current = 5, writtenToday = false, start = LocalDate(2026, 12, 1), longest = 5, daysWritten = 5, brokenBefore = false)

    @Test
    fun streak_count_sits_beside_the_close_button() = runComposeUiTest {
        var close = ""
        setContent {
            close = stringResource(DesignRes.string.ds_close)
            DiaryTheme(darkTheme = false) {
                StreakSheet(StreakSheetState(streak, days), today, {}, {}, {}, {})
            }
        }
        waitForIdle()
        val count = onNode(hasText(FIRE, substring = true)).getBoundsInRoot()
        val button = onNodeWithContentDescription(close).getBoundsInRoot()
        assertTrue(count.right <= button.left)
        assertTrue(count.top < button.bottom && count.bottom > button.top)
    }

    @Test
    fun narrow_sheet_moves_the_description_below_the_count() = checkWrappedHeader(320, 1f)

    @Test
    fun large_type_moves_the_description_below_the_count() = checkWrappedHeader(360, 1.4f)

    private fun checkWrappedHeader(width: Int, fontScale: Float) = runComposeUiTest {
        val record = streak.copy(current = 1243, longest = 1243, daysWritten = 1243)
        var label = ""
        var close = ""
        setContent {
            label = stringResource(Res.string.streak_every_day)
            close = stringResource(DesignRes.string.ds_close)
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DiaryTheme(darkTheme = false) {
                    StreakSheet(StreakSheetState(record, days), today, {}, {}, {}, {}, Modifier.width(width.dp))
                }
            }
        }
        waitForIdle()
        val count = onNode(hasText(FIRE, substring = true)).getBoundsInRoot()
        val description = onNode(hasText(label)).getBoundsInRoot()
        val button = onNodeWithContentDescription(close).getBoundsInRoot()
        assertTrue(description.top >= count.bottom, "count=$count description=$description")
        assertEquals(count.left, description.left)
        assertTrue(maxOf(count.right, description.right) <= button.left)
        // 문구가 아래로 내려가도 닫기 버튼은 숫자 옆
        val offset = (count.top + count.bottom) / 2 - (button.top + button.bottom) / 2
        assertTrue(abs(offset.value) <= 5f, "count=$count button=$button")
    }

    /** 이름이 한쪽만 두 줄이 되어도 나란한 두 칸의 높이가 같음 */
    @Test
    fun record_boxes_keep_the_same_height_when_one_label_wraps() = runComposeUiTest {
        var longest = ""
        var written = ""
        setContent {
            val days = pluralStringResource(Res.plurals.streak_days, 5, "5")
            longest = "${stringResource(Res.string.streak_longest)}, $days"
            written = "${stringResource(Res.string.streak_days_written)}, $days"
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    StreakSheet(StreakSheetState(streak, this@StreakSheetUiTest.days), today, {}, {}, {}, {}, Modifier.width(360.dp))
                }
            }
        }
        waitForIdle()
        val left = onNodeWithContentDescription(longest).getBoundsInRoot()
        val right = onNodeWithContentDescription(written).getBoundsInRoot()
        assertEquals(left.bottom - left.top, right.bottom - right.top)
    }

    /** 글자를 200%로 키워도 긴 요일이 이웃 칸을 밀어내지 않고 얼굴이 눌리지 않음 */
    @Test
    fun seven_days_fit_a_small_phone_with_large_type() = runComposeUiTest {
        val labels = mutableListOf<String>()
        setContent {
            val dates = rememberDiaryDateFormat()
            labels.clear()
            days.mapTo(labels) { dates.fullDate(it.date) + if (it.written) ", ${moodName(Mood.GOOD)}" else "" }
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    StreakSheet(StreakSheetState(streak, days), today, {}, {}, {}, {}, Modifier.width(360.dp))
                }
            }
        }
        waitForIdle()
        val cells = labels.map { onNodeWithContentDescription(it).getBoundsInRoot() }
        // 누르는 곳은 보이는 칸보다 좌우로 8씩 넓음
        val outset = DiarySpacing.x2 * 2
        val seventh = (cells.last().right - cells.first().left - outset) / cells.size
        cells.forEach { assertTrue(it.right - it.left - outset in DiaryStreakSize.face..seventh + 1.dp, "cells=$cells") }
    }

    @Test
    fun written_day_opens_its_entry_and_empty_day_writes_on_that_date() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val written = mutableListOf<LocalDate>()
        val labels = mutableMapOf<LocalDate, String>()
        var openLabel = ""
        var writeLabel = ""
        setContent {
            val dates = rememberDiaryDateFormat()
            // 쓴 날은 기분까지 읽음
            days.forEach { labels[it.date] = dates.fullDate(it.date) + if (it.written) ", ${moodName(Mood.GOOD)}" else "" }
            openLabel = stringResource(Res.string.streak_day_open)
            writeLabel = stringResource(Res.string.home_empty_action)
            DiaryTheme(darkTheme = false) {
                StreakSheet(
                    StreakSheetState(streak, days),
                    today,
                    onShare = {},
                    onOpen = { opened += it },
                    onWrite = { written += it },
                    onDismiss = {}
                )
            }
        }
        val writtenDay = days[2].date
        val emptyDay = days[5].date
        val writtenCell = onNodeWithContentDescription(labels.getValue(writtenDay))
        assertEquals(openLabel, writtenCell.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label)
        writtenCell.performClick()
        val emptyCell = onNodeWithContentDescription(labels.getValue(emptyDay))
        assertEquals(writeLabel, emptyCell.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label)
        emptyCell.performClick()
        onNodeWithContentDescription(labels.getValue(today)).performClick()
        assertEquals(listOf("entry-4"), opened)
        assertEquals(listOf(emptyDay, today), written)
    }
}
