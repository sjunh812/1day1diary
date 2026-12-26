package org.sjhstudio.diary.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.model.badge.BadgeState
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.model.badge.SEARCH_DAYS_KEPT
import org.sjhstudio.diary.core.model.badge.merge
import org.sjhstudio.diary.core.model.badge.mergeAchieved

/**
 * `badges.preferences_pb`. 받은 배지와 일기로 다시 셀 수 없는 진행
 * 받은 배지는 `id|날짜,날짜` 한 줄씩. 모르는 id는 그대로 두고 읽지 못하는 날짜는 건너뜀
 */
@Suppress("TooManyFunctions") // 받은 배지·진행 기록을 한 파일에 둠
class BadgeStore(dataStore: DataStore<Preferences>, hintHistory: DataStore<Preferences>) {
    private val hints = OverlaidPreferences(hintHistory)
    private val store = OverlaidPreferences(dataStore)

    val state: Flow<BadgeState> = store.data.map { it.toState() }.distinctUntilChanged()

    suspend fun current(): BadgeState = state.first()

    /** 받은 날을 합쳐 적고 [fresh]를 새 배지로 표시. 받은 단계는 줄지 않음 */
    suspend fun earn(achieved: Map<String, List<LocalDate>>, fresh: Set<String>) = store.edit { prefs ->
        val now = prefs.earned()
        val merged = now.toMutableMap()
        achieved.forEach { (id, days) -> merged[id] = mergeAchieved(id, now[id].orEmpty(), days) }
        prefs[EARNED] = merged.encode()
        if (fresh.isNotEmpty()) prefs.markFresh(fresh)
    }

    suspend fun seen(id: String) = store.edit { prefs ->
        prefs[FRESH] = prefs[FRESH].orEmpty() - id
        prefs[NOTICED] = prefs[NOTICED].orEmpty() - id
    }

    /** 배지 모음을 엶. 배지마다의 새 표시는 상세를 열 때까지 남김 */
    suspend fun noticed() = store.edit { prefs -> prefs[NOTICED] = prefs[FRESH].orEmpty() }

    /** 안내 이력은 기기에만 두고 백업과 복원에서 제외 */
    suspend fun eligibleHint(candidates: List<BadgeView>, since: Instant): BadgeView? {
        val prefs = hints.data.first()
        val previous = prefs[PREVIOUS_HINT]
        if (previous != null && previous > since.toEpochMilliseconds()) return null
        val shown = prefs[SHOWN_HINTS].orEmpty()
        return candidates.firstOrNull { it.hintKey() !in shown }
    }

    /** 같은 단계가 다시 그려지거나 저장을 재시도해도 한 번만 셈 */
    suspend fun hintShown(view: BadgeView, now: Instant) {
        val key = view.hintKey()
        hints.edit { prefs ->
            val shown = prefs[SHOWN_HINTS].orEmpty()
            if (key !in shown) {
                prefs[SHOWN_HINTS] = shown + key
                val time = now.toEpochMilliseconds()
                val last = prefs[LAST_HINT]
                if (last != null) prefs[PREVIOUS_HINT] = minOf(last, time)
                prefs[LAST_HINT] = maxOf(last ?: time, time)
            }
        }
    }

    private fun BadgeView.hintKey(): String = badge.id + SEPARATOR + goal

    suspend fun retroDone() = store.edit { it[RETRO_DONE] = true }

    /** 지난 일기가 들어옴. 다음 세기를 조건을 채운 날로 조용히 하게 */
    suspend fun pastArrived() = store.edit { it[PAST_PENDING] = true }

    /** 들어온 지난 일기를 다 셈 */
    suspend fun pastCounted() = store.edit { it.remove(PAST_PENDING) }

    suspend fun openedFromSearch(day: LocalDate) = store.edit { prefs ->
        val days = prefs[SEARCH_DAYS].orEmpty()
        if (days.size < SEARCH_DAYS_KEPT) prefs[SEARCH_DAYS] = days + day.toString()
    }

    suspend fun themeColorUsed(id: String) = store.edit { prefs -> prefs[THEME_COLORS] = prefs[THEME_COLORS].orEmpty() + id }

