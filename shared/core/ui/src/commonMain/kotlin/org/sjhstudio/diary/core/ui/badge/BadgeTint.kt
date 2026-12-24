package org.sjhstudio.diary.core.ui.badge

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import org.sjhstudio.diary.core.designsystem.theme.DiaryShareBackground
import org.sjhstudio.diary.core.model.badge.Badge

/**
 * 배지 에나멜 색. 상세 위 번짐과 공유 카드 바탕을 고름
 * [color]는 렌더 팔레트(`scripts/badge/apple3.py` APP)의 위쪽 색
 */
enum class BadgeTint(val color: Color, val share: DiaryShareBackground) {
    AMBER(Color(0xFFFFD98A), DiaryShareBackground.Apricot),
    AUTUMN(Color(0xFFFFB57A), DiaryShareBackground.Apricot),
    BLUE(Color(0xFF8DB6FF), DiaryShareBackground.Mist),
    BROWN(Color(0xFFEFBA8A), DiaryShareBackground.Paper),
    CORAL(Color(0xFFFFB4A3), DiaryShareBackground.Apricot),
    DAWN(Color(0xFF7DB8F0), DiaryShareBackground.Lavender),
    FOREST(Color(0xFF8EDDB6), DiaryShareBackground.Sage),
    GOLD(Color(0xFFFFE08A), DiaryShareBackground.Paper),
    GREEN(Color(0xFF8FE3B4), DiaryShareBackground.Sage),
    INDIGO(Color(0xFFA3A2FF), DiaryShareBackground.Lavender),
    LEAFY(Color(0xFFB8E68E), DiaryShareBackground.Sage),
    NIGHT(Color(0xFF8E92E6), DiaryShareBackground.Lavender),
    ORANGE(Color(0xFFFFB38A), DiaryShareBackground.Apricot),
    PINK(Color(0xFFFFA6C6), DiaryShareBackground.Blossom),
    PURPLE(Color(0xFFCBA6FF), DiaryShareBackground.Lavender),
    RED(Color(0xFFFF9C9C), DiaryShareBackground.Blossom),
    ROSE(Color(0xFFFFC2D2), DiaryShareBackground.Blossom),
    SKY(Color(0xFFA6D6FF), DiaryShareBackground.Mist),
    SNOW(Color(0xFFB0D8FF), DiaryShareBackground.Mist),
    TEAL(Color(0xFF8EE0E3), DiaryShareBackground.Mist),
    XMAS(Color(0xFF7FD3A6), DiaryShareBackground.Sage)
}

