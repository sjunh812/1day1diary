package org.sjhstudio.diary.feature.write

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 본문이 얼마나 스크롤되고, 선택에서 어느 끝을 따라가는지 */
class EditorScrollTest {
    private val height = 600f
    private val margin = 56f

    @Test
    fun a_visible_line_does_not_scroll() = assertEquals(0f, scrollDistance(572f, 28f, height))

    @Test
    fun a_line_below_scrolls_up_until_it_shows() = assertEquals(20f, scrollDistance(592f, 28f, height))

    @Test
    fun a_line_above_scrolls_down_until_it_shows() = assertEquals(-20f, scrollDistance(-20f, 28f, height))

    // 키보드가 화면을 줄이면 본문 칸 전체가 대상이 됨. 위 80만 맞추고 글 끝(1480)으로 가지 않음
    @Test
    fun a_body_taller_than_the_screen_moves_the_shorter_way() = assertEquals(80f, scrollDistance(80f, 2000f, height))

    @Test
    fun a_written_line_gets_room_above_and_below() =
        assertEquals(Rect(0f, 44f, 1f, 184f), Rect(0f, 100f, 1f, 128f).withRoom(margin, height))

    // 키보드가 올라온 가로 화면처럼 낮으면 남는 높이만 나눠 씀
    @Test
    fun a_low_screen_leaves_only_the_room_it_has() =
        assertEquals(Rect(0f, 90f, 1f, 138f), Rect(0f, 100f, 1f, 128f).withRoom(margin, visible = 48f))

    @Test
    fun a_screen_lower_than_the_line_keeps_its_middle() =
        assertEquals(Rect(0f, 104f, 1f, 124f), Rect(0f, 100f, 1f, 128f).withRoom(margin, visible = 20f))

    @Test
    fun a_hidden_screen_keeps_the_middle_of_the_line() =
        assertEquals(Rect(0f, 114f, 1f, 114f), Rect(0f, 100f, 1f, 128f).withRoom(margin, visible = -10f))

    @Test
    fun dragging_the_end_handle_follows_the_end() = assertEquals(12, moved(TextRange(3, 8), TextRange(3, 12)))

    @Test
    fun dragging_the_start_handle_follows_the_start() = assertEquals(1, moved(TextRange(3, 8), TextRange(1, 8)))

    @Test
    fun a_new_word_from_the_caret_shows_its_end() = assertEquals(9, moved(TextRange(4), TextRange(4, 9)))

    @Test
    fun select_all_stays_where_it_is() =
        listOf(TextRange(3, 8), TextRange(0, 3), TextRange(LENGTH - 3, LENGTH), TextRange(0), TextRange(4), TextRange(LENGTH))
            .forEach { assertNull(moved(it, TextRange(0, LENGTH)), "$it") }

    @Test
    fun picking_another_word_stays_where_it_is() = assertNull(moved(TextRange(3, 8), TextRange(20, 25)))

    @Test
    fun typing_with_a_caret_does_nothing() = assertNull(moved(TextRange(4), TextRange(5)))

    private fun moved(before: TextRange, after: TextRange) = movingEdge(before, after, LENGTH)

    private companion object {
        const val LENGTH = 400
    }
}
