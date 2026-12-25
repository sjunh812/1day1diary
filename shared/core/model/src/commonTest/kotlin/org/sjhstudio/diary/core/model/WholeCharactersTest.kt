package org.sjhstudio.diary.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class WholeCharactersTest {
    @Test
    fun an_emoji_on_the_limit_is_left_out_whole() {
        assertEquals("가나", "가나😀다".takeWhole(3))
        assertEquals("가나😀", "가나😀다".takeWhole(4))
        assertEquals("", "😀".takeWhole(1))
    }

    @Test
    fun text_within_the_limit_is_kept() {
        assertEquals("가나😀", "가나😀".takeWhole(4))
        assertEquals("가나😀", "가나😀".takeWhole(10))
        assertEquals("", "".takeWhole(3))
    }

    @Test
    fun an_index_inside_an_emoji_moves_to_its_start() {
        assertEquals(listOf(0, 1, 1, 3, 4), (0..4).map("가😀나"::wholeIndex))
    }
}
