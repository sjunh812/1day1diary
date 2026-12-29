package org.sjhstudio.diary.feature.insight

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodCounts
import org.sjhstudio.diary.core.model.StatsPeriod
import org.sjhstudio.diary.core.ui.moodName

// 폭을 조금씩 줄여 가며 모든 줄바꿈 자리를 지나감
@OptIn(ExperimentalTestApi::class)
class InsightLineBreakUiTest {
    /** 얼굴만 윗줄 끝에 남고 이름이 다음 줄로 떨어지지 않음 */
    @Test
    fun a_mood_face_stays_on_the_line_of_its_name() = sweep { layouts, names ->
        val summary = layouts.first { layout -> names.all { it in layout.text } }
        names.filter { name ->
            val at = summary.text.indexOf(name)
            // 얼굴 그림 자리가 이름까지 품음
            summary.layoutInput.placeholders.none { at >= it.start && at + name.length <= it.end }
        }
    }

    private fun sweep(broken: (List<TextLayoutResult>, List<String>) -> List<String>) = runComposeUiTest {
        var width by mutableIntStateOf(420)
        val names = mutableListOf<String>()
        setContent {
            names.clear()
            names += listOf(moodName(Mood.GOOD), moodName(Mood.LAUGH))
            DiaryTheme(darkTheme = false) {
                Box(Modifier.requiredWidth(width.dp)) {
                    InsightScreen(
                        period = StatsPeriod.Month(YearMonth(2026, 11)),
                        data = InsightData(MoodCounts(mapOf(Mood.GOOD to 6, Mood.LAUGH to 6), noMood = 0), emptyList(), emptyMap()),
                        today = LocalDate(2026, 12, 8),
                        onKind = {},
                        onPrevious = {},
                        onNext = {},
                        onMood = {},
                        first = LocalDate(2026, 1, 1)
                    )
                }
            }
        }
        val failures = mutableListOf<String>()
        for (next in 420 downTo 200 step 4) {
            width = next
            waitForIdle()
            val found = layouts()
            assertTrue(found.isNotEmpty())
            broken(found, names.toList()).forEach { failures += "$next: $it" }
        }
        assertEquals(emptyList(), failures)
    }

    private fun ComposeUiTest.layouts(): List<TextLayoutResult> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                val found = mutableListOf<TextLayoutResult>()
                val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(found)
                if (read == true) found else emptyList()
            }

    private val TextLayoutResult.text get() = layoutInput.text.text
}
