package org.sjhstudio.diary.core.migration

import okio.IOException
import org.sjhstudio.diary.core.database.Arrival
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LegacyEntryRow
import org.sjhstudio.diary.core.database.turnOf
import org.sjhstudio.diary.core.model.MigrationReport

/** 작성 시각은 초 단위까지 기기 안에서 유일해, 글까지 같으면 번호가 달라도 같은 일기 */
internal fun List<LegacyEntryRow>.written(): Set<Pair<String?, String>> =
    filter { it.legacyCreateDate != null }.mapTo(HashSet()) { it.legacyCreateDate to it.plainText }

internal fun LegacyNote.isIn(written: Set<Pair<String?, String>>): Boolean = (createDate to contents.orEmpty()) in written

/** 이 기기에서 이미 옮긴 옛 일기를 가림. 적어 둔 번호([moved])를 믿을 수 없으면 일기 DB와 대조 */
internal class MovedEntries(private val moved: MovedNumbers) {
    /**
     * [notes] 가운데 이 기기에서 이미 옮겨 [db]에 든 일기 번호
     * 같은 옛 기록의 백업을 합치면 번호와 작성 시각까지 같은 일기가 들어와, 사진이 모두 있고 글이 같거나 앱에서 고친 것만 셈
     */
    suspend fun here(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> =
        compare(db, notes, copiedAt).let { it.same + it.edited }

    /** 원본과 글과 사진이 같은 일기만. 번호를 적은 기록이 없을 때 씀 */
    suspend fun same(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> = compare(db, notes, copiedAt).same

    private suspend fun compare(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Compared {
        val rows = db.entryDao().legacyRows().associateBy { it.legacyId to it.legacyCreateDate }
        val photos = db.mediaDao().legacyPaths().groupBy({ it.entryId }, { it.path })
        val since = copiedAt ?: Long.MAX_VALUE
        val result = Compared()
        for (note in notes) {
            val row = rows[note.id.toInt() to note.createDate] ?: continue
            val hasPhotos = photos[row.id].orEmpty().containsAll(PhotoPaths.fragments(note.picture))
            when {
                hasPhotos && row.plainText == note.contents.orEmpty() -> result.same += note.id.toInt()
                row.updatedAt > since -> (if (hasPhotos) result.edited else result.lacking) += note.id.toInt()
            }
        }
        return result
    }

    /**
     * [same]은 원본과 글과 사진이 같은 일기
     * [edited]와 [lacking]은 원본을 사본으로 뜬 뒤 고친 일기. 옮긴 뒤 고쳤거나, 백업에서 합쳐 온 뒤 고침. [lacking]은 원본의 사진이 다 있지는 않음
     */
    private class Compared {
        val same = HashSet<Int>()
        val edited = HashSet<Int>()
        val lacking = HashSet<Int>()
    }

    /** 이 버전이 적은 번호. 앞선 시도가 넣고 확정하지 못한 번호는 [here]인 것만 더함 */
    private suspend fun recorded(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> {
        val known = moved.read(db.turnOf(Arrival.MIGRATION))
        val unsettled = moved.unsettled() - known
        return if (unsettled.isEmpty()) known else known + (unsettled intersect here(db, notes, copiedAt))
    }

    /** 미룬 이전에서 앞선 시도가 넣은 번호. 2.8.0까지는 넣지 못한 일기의 번호도 적었을 수 있어 [here]인 것만 믿음 */
    suspend fun inDeferred(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> =
        if (moved.reliable) recorded(db, notes, copiedAt) else moved.read(db.turnOf(Arrival.MIGRATION)) intersect here(db, notes, copiedAt)

    /** 일부만 옮긴 기기에서 다시 옮기지 않을 번호. 번호가 잘렸으면 던짐. 계속하면 지운 일기가 되살아남 */
    suspend fun inPartial(db: DiaryDatabase, notes: List<LegacyNote>, old: MigrationReport, copiedAt: Long?): Set<Int> {
        if (!moved.reliable) return inOlderPartial(db, notes, old, copiedAt)
        val known = recorded(db, notes, copiedAt)
        if (!moved.complete && known.size < old.entriesMigrated) throw IOException("옮긴 일기 번호가 지난 결과보다 적음")
        return known
    }

    /**
     * 2.8.0까지는 번호를 적지 못했거나, 넣지 못한 일기와 합쳐 온 일기의 번호까지 적었을 수 있음
     * 지난 결과와 딱 맞을 때만 믿고, 아니면 내용이 같은 일기만 건너뜀. 고치거나 지운 일기가 한 번 더 들어올 수는 있어도 잃지는 않음
     */
    private suspend fun inOlderPartial(db: DiaryDatabase, notes: List<LegacyNote>, old: MigrationReport, copiedAt: Long?): Set<Int> {
        val rows = db.entryDao().legacyRows()
        val recorded = moved.read(db.turnOf(Arrival.MIGRATION))

        fun explains(numbers: Set<Int>): Boolean = numbers.size == old.entriesMigrated &&
            notes.filter { it.id.toInt() in numbers }.photos().size == old.photosFound + old.photosMissing

        if (recorded.isNotEmpty() && explains(recorded)) return recorded - copiedElsewhere(notes, rows)
        val compared = compare(db, notes, copiedAt)
        val counted = compared.same + compared.edited + compared.lacking + (recorded - rows.mapNotNullTo(HashSet()) { it.legacyId })
        if (counted.size < old.entriesMigrated) throw IOException("옮긴 일기 번호가 지난 결과보다 적음")
        return if (explains(counted)) counted - copiedElsewhere(notes, rows) else compared.same
    }

    /** 지운 뒤 같은 글이 다른 번호로 합쳐 온 일기. 이 기기에만 있는 사진을 그 일기에 합치게 다시 읽음 */
    private fun copiedElsewhere(notes: List<LegacyNote>, rows: List<LegacyEntryRow>): Set<Int> {
        val own = rows.mapTo(HashSet()) { it.legacyId to it.legacyCreateDate }
        val written = rows.written()
        return notes.filter { (it.id.toInt() to it.createDate) !in own && it.isIn(written) }.mapTo(HashSet()) { it.id.toInt() }
    }
}
