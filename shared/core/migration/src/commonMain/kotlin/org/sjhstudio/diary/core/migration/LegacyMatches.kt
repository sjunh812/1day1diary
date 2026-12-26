package org.sjhstudio.diary.core.migration

import org.sjhstudio.diary.core.database.EntryDao
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.LegacyEntryRow

fun EntryEntity.legacyRow() = LegacyEntryRow(id, date, time, legacyId, legacyCreateDate, plainText, updatedAt)

/** 양쪽에 옛 작성 시각이 있으면 초까지 비교. 한쪽이라도 없으면 분까지 비교 */
class LegacyMatches(local: List<LegacyEntryRow>) {
    private val originals = mutableMapOf<String, String>()
    private val byOriginal = mutableMapOf<String, MutableList<LegacyEntryRow>>()
    private val byMinute = mutableMapOf<Pair<String, String>, MutableList<LegacyEntryRow>>()

    init {
        local.forEach(::add)
    }

    fun add(row: LegacyEntryRow) {
        row.legacyCreateDate?.let { byOriginal.getOrPut(it) { mutableListOf() }.add(row) }
        byMinute.getOrPut(row.date to row.time) { mutableListOf() }.add(row)
    }

    private fun matches(entry: EntryEntity): Sequence<LegacyEntryRow> {
        val minute = byMinute[entry.date to entry.time].orEmpty().asSequence()
        val original = entry.legacyCreateDate ?: return minute
        return byOriginal[original].orEmpty().asSequence() + minute.filter {
            it.legacyCreateDate == null && (it.id !in originals || originals[it.id] == original)
        }
    }

    fun find(entry: EntryEntity): LegacyEntryRow? = matches(entry).firstOrNull { it.plainText == entry.plainText }

    /** 분까지 같아 한 편으로 합친 뒤에는 같은 분의 다른 일기와 구분 */
    fun match(entry: EntryEntity): LegacyEntryRow? {
        val row = find(entry) ?: return null
        if (row.legacyCreateDate == null) entry.legacyCreateDate?.let { originals[row.id] = it }
        return row
    }

    suspend fun saveOriginals(dao: EntryDao) {
        for ((id, original) in originals) dao.rememberOriginalTime(id, original)
    }

    fun sameTime(entry: EntryEntity): String? = matches(entry).firstOrNull()?.id
}
