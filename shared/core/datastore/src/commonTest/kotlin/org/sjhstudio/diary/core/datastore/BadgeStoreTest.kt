package org.sjhstudio.diary.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView

class BadgeStoreTest {
    /** 공간이 차 다시 쓰는 일이 있어도 수정 한 번은 한 번으로 셈 */
    @Test
    fun an_edit_applied_twice_counts_once() = runTest {
        val store = BadgeStore(Twice(), Twice())
        repeat(3) { store.editSaved() }
        assertEquals(3, store.current().progress.editSaves)
    }

    /** 모음에서 본 배지는 다시 알리지 않고, 단계가 오르거나 백업에서 늘면 다시 알림 */
    @Test
    fun a_noticed_badge_is_news_again_only_when_it_grows() = runTest {
        val store = BadgeStore(Twice(), Twice())
        val first = LocalDate(2026, 12, 1)
        val second = LocalDate(2026, 12, 8)
        store.earn(mapOf("a" to listOf(first), "b" to listOf(first)), fresh = setOf("a", "b"))
        assertEquals(emptySet(), store.current().noticed)

        store.noticed()
        assertEquals(setOf("a", "b"), store.current().fresh)
        assertEquals(setOf("a", "b"), store.current().noticed)

        store.earn(mapOf("a" to listOf(first, second)), fresh = setOf("a"))
        assertEquals(setOf("b"), store.current().noticed)

        store.mergeBackup(mapOf("b" to listOf(first, second)), BadgeProgress())
        assertEquals(emptySet(), store.current().noticed)

        store.noticed()
        store.seen("a")
        assertEquals(setOf("b"), store.current().fresh)
        assertEquals(setOf("b"), store.current().noticed)
    }

    private fun hint(badge: Badge, achieved: List<LocalDate> = emptyList()) =
        BadgeView(BadgeStatus(badge, achieved, 9, 10), achieved, fresh = false)

    @Test
    fun hint_history_tracks_each_goal_once_and_survives_reopen_and_merge() = runTest {
        val prefs = Twice()
        val hints = Twice()
        val store = BadgeStore(prefs, hints)
        val now = Instant.parse("2026-12-22T00:00:00Z")
        val first = hint(Badge.ENTRY_COUNT)
        val next = hint(Badge.ENTRY_COUNT, listOf(LocalDate(2026, 12, 20)))
        val other = hint(Badge.FAVORITES)
        val candidates = listOf(first, next, other)
        assertEquals(first, store.eligibleHint(candidates, now - 168.hours))
        store.hintShown(first, now)
        store.hintShown(first, now + 1.hours)
        val otherDevice = BadgeStore(prefs, Twice())
        assertEquals(first, otherDevice.eligibleHint(candidates, now - 168.hours))
        val reopened = BadgeStore(prefs, hints)
        reopened.mergeBackup(emptyMap(), BadgeProgress())
        assertEquals(next, reopened.eligibleHint(candidates, now - 168.hours))
        reopened.hintShown(next, now + 2.hours)
        assertNull(reopened.eligibleHint(candidates, now - 1.hours))
        assertEquals(other, reopened.eligibleHint(candidates, now))
        reopened.hintShown(other, now + 168.hours)
        val last = hint(Badge.PLACES)
        assertNull(reopened.eligibleHint(listOf(last), now))
        assertEquals(last, reopened.eligibleHint(listOf(last), now + 2.hours))
    }

    /** 같은 쓰기를 두 번 반영하는 기록 */
    private class Twice : DataStore<Preferences> {
        private val saved = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = saved

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(transform(saved.value)).also { saved.value = it }
    }
}
