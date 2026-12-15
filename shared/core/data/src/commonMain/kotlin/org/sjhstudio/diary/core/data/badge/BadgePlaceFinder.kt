package org.sjhstudio.diary.core.data.badge

import org.sjhstudio.diary.core.platform.PlaceFinder
import org.sjhstudio.diary.core.platform.PlaceLookup

/**
 * 장소를 찾을 때마다 나라를 여권 도장 진행에 넘김
 * [내 위치 가져오기]와 자동 입력이 같은 길을 지나 한 곳에서 셈
 */
class BadgePlaceFinder(private val finder: PlaceFinder, private val badges: BadgeRepository) : PlaceFinder {
    override suspend fun find(withName: Boolean): PlaceLookup =
        finder.find(withName).also { lookup -> (lookup as? PlaceLookup.Found)?.countryCode?.let { badges.placeCountry(it) } }
}
