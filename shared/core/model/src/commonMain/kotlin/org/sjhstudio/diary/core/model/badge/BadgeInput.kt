package org.sjhstudio.diary.core.model.badge

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather

/**
 * 판정에 쓰는 일기 요약. 본문은 담지 않고 센 값만
 * [written]은 저장한 시각(기기 시간대), [date]는 사용자가 고른 일기 날짜
 */
data class BadgeEntry(
    val date: LocalDate,
    val written: LocalDateTime,
    val mood: Mood? = null,
    val weather: Weather? = null,
    val placeName: String? = null,
    val isFavorite: Boolean = false,
    val photoCount: Int = 0,
    val text: TextCount = TextCount.EMPTY,
    val isLegacy: Boolean = false
)

/** 본문에서 센 값 */
data class TextCount(
    /** 앞뒤 공백을 뺀 글자 수(줄바꿈 제외) */
    val chars: Int,
    val emojis: Int,
    val exclamations: Int,
    val highlighted: Boolean
) {
    companion object {
        val EMPTY = TextCount(0, 0, 0, highlighted = false)

        fun of(plainText: String, highlighted: Boolean): TextCount {
            val text = plainText.trim()
            var chars = 0
            var emojis = 0
            var exclamations = 0
            var afterJoiner = false
            var halfFlag = false
            var index = 0
            while (index < text.length) {
                val code = codePointAt(text, index)
                index += if (code > Char.MAX_VALUE.code) 2 else 1
                when {
                    code == ZERO_WIDTH_JOINER -> afterJoiner = true

                    code == VARIATION_SELECTOR || code in SKIN_TONES -> Unit

                    else -> {
                        if (code != '\n'.code && code != '\r'.code) chars++
                        if (code == '!'.code || code == FULLWIDTH_EXCLAMATION) exclamations++
                        // 이어 붙인 이모지(가족 등)는 하나로
                        // 국기는 나라 글자 두 개가 하나
                        val closesFlag = halfFlag && code in FLAG_LETTERS
                        if (isPictograph(code) && !afterJoiner && !closesFlag) emojis++
                        halfFlag = code in FLAG_LETTERS && !closesFlag
                        afterJoiner = false
                    }
                }
            }
            return TextCount(chars, emojis, exclamations, highlighted)
        }

        private fun codePointAt(text: String, index: Int): Int {
            val high = text[index]
            if (high.isHighSurrogate() && index + 1 < text.length) {
                val low = text[index + 1]
                if (low.isLowSurrogate()) {
                    return ((high.code - Char.MIN_HIGH_SURROGATE.code) shl SURROGATE_BITS) +
                        (low.code - Char.MIN_LOW_SURROGATE.code) + SUPPLEMENTARY_START
                }
            }
            return high.code
        }

        private fun isPictograph(code: Int): Boolean = PICTOGRAPHS.any { code in it }

        // 그림 기호, 기타 기호·딩뱃, 마작·도미노·카드·둘러싼 글자
        private val PICTOGRAPHS = listOf(0x1F300..0x1FAFF, 0x2600..0x27BF, 0x1F000..0x1F2FF)
        private const val SURROGATE_BITS = 10
        private const val SUPPLEMENTARY_START = 0x10000

        private const val ZERO_WIDTH_JOINER = 0x200D
        private const val VARIATION_SELECTOR = 0xFE0F
        private const val FULLWIDTH_EXCLAMATION = 0xFF01
        private val FLAG_LETTERS = 0x1F1E6..0x1F1FF
        private val SKIN_TONES = 0x1F3FB..0x1F3FF
    }
}

/** 일기로 다시 셀 수 없는 동작 기록 */
data class BadgeProgress(
    /** 검색 결과에서 일기를 연 날 */
    val searchOpenDays: Set<LocalDate> = emptySet(),
    /** 고른 적 있는 무료 테마 색 id */
    val themeColorsUsed: Set<String> = emptySet(),
    val editSaves: Int = 0,
    /** 기기 지역과 다른 나라에서 장소를 가져온 적 있음 */
    val abroad: Boolean = false,
    /** 써 본 기능의 배지 id(알차게 쓰기, 잠금, 공유) */
    val used: Set<String> = emptySet()
)
