package org.sjhstudio.diary.feature.plus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 360 폭 휴대폰에서 요금제 칸 안쪽 폭
private val PLAN_LINE_WIDTH = 124.dp

private const val LARGEST_TEXT = 2f

/** 언어마다 가장 긴 한 달 값 */
private val MONTHLY_VALUES = listOf(
    "한 달 약 1,242원",
    "About US$1.25/month",
    "月あたり約¥125",
    "每月約 NT$38",
    "Unos 1,25 €/mes",
    "Cerca de R$ 7,49/mês",
    "Etwa 1,25 €/Monat",
    "Environ 1,25 €/mois"
)

@OptIn(ExperimentalTestApi::class)
class PlanLineUiTest {
    /** 글자를 가장 크게 키워도 한 달 값이 잘리지 않고 글자가 줄어 끝까지 보임 */
    @Test
    fun the_monthly_value_fits_its_box_with_the_largest_text() = runComposeUiTest {
        val lines = mutableMapOf<String, TextLayoutResult>()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, LARGEST_TEXT)) {
                DiaryTheme(darkTheme = false) {
                    val style = DiaryTheme.typography.caption
                    Column(Modifier.width(PLAN_LINE_WIDTH)) {
                        MONTHLY_VALUES.forEach { value ->
                            PhraseText(value, style, maxLines = 1, autoSize = planLineSize(style), onTextLayout = { lines[value] = it })
                        }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(MONTHLY_VALUES.toSet(), lines.keys)
        assertEquals(emptyList(), MONTHLY_VALUES.filter { lines.getValue(it).let { line -> line.hasVisualOverflow || line.lineCount > 1 } })
    }
}
