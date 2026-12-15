package org.sjhstudio.diary.core.ui.badge

import kotlin.test.Test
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
}
