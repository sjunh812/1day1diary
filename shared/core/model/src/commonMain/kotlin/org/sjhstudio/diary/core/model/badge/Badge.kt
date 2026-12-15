package org.sjhstudio.diary.core.model.badge

import kotlinx.datetime.LocalDate

/** 배지 묶음. 모음 화면의 차례 */
enum class BadgeGroup {
    STEADY,
    MOMENT,
    TIME_WEATHER,
    SEASON,
    RECORD,
    USE,
    HIDDEN
}

/**
 * 배지 목록
 * [id]는 저장·백업·분석의 열쇠라 바꾸지 않음
 * [tiers]는 단계 문턱. 단계 없는 배지는 하나
 */
enum class Badge(
    val id: String,
    val group: BadgeGroup,
    val tiers: List<Int> = listOf(1),
    /** 해마다 늘어나는 배지(함께한 해, 첫눈) */
    val repeating: Boolean = false
) {
    DAILY_STREAK("daily_streak", BadgeGroup.STEADY, tiers = listOf(7, 30, 100, 365, 1000)),
    ENTRY_COUNT("entry_count", BadgeGroup.STEADY, tiers = listOf(10, 50, 100, 500, 1000)),
    YEARS_TOGETHER("years_together", BadgeGroup.STEADY, repeating = true),
    FULL_MONTH("full_month", BadgeGroup.STEADY),
    FULL_WEEK("full_week", BadgeGroup.STEADY),
    TWELVE_MONTHS("twelve_months", BadgeGroup.STEADY, tiers = listOf(12)),
    BEST_STREAK("best_streak", BadgeGroup.STEADY),
    BEST_AGAIN("best_again", BadgeGroup.STEADY),

    FIRST_ENTRY("first_entry", BadgeGroup.MOMENT),
    COMEBACK("comeback", BadgeGroup.MOMENT),
    NEW_YEAR("new_year", BadgeGroup.MOMENT),
    CHRISTMAS("christmas", BadgeGroup.MOMENT),
    SAME_DAY_LAST_YEAR("same_day_last_year", BadgeGroup.MOMENT),
    LEAP_DAY("leap_day", BadgeGroup.MOMENT),
    SAME_NUMBER("same_number", BadgeGroup.MOMENT),

    MORNING("morning", BadgeGroup.TIME_WEATHER, tiers = listOf(5)),
    NIGHT("night", BadgeGroup.TIME_WEATHER, tiers = listOf(5)),
    RAINY("rainy", BadgeGroup.TIME_WEATHER, tiers = listOf(5)),
    SNOWY("snowy", BadgeGroup.TIME_WEATHER, tiers = listOf(3)),
    FIRST_SNOW("first_snow", BadgeGroup.TIME_WEATHER, repeating = true),
    WEATHER_ALL("weather_all", BadgeGroup.TIME_WEATHER, tiers = listOf(7)),
    ALL_DAY("all_day", BadgeGroup.TIME_WEATHER, tiers = listOf(5)),
    WEEKEND("weekend", BadgeGroup.TIME_WEATHER, tiers = listOf(4)),

    SPRING("spring", BadgeGroup.SEASON, tiers = listOf(SEASON_GOAL)),
    SUMMER("summer", BadgeGroup.SEASON, tiers = listOf(SEASON_GOAL)),
    AUTUMN("autumn", BadgeGroup.SEASON, tiers = listOf(SEASON_GOAL)),
    WINTER("winter", BadgeGroup.SEASON, tiers = listOf(SEASON_GOAL)),
    FOUR_SEASONS("four_seasons", BadgeGroup.SEASON, tiers = listOf(4)),

    PHOTO_ENTRIES("photo_entries", BadgeGroup.RECORD, tiers = listOf(10)),
    PHOTOS_100("photos_100", BadgeGroup.RECORD, tiers = listOf(100)),
    PLACES("places", BadgeGroup.RECORD, tiers = listOf(10)),
    LONG_STORY("long_story", BadgeGroup.RECORD, tiers = listOf(1000)),
    BOOK("book", BadgeGroup.RECORD, tiers = listOf(100_000)),
    MOOD_ALL("mood_all", BadgeGroup.RECORD, tiers = listOf(15)),
    FAVORITES("favorites", BadgeGroup.RECORD, tiers = listOf(10)),
    EDITS("edits", BadgeGroup.RECORD, tiers = listOf(10)),
    LEGACY("legacy", BadgeGroup.RECORD),
    HIGHLIGHTER("highlighter", BadgeGroup.RECORD, tiers = listOf(10)),
    THEME_COLORS("theme_colors", BadgeGroup.RECORD, tiers = listOf(7)),
    DETECTIVE("detective", BadgeGroup.RECORD, tiers = listOf(10)),
    PASSPORT("passport", BadgeGroup.RECORD),

    DRIVE_LINKED("drive_linked", BadgeGroup.USE),
    FIRST_BACKUP("first_backup", BadgeGroup.USE),
    AUTO_BACKUP("auto_backup", BadgeGroup.USE),
    AUTO_FILL("auto_fill", BadgeGroup.USE),
    EXPORTED("exported", BadgeGroup.USE),
    REMINDER_ON("reminder_on", BadgeGroup.USE),

    CHATTY_DAY("chatty_day", BadgeGroup.HIDDEN),
    SHORT_ENTRIES("short_entries", BadgeGroup.HIDDEN),
    ON_THE_HOUR("on_the_hour", BadgeGroup.HIDDEN),
    REGULAR_PLACE("regular_place", BadgeGroup.HIDDEN),
    RAINY_NIGHT("rainy_night", BadgeGroup.HIDDEN),
    AFTER_RAIN("after_rain", BadgeGroup.HIDDEN),
    PHOTO_FULL("photo_full", BadgeGroup.HIDDEN),
    SAME_TIME("same_time", BadgeGroup.HIDDEN),
    SAME_PLACE_YEAR("same_place_year", BadgeGroup.HIDDEN),
    EXCLAMATIONS("exclamations", BadgeGroup.HIDDEN),
    EMOJI_RICH("emoji_rich", BadgeGroup.HIDDEN),
    PHOTO_ONLY("photo_only", BadgeGroup.HIDDEN),
    APP_LOCK("app_lock", BadgeGroup.HIDDEN),
    STREAK_SHARED("streak_shared", BadgeGroup.HIDDEN)
    ;

    val hidden: Boolean get() = group == BadgeGroup.HIDDEN

    /** 예전 앱을 쓴 사람만 받을 수 있어, 받기 전에는 모음과 개수에서 뺌 */
    val shownOnceEarned: Boolean get() = this == LEGACY

    /** 단계가 둘 이상인 배지 */
    val tiered: Boolean get() = tiers.size > 1

    /** 이 판이 아는 단계까지의 받은 날. 뒤 판에서 늘린 단계는 기록에 두고 보이지 않음 */
    fun known(achieved: List<LocalDate>): List<LocalDate> = if (repeating) achieved else achieved.take(tiers.size)

    companion object {
        fun fromId(id: String): Badge? = entries.firstOrNull { it.id == id }
    }
}

private const val SEASON_GOAL = 10