    /** 늘린 값을 먼저 정함. [OverlaidPreferences]는 같은 쓰기를 두 번 반영할 수 있음 */
    suspend fun editSaved() {
        val next = (store.data.first()[EDIT_SAVES] ?: 0) + 1
        if (next <= EDITS_KEPT) store.edit { prefs -> prefs[EDIT_SAVES] = maxOf(prefs[EDIT_SAVES] ?: 0, next) }
    }

    suspend fun abroad() = store.edit { it[ABROAD] = true }

    /** 기능을 써 봄. [ids]는 그 배지 id */
    suspend fun used(ids: Set<String>) = store.edit { prefs -> prefs[USED] = prefs[USED].orEmpty() + ids }

    /** 백업에서 읽은 배지와 진행을 합침. 새로 생긴 배지는 새 배지로 */
    suspend fun mergeBackup(achieved: Map<String, List<LocalDate>>, progress: BadgeProgress) = store.edit { prefs ->
        val now = prefs.earned()
        val merged = now.toMutableMap()
        achieved.forEach { (id, days) -> merged[id] = mergeAchieved(id, now[id].orEmpty(), days) }
        prefs[EARNED] = merged.encode()
        val added = merged.filter { (id, days) -> days.size > now[id].orEmpty().size }.keys
        if (added.isNotEmpty()) prefs.markFresh(added)
        prefs.writeProgress(prefs.progress().merge(progress))
    }

    /** 모음에서 본 배지도 단계가 오르면 다시 알림 */
    private fun MutablePreferences.markFresh(ids: Set<String>) {
        this[FRESH] = this[FRESH].orEmpty() + ids
        this[NOTICED] = this[NOTICED].orEmpty() - ids
    }

    private fun Preferences.toState() = BadgeState(
        earned = earned(),
        fresh = this[FRESH].orEmpty(),
        noticed = this[NOTICED].orEmpty(),
        progress = progress(),
        retroDone = this[RETRO_DONE] == true,
        pastPending = this[PAST_PENDING] == true
    )

    private fun Preferences.earned(): Map<String, List<LocalDate>> = this[EARNED].orEmpty().mapNotNull { line ->
        val id = line.substringBefore(SEPARATOR)
        val days = line.substringAfter(SEPARATOR, "").split(DAY_SEPARATOR).mapNotNull(LocalDate.Formats.ISO::parseOrNull)
        if (id.isEmpty() || days.isEmpty()) null else id to days
    }.toMap()

    private fun Preferences.progress() = BadgeProgress(
        searchOpenDays = this[SEARCH_DAYS].orEmpty().mapNotNull(LocalDate.Formats.ISO::parseOrNull).toSet(),
        themeColorsUsed = this[THEME_COLORS].orEmpty(),
        editSaves = this[EDIT_SAVES] ?: 0,
        abroad = this[ABROAD] == true,
        used = this[USED].orEmpty()
    )

    private fun MutablePreferences.writeProgress(progress: BadgeProgress) {
        this[SEARCH_DAYS] = progress.searchOpenDays.map { it.toString() }.toSet()
        this[THEME_COLORS] = progress.themeColorsUsed
        this[EDIT_SAVES] = progress.editSaves.coerceAtMost(EDITS_KEPT)
        this[ABROAD] = progress.abroad
        this[USED] = progress.used
    }

    private fun Map<String, List<LocalDate>>.encode(): Set<String> =
        map { (id, days) -> id + SEPARATOR + days.joinToString(DAY_SEPARATOR) }.toSet()

    private companion object {
        val EARNED = stringSetPreferencesKey("earned")
        val FRESH = stringSetPreferencesKey("fresh")
        val NOTICED = stringSetPreferencesKey("noticed")
        val SHOWN_HINTS = stringSetPreferencesKey("shown_hints")
        val LAST_HINT = longPreferencesKey("last_hint_ms")
        val PREVIOUS_HINT = longPreferencesKey("previous_hint_ms")
        val RETRO_DONE = booleanPreferencesKey("retro_done")
        val PAST_PENDING = booleanPreferencesKey("past_pending")
        val SEARCH_DAYS = stringSetPreferencesKey("search_open_days")
        val THEME_COLORS = stringSetPreferencesKey("theme_colors_used")
        val EDIT_SAVES = intPreferencesKey("edit_saves")
        val ABROAD = booleanPreferencesKey("abroad")
        val USED = stringSetPreferencesKey("used")
        const val SEPARATOR = "|"
        const val DAY_SEPARATOR = ","
        const val EDITS_KEPT = 10
    }
}
