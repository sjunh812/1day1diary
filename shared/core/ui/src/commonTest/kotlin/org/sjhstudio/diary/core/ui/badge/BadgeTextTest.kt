package org.sjhstudio.diary.core.ui.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.model.badge.Badge

// 배지마다 이름·조건, 숨은 배지는 힌트까지 있어야 화면에서 비지 않음
class BadgeTextTest {
    @Test
    fun every_badge_has_name_and_condition() {
        for (badge in Badge.entries) {
            badgeText(badge, "name")
            badgeText(badge, "condition")
        }
    }

    @Test
    fun every_hidden_badge_has_hint() {
        for (badge in Badge.entries.filter { it.hidden }) badgeText(badge, "hint")
    }

    /** 남반구 봄은 9~11월이라 조건 문구의 달도 뒤집음 */
    @Test
    fun southern_seasons_name_the_months_they_count() {
        assertEquals(badgeText(Badge.AUTUMN, "condition"), conditionText(Badge.SPRING, flipped = true))
        assertEquals(badgeText(Badge.WINTER, "condition"), conditionText(Badge.SUMMER, flipped = true))
        assertEquals(badgeText(Badge.SPRING, "condition"), conditionText(Badge.SPRING, flipped = false))
    }
}
