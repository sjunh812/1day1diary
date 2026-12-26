package org.sjhstudio.diary.core.data.badge

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.model.badge.NewBadge

/**
 * 배지 판정과 기록
 * 받은 배지는 지우지 않고, 새로 받으면 새 배지로 표시
 */
@Suppress("TooManyFunctions") // 배지를 세는 곳(저장·설정·검색·공유)마다 입구 하나
interface BadgeRepository {
    /** 모음·카드·칩이 보는 상태. 다 읽기 전, 지난 일기로 처음 세기 전, 읽지 못하면 null */
    val book: StateFlow<BadgeBook?>

    /** 저장 밖 동작(검색에서 열기, 테마 색 고르기, 기능 써 보기)으로 받은 배지. 앱 틀이 토스트로 알림 */
    val earnedOutsideSave: Flow<List<NewBadge>>

    /**
     * 지금 일기로 다시 세고 새로 받은 배지를 적어 돌려줌
     * 업데이트 뒤 첫 세기와 복원 뒤에는 지난 날로 적고 빈 목록을 돌려줌(점만)
     */
    suspend fun recount(): List<NewBadge>

    /** 진행이 늘어난 후보 중 이 기기에서 아직 안내할 수 있는 첫 배지 */
    suspend fun eligibleHint(candidates: List<BadgeView>): BadgeView?

    /** 홈에서 실제로 보인 단계만 기록 */
    suspend fun hintShown(view: BadgeView)

    /** 배지 상세를 엶. 그 배지의 새 표시를 지움 */
    suspend fun seen(badge: Badge)

    /** 배지 모음을 엶. 칩과 탭의 새 배지 표시를 지움 */
    suspend fun collectionOpened()

    /** 검색 결과에서 일기를 엶. 받은 배지는 [earnedOutsideSave] */
    suspend fun openedFromSearch()

    /** 무료 테마 색을 고름. 받은 배지는 [earnedOutsideSave] */
    suspend fun themeColorUsed(id: String)

    /** 일기를 수정해 저장. 배지는 저장 뒤 세기에서 */
    suspend fun editSaved()

    /** 장소를 가져온 나라. 기기 지역과 다르면 여권 도장. 배지는 저장 뒤 세기에서 */
    suspend fun placeCountry(countryCode: String?)

    /** 해 본 일(파일 백업, 내보내기, 공유). 받은 배지는 [earnedOutsideSave] */
    suspend fun used(badge: Badge)

    /** 켜 둔 기능과 즐겨찾기를 지켜봄. 바꾸는 순간 받은 배지는 [earnedOutsideSave] */
    suspend fun watchOutsideSave()

    /**
     * 복원으로 지난 일기가 들어옴
     * [write]가 끝날 때까지 다른 세기를 미루고, 들어온 배지는 조건을 채운 날로 조용히 적음
     */
    suspend fun restoring(write: suspend () -> Unit)

    suspend fun backup(): BadgeBackup?

    suspend fun mergeBackup(backup: BadgeBackup)
}
