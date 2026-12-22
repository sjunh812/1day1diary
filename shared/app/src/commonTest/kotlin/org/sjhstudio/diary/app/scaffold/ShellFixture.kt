package org.sjhstudio.diary.app.scaffold

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.sjhstudio.diary.core.data.AfterSaveTurn
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakePlanRepository
import org.sjhstudio.diary.core.testing.FakeStreakRepository

/** 시험용 저장 뒤 광고. [notice]면 첫 광고 안내 차례, [due]면 광고를 띄움 */
internal class FakeAds(var notice: Boolean = false, var due: Boolean = true) : AfterSaveAds {
    val calls = mutableListOf<String>()
    val shown get() = calls.count { it == "shown" }

    override suspend fun turn() = when {
        notice -> AfterSaveTurn.Notice
        show() -> AfterSaveTurn.Ad
        else -> AfterSaveTurn.None
    }

    override suspend fun noticeAnswered() {
        notice = false
    }

    override suspend fun prepare() {
        calls += "prepared"
    }

    override suspend fun show(): Boolean {
        if (due) calls += "shown"
        return due
    }
}

/** 앱 틀 화면 모델 시험이 함께 쓰는 가짜. 시험 디스패처를 건 뒤에 [shell]을 만듦 */
internal class ShellFixture {
    val streaks = FakeStreakRepository()
    val locked = MutableStateFlow(false)
    val removal = FakeAdRemoval()

    /** 리뷰 차례인지. 띄우면 저장소처럼 차례가 끝남 */
    var reviewDue = false

    /** 띄운 리뷰 창 수 */
    var reviews = 0
    var refreshed = 0
    var askDue = false

    /** 다시 세면 받을 배지. 세면 가져감 */
    var earnable: List<NewBadge> = emptyList()

    /** 저장소처럼 다시 세어 아직 받지 않은 배지를 가져감 */
    fun recount(): List<NewBadge> = earnable.also { earnable = emptyList() }

    fun shell(
        entries: EntryRepository = FakeEntryRepository(),
        ads: AfterSaveAds = FakeAds(),
        screens: MutableList<String> = mutableListOf(),
        badgeHintEvents: BadgeHintEvents? = null,
        badgesEarnedOutsideSave: Flow<List<NewBadge>> = emptyFlow()
    ) = AppShellViewModel(
        entries,
        FakePlanRepository(),
        ads,
        removal,
        locked,
        recountBadges = ::recount,
        streaks = streaks,
        askReview = {
            reviewDue.also {
                if (it) reviews++
                reviewDue = false
            }
        },
        refreshReminders = { refreshed++ },
        notificationAskDue = { askDue },
        notificationAsked = { askDue = false },
        badgeHintEvents = badgeHintEvents,
        badgesEarnedOutsideSave = badgesEarnedOutsideSave
    ) { screens += it }
}
