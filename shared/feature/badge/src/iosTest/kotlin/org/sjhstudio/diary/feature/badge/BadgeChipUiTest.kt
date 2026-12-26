package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
    private fun book(hasNews: Boolean): BadgeBook {
        val days = listOf(LocalDate(2026, 12, 19))
        return BadgeBook(listOf(BadgeView(BadgeStatus(Badge.FIRST_ENTRY, days, progress = 1, goal = 1), days, fresh = true)), hasNews)
    }

    /** N 표시는 칩 오른쪽 위 모서리에 붙고 칩 폭과 글자는 그대로. 화면 읽기는 새 배지를 함께 읽음 */
    @Test
    fun the_new_mark_sits_on_the_top_end_corner() = runComposeUiTest {
        var accent = Color.Unspecified
        var onAccent = Color.Unspecified
        var label = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                accent = DiaryTheme.colors.accent
                onAccent = DiaryTheme.colors.onAccent
                label = freshBadgeLabel()
                Column {
                    BadgeChip(book(hasNews = false), onOpen = {})
                    BadgeChip(book(hasNews = true), onOpen = {})
                }
            }
        }
        val chips = onAllNodes(hasClickAction())
        assertEquals(chips[0].getUnclippedBoundsInRoot().width, chips[1].getUnclippedBoundsInRoot().width)
        chips[0].assert(!hasContentDescription(label, substring = true))
        chips[1].assert(hasContentDescription(label, substring = true))

        val seen = chips[0].captureToImage().toPixelMap()
        val news = chips[1].captureToImage().toPixelMap()
        fun drawn(color: Color) = (0 until news.height).flatMap { y ->
            (0 until news.width).filter { x -> news[x, y].toArgb() == color.toArgb() && seen[x, y] != news[x, y] }.map { it to y }
        }
        val circle = drawn(accent)
        val glyph = drawn(onAccent)
        assertTrue(circle.isNotEmpty(), "mark not drawn")
        assertTrue(glyph.isNotEmpty(), "N not drawn")
        assertTrue((circle + glyph).all { (x, y) -> x > news.width / 2 && y < news.height / 2 }, "mark is not on the top end corner")
    }
}
