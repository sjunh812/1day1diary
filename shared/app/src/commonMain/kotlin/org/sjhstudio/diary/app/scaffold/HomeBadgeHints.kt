package org.sjhstudio.diary.app.scaffold

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.withTimeoutOrNull
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.diary.DraftRepository
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.ui.launchSafely

/** 직접 쓴 일기와 즐겨찾기만 구분한다. 복원·이전으로 늘어난 수는 홈에서 알리지 않는다. */
class BadgeHintEvents(internal val badges: BadgeRepository) {
    private val saved = MutableStateFlow<BadgeBook?>(null)

    // 잠금이나 화면 이동 전 시작한 쓰기는 뒤늦게 끝나도 안내하지 않는다.
    private val turn = MutableStateFlow(Any())

    internal class Favorite(val before: BadgeBook, val turn: Any)

    internal fun invalidate() {
        turn.value = Any()
    }

    internal fun current(favorite: Favorite): Boolean = favorite.turn === turn.value

    internal val favorites = MutableSharedFlow<Favorite>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    internal fun takeSave(): BadgeBook? = saved.getAndUpdate { null }

    internal fun drafts(source: DraftRepository): DraftRepository = object : DraftRepository by source {
        override suspend fun commit(key: DraftKey): String {
            val before = badges.book.value
            return source.commit(key).also { saved.value = before }
        }
    }

    internal fun entries(source: EntryRepository): EntryRepository = object : EntryRepository by source {
        override suspend fun toggleFavorite(id: String) {
            val token = turn.value
            val before = badges.book.value
            source.toggleFavorite(id)
            if (before != null && turn.value === token) favorites.tryEmit(Favorite(before, token))
        }
    }
}

/** 저장 전에 읽어 둔 수와 같은 작업 뒤의 수를 비교한다. 새 작업이나 화면 이탈은 앞선 후보를 취소한다. */
internal class HomeBadgeHints(private val scope: CoroutineScope, private val events: BadgeHintEvents?) {
    private val visible = MutableStateFlow<BadgeView?>(null)
    val hint = visible.asStateFlow()
    private var lookup: Job? = null
    private var pending: BadgeBook? = null
    private var displayed = false

    init {
        if (events != null) {
            scope.launchSafely {
                events.favorites.collect { event ->
                    if (!events.current(event)) return@collect
                    clear()
                    lookUp(event.before, favorite = true)
                }
            }
        }
    }

    fun saving() {
        clear()
        pending = events?.takeSave()
    }

    fun savedWithoutPrompt() {
        val before = pending ?: return
        pending = null
        lookUp(before, favorite = false)
    }

    private fun lookUp(before: BadgeBook, favorite: Boolean) {
        val badges = events?.badges ?: return
        lookup = scope.launchSafely {
            // 쓰기가 끝났어도 DB 관찰 결과가 아직 도착하지 않았을 수 있다.
            val previous = before.badges.associate { it.badge to it.status.progress }
            fun grew(next: BadgeView) = (!favorite || next.badge == Badge.FAVORITES) &&
                next.status.progress > (previous[next.badge] ?: Int.MAX_VALUE)
            // 일기 수와 사진 수는 별도로 갱신된다. 중간 집계만 보고 조회를 끝내지 않는다.
            val after = withTimeoutOrNull(BOOK_WAIT_MS) {
                badges.book.first { book -> book == null || book.nearby.any(::grew) }
            } ?: return@launchSafely
            val candidates = after.nearby.filter(::grew)
            val next = badges.eligibleHint(candidates) ?: return@launchSafely
            if (badges.book.value?.nearby?.contains(next) != true) return@launchSafely
            visible.value = next
            badges.book.first { book -> book == null || next !in book.nearby }
            visible.value = null
            displayed = false
        }
    }

    fun shown(view: BadgeView) {
        if (displayed || visible.value != view) return
        displayed = true
        scope.launchSafely { events?.badges?.hintShown(view) }
    }

    fun clear() {
        events?.invalidate()
        lookup?.cancel()
        pending = null
        visible.value = null
        displayed = false
    }

    private companion object {
        const val BOOK_WAIT_MS = 2_000L
    }
}
