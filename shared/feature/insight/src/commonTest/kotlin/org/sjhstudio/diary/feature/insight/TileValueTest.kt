package org.sjhstudio.diary.feature.insight

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// 합계 칸에서 크게 보일 앞부분. 자릿수 구분 글자가 무엇이든 숫자를 쪼개지 않음
class TileValueTest {
    private fun head(text: String, number: String) = text.take(TileValue(text, number).numberEnd ?: 0)

    @Test
    fun keeps_the_whole_number_for_every_separator() {
        assertEquals("1,234", head("1,234편", "1,234"))
        assertEquals("1.234", head("1.234 Einträge", "1.234"))
        assertEquals("1\u202F234", head("1\u202F234 entrées", "1\u202F234"))
        assertEquals("1\u00A0234", head("1\u00A0234 entradas", "1\u00A0234"))
        assertEquals("1\u2019234", head("1\u2019234 Tage", "1\u2019234"))
    }

    @Test
    fun words_before_the_number_stay_with_it() {
        assertEquals("约12.3", head("约12.3万字", "12.3"))
    }

    @Test
    fun value_without_number_has_no_split() {
        assertNull(TileValue("저녁", number = null).numberEnd)
    }
}
