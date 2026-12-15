package org.sjhstudio.diary.core.ui.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.allDrawableResources

// 배지마다 단계·크기·앞뒤 그림이 모두 있어야 화면에서 비지 않음
class BadgeArtTest {
    @Test
    fun every_badge_has_every_face_for_every_tier() {
        for (badge in Badge.entries) {
            for (tier in 0..badge.tiers.size) {
                for (face in BadgeFace.entries) assertArt(artName(badge, tier, face, 0))
            }
        }
    }

    @Test
    fun numbered_arts_exist_in_both_sizes() {
        for (face in listOf(BadgeFace.SMALL, BadgeFace.LARGE)) {
            for (year in 1..40) assertArt(artName(Badge.YEARS_TOGETHER, 1, face, year))
            for (month in 1..12) assertArt(artName(Badge.SAME_NUMBER, 1, face, month))
        }
    }

    @Test
    fun every_small_art_has_measured_edges() {
        val small = Res.allDrawableResources.keys.filter { it.startsWith("badge_") && !it.endsWith("_back") && !it.endsWith("_large") }
        // 그림을 바꾸고 scripts/badge/reach.py를 다시 돌리지 않으면 실패
        assertEquals(small.toSet(), artReach.keys)
        assertEquals(small.toSet(), artMargin.keys)
    }

    private fun assertArt(name: String) = assertTrue(name in Res.allDrawableResources, name)
}
