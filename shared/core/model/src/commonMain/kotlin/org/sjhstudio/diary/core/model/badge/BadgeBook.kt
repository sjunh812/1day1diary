package org.sjhstudio.diary.core.model.badge

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** 배지 하나의 보이는 상태 */
data class BadgeView(
    val status: BadgeStatus,
    /** 기기에 남은 단계별 받은 날. 일기를 지워도 줄지 않음 */
    val achieved: List<LocalDate>,
    val fresh: Boolean
) {
    val badge: Badge get() = status.badge
    val earned: Boolean get() = achieved.isNotEmpty()
    val tier: Int get() = achieved.size

    internal val reachedTier: Int get() = maxOf(tier, status.achieved.size)

    /** 다음 목표. 일기를 지워 다시 센 단계가 내려가도 받은 단계 다음 */
    val goal: Int
        get() = if (badge.tiered) badge.tiers.getOrElse(reachedTier) { badge.tiers.last() } else status.goal

    val remaining: Int get() = (goal - status.progress).coerceAtLeast(0)

    fun artNumber(today: LocalDate): Int = badge.artNumber(tier, achieved.firstOrNull(), today)
}

/** 모음 화면 전체. [hasNews]는 새 배지를 받고 아직 모음을 열지 않음 */
data class BadgeBook(val badges: List<BadgeView>, val hasNews: Boolean = false) {
    val earnedCount: Int get() = badges.count { it.earned }
    val freshCount: Int get() = badges.count { it.fresh }

    /** 같은 수만큼 남았으면 방금 한 일과 가까운 조건부터. 카드 그림은 앞 세 개, 홈은 늘어난 후보만 사용 */
    val nearby: List<BadgeView>
        get() = hintOrder.mapNotNull { badge ->
            badges.firstOrNull { it.badge == badge }
        }.filter { view ->
            view.reachedTier < view.badge.tiers.size && view.remaining in 1..2
        }.sortedBy { it.remaining }

    /** 가장 최근에 받은 배지. 같은 날이면 아직 안 본 것 먼저 */
    val latest: BadgeView?
        get() = badges.filter { it.earned }.maxWithOrNull(compareBy({ it.achieved.last() }, { it.fresh }))

    operator fun get(badge: Badge): BadgeView = badges.first { it.badge == badge }
}

private val hintOrder = listOf(Badge.PHOTO_ENTRIES, Badge.FAVORITES, Badge.PLACES, Badge.ENTRY_COUNT)

/** 이번에 새로 받은 배지(단계가 오른 것 포함) */
data class NewBadge(val badge: Badge, val tier: Int, val day: LocalDate, val flipped: Boolean = false) {
    val artNumber: Int get() = badge.artNumber(tier, firstDay = day, today = day)
}

/** 백업에 넣는 배지 */
data class BadgeBackup(val earned: Map<String, List<LocalDate>>, val progress: BadgeProgress)

/**
 * 배지 그림에 새길 숫자. 함께한 해는 햇수, 같은 숫자는 처음 받은 날의 달
 * 같은 숫자를 받기 전에는 다가오는 같은 숫자 날의 달
 */
fun Badge.artNumber(tier: Int, firstDay: LocalDate?, today: LocalDate): Int = when (this) {
    Badge.YEARS_TOGETHER -> tier
    Badge.SAME_NUMBER -> firstDay?.month?.number ?: nextSameNumberMonth(today)
    else -> 0
}

private fun nextSameNumberMonth(today: LocalDate): Int =
    (today.month.number..MONTHS).firstOrNull { month -> month > today.month.number || today.day <= month } ?: 1

private const val MONTHS = 12
