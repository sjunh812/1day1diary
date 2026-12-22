package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.model.badge.NewBadge

/** 배지 저장소 대역. 다음 [recount]가 돌려줄 배지와 부른 기록을 둠 */
@Suppress("TooManyFunctions") // 저장소 약속을 그대로 흉내 내는 시험 대역
class FakeBadgeRepository(book: BadgeBook? = null) : BadgeRepository {
    override val book = MutableStateFlow(book)

    override val earnedOutsideSave = MutableSharedFlow<List<NewBadge>>(extraBufferCapacity = 1)

    /** 다음 [recount]가 한 번 돌려줄 배지 */
    var next: List<NewBadge> = emptyList()
    var backup: BadgeBackup? = BadgeBackup(emptyMap(), BadgeProgress())
    val merged = mutableListOf<BadgeBackup>()
    val seen = mutableListOf<Badge>()
    var collectionOpens = 0
    var recounts = 0
    var searchOpens = 0
    val themeColors = mutableListOf<String>()
    var editSaves = 0
    var restoredCount = 0

    override suspend fun recount(): List<NewBadge> {
        recounts++
        return next.also { next = emptyList() }
    }

    val hintsShown = mutableListOf<BadgeView>()

    override suspend fun eligibleHint(candidates: List<BadgeView>): BadgeView? = candidates.firstOrNull { candidate ->
        hintsShown.none { it.badge == candidate.badge && it.goal == candidate.goal }
    }

    override suspend fun hintShown(view: BadgeView) {
        hintsShown += view
    }

    override suspend fun seen(badge: Badge) {
        seen += badge
    }

    override suspend fun collectionOpened() {
        collectionOpens++
    }

    override suspend fun openedFromSearch() {
        searchOpens++
    }

    override suspend fun themeColorUsed(id: String) {
        themeColors += id
    }

    override suspend fun editSaved() {
        editSaves++
    }

    override suspend fun placeCountry(countryCode: String?) = Unit

    val used = mutableListOf<Badge>()

    override suspend fun used(badge: Badge) {
        used += badge
    }

    override suspend fun watchOutsideSave() = Unit

    override suspend fun restoring(write: suspend () -> Unit) {
        write()
        restoredCount++
    }

    override suspend fun backup(): BadgeBackup? = backup

    override suspend fun mergeBackup(backup: BadgeBackup) {
        merged += backup
    }
}
