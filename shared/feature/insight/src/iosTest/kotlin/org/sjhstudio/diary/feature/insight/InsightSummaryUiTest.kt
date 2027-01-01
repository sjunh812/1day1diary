package org.sjhstudio.diary.feature.insight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.ContextTips
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodCounts
import org.sjhstudio.diary.core.model.StatsPeriod
import org.sjhstudio.diary.core.testing.FakeContextTips
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.feature.insight.resources.Res
import org.sjhstudio.diary.feature.insight.resources.insight_entry_count
import org.sjhstudio.diary.feature.insight.resources.insight_flow_month
import org.sjhstudio.diary.feature.insight.resources.insight_section_days
import org.sjhstudio.diary.feature.insight.resources.insight_section_moods
import org.sjhstudio.diary.feature.insight.resources.insight_year_map
import org.sjhstudio.diary.feature.insight.resources.tip_insight_open

// 요약 문장 글줄 안의 기분 얼굴. 얼굴 자리 하나라도 잘못 만들면 돌아보기를 여는 순간 앱이 꺼짐
@OptIn(ExperimentalTestApi::class)
class InsightSummaryUiTest {
    private fun show(counts: MoodCounts, dark: Boolean = false, check: ComposeUiTest.() -> Unit = {}) = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = dark) {
                InsightScreen(
                    period = StatsPeriod.Month(YearMonth(2026, 11)),
                    data = InsightData(counts, emptyList(), emptyMap()),
                    today = LocalDate(2026, 11, 8),
                    onKind = {},
                    onPrevious = {},
                    onNext = {},
                    onMood = {},
                    first = LocalDate(2026, 1, 1)
                )
            }
        }
        waitForIdle()
        onNode(hasText("이번 달", substring = true).or(hasText("this month", substring = true, ignoreCase = true)), useUnmergedTree = true)
        check()
    }

    @Test
    fun one_top_mood_draws_its_face_without_crashing() {
        show(MoodCounts(mapOf(Mood.GOOD to 3, Mood.TIRED to 1), noMood = 0))
    }

    @Test
    fun tied_top_moods_draw_every_face_without_crashing() {
        show(MoodCounts(mapOf(Mood.entries[0] to 2, Mood.entries[1] to 2, Mood.entries[2] to 2), noMood = 1), dark = true)
    }

    @Test
    fun no_mood_at_all_still_opens() {
        show(MoodCounts(emptyMap(), noMood = 2))
    }

    // 고급 통계와 같은 분모. 기분 없는 일기를 넣으면 같은 달의 비율이 두 화면에서 달라짐
    @Test
    fun mood_shares_leave_out_entries_without_a_mood() = show(MoodCounts(mapOf(Mood.GOOD to 3, Mood.TIRED to 1), noMood = 4)) {
        onNode(hasText("75%"), useUnmergedTree = true).assertExists()
        onNode(hasText("25%"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun year_sections_have_equal_gaps_after_the_last_month_and_the_map() = runComposeUiTest {
        var december = ""
        var days = ""
        var moods = ""
        var mapLabel = ""
        setContent {
            december = rememberDiaryDateFormat().monthShort(LocalDate(2026, 12, 1))
            days = stringResource(Res.string.insight_section_days)
            moods = stringResource(Res.string.insight_section_moods)
            mapLabel = stringResource(Res.string.insight_year_map, 2026)
            DiaryTheme(darkTheme = false) {
                InsightScreen(
                    period = StatsPeriod.Year(2026),
                    data = InsightData(MoodCounts(mapOf(Mood.GOOD to 1), 0), emptyList(), emptyMap()),
                    today = LocalDate(2026, 12, 1),
                    onKind = {},
                    onPrevious = {},
                    onNext = {},
                    onMood = {},
                    first = LocalDate(2026, 1, 1)
                )
            }
        }
        val lastLabel = onNode(hasText(december), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val grid = onNode(hasContentDescription(mapLabel)).getUnclippedBoundsInRoot()
        val daysGap = onNode(hasText(days)).getUnclippedBoundsInRoot().top - lastLabel.bottom
        val moodsGap = onNode(hasText(moods)).getUnclippedBoundsInRoot().top - grid.bottom
        assertEquals(32f, daysGap.value, 1f)
        assertEquals(32f, moodsGap.value, 1f)
    }

    /** 안내 위아래는 24로 같고, 안내가 없으면 묶음 사이 32 */
    @Test
    fun the_mood_tip_has_equal_gaps_and_leaves_the_section_gap_when_gone() {
        // 안내 상자 높이 48 안에서 글 한 줄 18이 가운데라 글 위아래로 15씩 더 떨어짐
        val inset = 15f
        assertEquals(listOf(24f + inset, 24f + inset), tipGaps(setOf(ContextTip.INSIGHT_OPEN)))
        assertEquals(listOf(32f), tipGaps(emptySet()))
    }

    /** 안내가 있으면 편수 줄 → 안내 글, 안내 글 → 기분 흐름 제목. 없으면 편수 줄 → 기분 흐름 제목 */
    private fun tipGaps(open: Set<ContextTip>): List<Float> {
        startKoin { modules(module { single<ContextTips> { FakeContextTips(open = open) } }) }
        val gaps = mutableListOf<Float>()
        try {
            runComposeUiTest {
                var tip = ""
                var entries = ""
                var flow = ""
                setContent {
                    tip = stringResource(Res.string.tip_insight_open)
                    entries = pluralStringResource(Res.plurals.insight_entry_count, 3, "3")
                    flow = stringResource(Res.string.insight_flow_month)
                    DiaryTheme(darkTheme = false) {
                        InsightScreen(
                            period = StatsPeriod.Month(YearMonth(2026, 11)),
                            data = InsightData(MoodCounts(mapOf(Mood.GOOD to 3), noMood = 0), emptyList(), emptyMap()),
                            today = LocalDate(2026, 11, 8),
                            onKind = {},
                            onPrevious = {},
                            onNext = {},
                            onMood = {},
                            first = LocalDate(2026, 1, 1)
                        )
                    }
                }
                // 중국어는 아래 막대의 편수도 같은 글자라 먼저 나오는 머리말을 고름
                val above = onAllNodes(hasText(entries)).onFirst().getUnclippedBoundsInRoot().bottom
                val below = onNode(hasText(flow)).getUnclippedBoundsInRoot().top
                if (open.isEmpty()) {
                    gaps += (below - above).value
                } else {
                    val text = onNode(hasText(tip)).getUnclippedBoundsInRoot()
                    gaps += (text.top - above).value
                    gaps += (below - text.bottom).value
                }
            }
        } finally {
            stopKoin()
        }
        return gaps.map { it.roundToInt().toFloat() }
    }

    /** 누를 기분이 없는 기간에는 "기분을 누르면"이라고 안내하지 않음 */
    @Test
    fun the_mood_tip_waits_until_there_is_a_mood_to_press() {
        startKoin { modules(module { single<ContextTips> { FakeContextTips(open = setOf(ContextTip.INSIGHT_OPEN)) } }) }
        try {
            runComposeUiTest {
                var tip = ""
                var counts by mutableStateOf(MoodCounts(emptyMap(), noMood = 3))
                setContent {
                    tip = stringResource(Res.string.tip_insight_open)
                    DiaryTheme(darkTheme = false) {
                        InsightScreen(
                            period = StatsPeriod.Month(YearMonth(2026, 11)),
                            data = InsightData(counts, emptyList(), emptyMap()),
                            today = LocalDate(2026, 11, 8),
                            onKind = {},
                            onPrevious = {},
                            onNext = {},
                            onMood = {},
                            first = LocalDate(2026, 1, 1)
                        )
                    }
                }
                onNode(hasText(tip)).assertDoesNotExist()
                counts = MoodCounts(mapOf(Mood.GOOD to 1), noMood = 2)
                onNode(hasText(tip)).assertExists()
            }
        } finally {
            stopKoin()
        }
    }
}
