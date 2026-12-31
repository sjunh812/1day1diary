package org.sjhstudio.diary.core.data.streak

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.StreakArt

/** 연속 기록(스펙 016). 홈 칩·기록 시트, 기념일 카드, 알림 시각과 쉬어간 날 */
interface StreakRepository {
    /**
     * 홈 칩과 기록 시트. 읽지 못하는 동안은 null이고 잠시 뒤 다시 읽음
     * 연속 없음(0)과 갈라야 저장 토스트 기준·알림이 읽지 못한 값을 사실로 믿지 않음
     */
    val streak: Flow<Streak?>

    /** 기록 시트 최근 7일 */
    val recentDays: Flow<List<RecentDay>>

    /** 저장 뒤나 홈을 열 때 띄울 기념일 카드. 띄웠으면 [markShown] */
    suspend fun anniversary(): Anniversary?

    suspend fun markShown(anniversary: Anniversary)

    /**
     * 지난 일기를 한꺼번에 넣는 [write]를 감쌈. 들어온 일기로 이미 지난 기념일은 띄우지 않음
     * 넣은 직후 앱이 꺼져도 다음에 셀 때 지난 기념일로 봄
     */
    suspend fun restoring(write: suspend () -> Unit)

    /** 기념일 카드·공유 이미지 그림. 읽지 못하면 null */
    suspend fun art(anniversary: Anniversary): StreakArt?

    /** 연속 알림 시(0~23) */
    suspend fun reminderHour(): Int

    /**
     * 지금 연속의 마지막 날(오늘 썼으면 오늘, 아직이면 어제)에 고른 기분이 힘든 기분인지
     * 카드·토스트·연속 알림 문구를 차분하게 고름. 연속이 없거나 읽지 못하면 거짓
     */
    suspend fun lastDayHard(): Boolean

    /** 오늘까지 마지막으로 쓴 날. 쓴 적이 없거나 읽지 못하면 null */
    suspend fun lastWritten(): LocalDate?

    /** 알림 권한을 이미 물었는지 */
    suspend fun wasNotificationAsked(): Boolean

    suspend fun markNotificationAsked()
}