val Badge.tint: BadgeTint
    get() =
        when (this) {
            Badge.DAILY_STREAK -> BadgeTint.ORANGE
            Badge.ENTRY_COUNT -> BadgeTint.BLUE
            Badge.YEARS_TOGETHER -> BadgeTint.ROSE
            Badge.FULL_MONTH -> BadgeTint.TEAL
            Badge.FULL_WEEK -> BadgeTint.GREEN
            Badge.TWELVE_MONTHS -> BadgeTint.TEAL
            Badge.BEST_STREAK -> BadgeTint.AMBER
            Badge.BEST_AGAIN -> BadgeTint.ORANGE
            Badge.FIRST_ENTRY -> BadgeTint.PURPLE
            Badge.COMEBACK -> BadgeTint.LEAFY
            Badge.NEW_YEAR -> BadgeTint.RED
            Badge.CHRISTMAS -> BadgeTint.XMAS
            Badge.SAME_DAY_LAST_YEAR -> BadgeTint.INDIGO
            Badge.LEAP_DAY -> BadgeTint.ROSE
            Badge.SAME_NUMBER -> BadgeTint.GREEN
            Badge.MORNING -> BadgeTint.GOLD
            Badge.NIGHT -> BadgeTint.NIGHT
            Badge.RAINY -> BadgeTint.SKY
            Badge.SNOWY -> BadgeTint.SNOW
            Badge.FIRST_SNOW -> BadgeTint.SNOW
            Badge.WEATHER_ALL -> BadgeTint.SKY
            Badge.ALL_DAY -> BadgeTint.DAWN
            Badge.WEEKEND -> BadgeTint.BROWN
            Badge.SPRING -> BadgeTint.PINK
            Badge.SUMMER -> BadgeTint.TEAL
            Badge.AUTUMN -> BadgeTint.AUTUMN
            Badge.WINTER -> BadgeTint.BLUE
            Badge.FOUR_SEASONS -> BadgeTint.PURPLE
            Badge.PHOTO_ENTRIES -> BadgeTint.PINK
            Badge.PHOTOS_100 -> BadgeTint.AMBER
            Badge.PLACES -> BadgeTint.FOREST
            Badge.LONG_STORY -> BadgeTint.INDIGO
            Badge.BOOK -> BadgeTint.PURPLE
            Badge.MOOD_ALL -> BadgeTint.CORAL
            Badge.FAVORITES -> BadgeTint.RED
            Badge.EDITS -> BadgeTint.BLUE
            Badge.LEGACY -> BadgeTint.PURPLE
            Badge.HIGHLIGHTER -> BadgeTint.LEAFY
            Badge.THEME_COLORS -> BadgeTint.PURPLE
            Badge.DETECTIVE -> BadgeTint.INDIGO
            Badge.PASSPORT -> BadgeTint.INDIGO
            Badge.DRIVE_LINKED -> BadgeTint.SKY
            Badge.FIRST_BACKUP -> BadgeTint.BLUE
            Badge.AUTO_BACKUP -> BadgeTint.TEAL
            Badge.AUTO_FILL -> BadgeTint.PURPLE
            Badge.EXPORTED -> BadgeTint.INDIGO
            Badge.REMINDER_ON -> BadgeTint.GOLD
            Badge.CHATTY_DAY -> BadgeTint.PINK
            Badge.SHORT_ENTRIES -> BadgeTint.GOLD
            Badge.ON_THE_HOUR -> BadgeTint.RED
            Badge.REGULAR_PLACE -> BadgeTint.TEAL
            Badge.RAINY_NIGHT -> BadgeTint.NIGHT
            Badge.AFTER_RAIN -> BadgeTint.TEAL
            Badge.PHOTO_FULL -> BadgeTint.CORAL
            Badge.SAME_TIME -> BadgeTint.GREEN
            Badge.SAME_PLACE_YEAR -> BadgeTint.FOREST
            Badge.EXCLAMATIONS -> BadgeTint.ORANGE
            Badge.EMOJI_RICH -> BadgeTint.AMBER
            Badge.PHOTO_ONLY -> BadgeTint.PINK
            Badge.APP_LOCK -> BadgeTint.NIGHT
            Badge.STREAK_SHARED -> BadgeTint.CORAL
        }

/** 숨은 배지(받기 전)는 분홍에서 보라로 넘어가는 물음표 그림이라 라벤더 */
val UnknownBadgeTint: BadgeTint = BadgeTint.PURPLE

/** 배지 상세 위 번짐. 배지 색 40%에서 투명으로(다크도 같은 값) */
fun Modifier.badgeGlow(tint: BadgeTint): Modifier =
    background(Brush.verticalGradient(listOf(tint.color.copy(alpha = GLOW_ALPHA), Color.Transparent)))

/** 번짐의 양옆을 바탕색으로 풀기. 레일 옆에서는 색이 세로로 뚝 잘려 보임 */
fun Modifier.badgeGlowSides(canvas: Color): Modifier {
    val start = SideFade.mapIndexed { step, alpha -> GLOW_SIDE * step / SideFade.lastIndex to canvas.copy(alpha = alpha) }
    val end = start.asReversed().map { (at, color) -> 1f - at to color }
    return background(Brush.horizontalGradient(*(start + end).toTypedArray()))
}

private const val GLOW_ALPHA = 0.4f
private const val GLOW_SIDE = 0.35f

// 곧게 풀면 풀리기 시작하는 자리에 세로줄이 보여 양 끝을 눕힌 곡선(smoothstep)
private val SideFade = listOf(1f, 0.844f, 0.5f, 0.156f, 0f)
