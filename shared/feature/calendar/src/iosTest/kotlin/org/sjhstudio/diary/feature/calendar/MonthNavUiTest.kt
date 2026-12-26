package org.sjhstudio.diary.feature.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryTabTopBar
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.calendar.resources.Res
import org.sjhstudio.diary.feature.calendar.resources.calendar_next_month
import org.sjhstudio.diary.feature.calendar.resources.calendar_previous_month

/** 긴 언어의 달 이름이 자리를 다 차지해 다음 달 화살표가 찌그러지던 것 */
@OptIn(ExperimentalTestApi::class)
class MonthNavUiTest {
    private fun arrows(width: Dp, fontScale: Float): List<Dp> {
        var widths = emptyList<Dp>()
        runComposeUiTest {
            var names = emptyList<String>()
            setContent {
                names = listOf(stringResource(Res.string.calendar_previous_month), stringResource(Res.string.calendar_next_month))
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    DiaryTheme(darkTheme = false) {
                        Box(Modifier.width(width)) {
                            DiaryTabTopBar(title = LONG_MONTH, collapsed = { 1f }, onTitleClick = {}) {
                                MonthNav(hasNext = true, showToday = true, onToday = {}, onMove = {})
                            }
                        }
                    }
                }
            }
            widths = names.map { onNodeWithContentDescription(it).getUnclippedBoundsInRoot().width }
        }
        return widths
    }

    @Test
    fun a_long_month_never_squeezes_the_arrows() {
        val full = arrows(600.dp, 1f)
        assertEquals(full, arrows(360.dp, 1f))
        assertEquals(full, arrows(360.dp, 2f))
    }
}

/** 날짜 형식처럼 줄바꿈 없는 공백으로 붙은 달 */
private const val LONG_MONTH = "septiembre\u00a0de\u00a02026"
