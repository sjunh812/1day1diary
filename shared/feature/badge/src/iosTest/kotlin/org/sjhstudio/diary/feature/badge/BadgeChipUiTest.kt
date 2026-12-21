package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView

@OptIn(ExperimentalTestApi::class)
class BadgeChipUiTest {
    private fun book(fresh: Boolean): BadgeBook {
        val days = listOf(LocalDate(2026, 12, 19))
        return BadgeBook(listOf(BadgeView(BadgeStatus(Badge.FIRST_ENTRY, days, progress = 1, goal = 1), days, fresh = fresh)))
    }

    /** 점은 글자 앞 그림에 붙고 칩 폭은 그대로 */
    @Test
    fun the_fresh_dot_sits_on_the_art() = runComposeUiTest {
        var accent = Color.Unspecified
        setContent {
            DiaryTheme(darkTheme = false) {
                accent = DiaryTheme.colors.accentOnGlass
                Column {
                    BadgeChip(book(fresh = false), onOpen = {})
                    BadgeChip(book(fresh = true), onOpen = {})
                }
            }
        }
        val chips = onAllNodes(hasClickAction())
        assertEquals(chips[0].getUnclippedBoundsInRoot().width, chips[1].getUnclippedBoundsInRoot().width)

        val seen = chips[0].captureToImage().toPixelMap()
        val fresh = chips[1].captureToImage().toPixelMap()
        val dot =
            (0 until fresh.height).flatMap { y ->
                (0 until fresh.width).filter { x -> fresh[x, y].toArgb() == accent.toArgb() && seen[x, y] != fresh[x, y] }.map { it to y }
            }
        assertTrue(dot.isNotEmpty(), "dot not drawn")
        assertTrue(dot.all { (x, y) -> x < fresh.width / 2 && y < fresh.height / 2 }, "dot is not on the top end of the art")
    }
}
