package org.sjhstudio.diary.core.model.badge

import kotlinx.datetime.LocalDate

/**
 * 기기에 남긴 배지 상태
 * [earned]는 배지 id마다 단계(반복 배지는 해)별 받은 날. 한 번 받은 단계는 지우지 않음
 */
data class BadgeState(
    val earned: Map<String, List<LocalDate>> = emptyMap(),
    /** 아직 상세를 열어 보지 않은 배지 */
    val fresh: Set<String> = emptySet(),
    /** [fresh] 가운데 배지 모음에서 이미 본 배지. 칩과 탭에는 더 알리지 않음 */
    val noticed: Set<String> = emptySet(),
    val progress: BadgeProgress = BadgeProgress(),
    /** 업데이트 뒤 지난 일기로 처음 세기를 마침. 그 전에는 배지를 보이지 않음 */
    val retroDone: Boolean = false,
    /** 복원·이전으로 지난 일기가 들어옴. 다음 세기는 조건을 채운 날로 적고 알리지 않음 */
    val pastPending: Boolean = false
)

/**
 * [id] 배지의 받은 날 합치기
 * 단계 배지는 높은 단계 쪽, 같은 단계는 이른 날. 반복 배지는 해마다 하나로 모음
 */
fun mergeAchieved(id: String, a: List<LocalDate>, b: List<LocalDate>): List<LocalDate> = if (Badge.fromId(id)?.repeating == true) {
    // 복원으로 더 옛 해가 들어와도 자리로 맞추지 않고 해로 맞춤
    (a + b).groupBy { it.year }.values.map { it.min() }.sorted()
} else {
    List(maxOf(a.size, b.size)) { index -> listOfNotNull(a.getOrNull(index), b.getOrNull(index)).min() }
}

/** 기록에 없던 받은 날. 반복 배지는 없던 해, 단계 배지는 다음 단계부터 */
fun Badge.newlyAchieved(had: List<LocalDate>, achieved: List<LocalDate>): List<LocalDate> =
    if (repeating) achieved.filter { day -> had.none { it.year == day.year } } else achieved.drop(had.size)

/** 진행 합치기: 집합은 합집합, 횟수는 큰 쪽, 나라는 하나라도 참 */
fun BadgeProgress.merge(other: BadgeProgress): BadgeProgress = BadgeProgress(
    searchOpenDays = (searchOpenDays + other.searchOpenDays).sorted().take(SEARCH_DAYS_KEPT).toSet(),
    themeColorsUsed = themeColorsUsed + other.themeColorsUsed,
    editSaves = maxOf(editSaves, other.editSaves),
    abroad = abroad || other.abroad,
    used = used + other.used
)

/** 탐정은 10번이면 다 받아 더 남기지 않음 */
const val SEARCH_DAYS_KEPT = 10
