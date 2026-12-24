package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResultNewsTest {
    private val news = ResultNews<String>()

    @Test
    fun a_seen_result_is_not_told() {
        news.arrive("저장")

        news.see()

        assertNull(news.arrival.value)
        assertTrue(news.seen)
    }

    /** 앞 결과를 보거나 알리는 사이 온 결과까지 지우면 실패가 조용히 사라짐 */
    @Test
    fun a_result_that_came_meanwhile_is_kept() {
        news.arrive("저장")
        val first = checkNotNull(news.arrival.value)
        news.arrive("실패")

        news.see(first)
        news.told(first)

        assertEquals("실패", news.arrival.value?.result)
    }
}
