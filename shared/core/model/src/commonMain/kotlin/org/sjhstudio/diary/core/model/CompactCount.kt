package org.sjhstudio.diary.core.model

/**
 * 큰 수를 짧게 쓸 때의 값. [tenths]는 단위로 잰 값의 10배
 * [small]과 [big]은 언어마다 다른 묶음 단위(한국어·일본어는 만·억, 영어는 천·백만)
 */
data class CompactCount(val tenths: Long, val big: Boolean)

/**
 * [FULL_LIMIT]보다 작으면 그대로 다 적어 null.
 * 그 위는 작은 단위는 정수로, 큰 단위는 소수 한 자리까지
 */
fun compactCount(value: Long, small: Long, big: Long): CompactCount? = when {
    value < FULL_LIMIT -> null

    value < big -> CompactCount(value / small * TENTHS, big = false)

    else -> {
        val tenths = value / (big / TENTHS)
        val whole = tenths / TENTHS
        CompactCount(if (whole >= TENTHS) whole * TENTHS else tenths, big = true)
    }
}

private const val FULL_LIMIT = 100_000L
private const val TENTHS = 10L
