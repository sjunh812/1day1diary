package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.data.streak.StreakRepository
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.model.Streak
import org.sjhstudio.diary.core.model.StreakArt

/** 화면 시험용 연속 기록. 값을 바로 바꿔 끼움 */
class FakeStreakRepository(
    streak: Streak = Streak.NONE,
    recent: List<RecentDay> = emptyList(),
    var nextAnniversary: Anniversary? = null,
    var hour: Int = DEFAULT_HOUR,
    var last: LocalDate? = null,
    var art: StreakArt? = null,
    var hardDay: Boolean = false
) : StreakRepository {
    override val streak = MutableStateFlow<Streak?>(streak)
    override val recentDays = MutableStateFlow(recent)
    val shown = mutableListOf<Anniversary>()
    var notificationAsked = false

    override suspend fun anniversary(): Anniversary? = nextAnniversary

    override suspend fun markShown(anniversary: Anniversary) {
        shown += anniversary
        nextAnniversary = null
    }

    var restoredCount = 0

    override suspend fun restored() {
        restoredCount++
    }

    /** 있으면 그림 읽기가 이 값이 끝날 때까지 멈춤. 실제 저장소처럼 읽는 사이를 만듦 */
    var artGate: CompletableDeferred<Unit>? = null

    override suspend fun art(anniversary: Anniversary): StreakArt? {
        artGate?.await()
        return art
    }

    override suspend fun reminderHour(): Int = hour

    override suspend fun lastDayHard(): Boolean = hardDay

    override suspend fun lastWritten(): LocalDate? = last

    override suspend fun wasNotificationAsked(): Boolean = notificationAsked

    override suspend fun markNotificationAsked() {
        notificationAsked = true
    }

    private companion object {
        const val DEFAULT_HOUR = 22
    }
}
