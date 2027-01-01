package org.sjhstudio.diary.core.migration

import org.sjhstudio.diary.core.database.Arrival
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LegacyEntryRow
import org.sjhstudio.diary.core.database.turnOf
import org.sjhstudio.diary.core.model.MigrationReport

/** 작성 시각은 초 단위까지 기기 안에서 유일해, 글까지 같으면 번호가 달라도 같은 일기 */
internal fun List<LegacyEntryRow>.written(): Set<Pair<String?, String>> =
    filter { it.legacyCreateDate != null }.mapTo(HashSet()) { it.legacyCreateDate to it.plainText }

internal fun LegacyNote.isIn(written: Set<Pair<String?, String>>): Boolean = (createDate to contents.orEmpty()) in written

private fun List<LegacyNote>.numbers(): Set<Int> = mapTo(HashSet()) { it.id.toInt() }

/** 옛 일기 한 편이 지금 일기 DB에 어떻게 있는지 */
private enum class Trace {
    /** 번호와 작성 시각, 글, 사진이 원본과 같음 */
    SAME,

    /** 원본을 사본으로 뜬 뒤 고침. 원본의 사진은 다 있음 */
    EDITED,

    /** 원본을 사본으로 뜬 뒤 고쳤고, 원본의 사진이 다 있지는 않음 */
    LACKING,

    /** 고치지 않았는데 글이나 사진이 원본과 다름 */
    DIFFERENT,

    /** 같은 글이 다른 번호로 있음. 이 기기에만 있는 사진을 그 일기에 합치게 다시 읽음 */
    ELSEWHERE,

    ABSENT
}

/** 이 기기에서 이미 옮긴 옛 일기를 가림. 적어 둔 번호([moved])를 그대로 믿을 수 없으면 일기 DB와 대조 */
internal class MovedEntries(private val moved: MovedNumbers, private val aliases: PhotoAliases) {
    /** 원본과 글과 사진이 같은 일기만. 번호를 적은 기록이 없을 때 씀 */
    suspend fun same(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> = traces(db, notes, copiedAt).having(Trace.SAME)

    /** 옮긴 일기. 확인하지 못한 번호는 지금 일기 DB에 있는 것만 */
    suspend fun arrived(db: DiaryDatabase, notes: List<LegacyNote>, list: MovedList): List<LegacyNote> {
        val kept = list.settled - list.confirmed
        val here = list.settled - traces(db, notes.filter { it.id.toInt() in kept }, copiedAt = null).having(Trace.ABSENT)
        return notes.filter { it.id.toInt() in here }
    }

    private suspend fun traces(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Map<Int, Trace> {
        if (notes.isEmpty()) return emptyMap()
        val rows = db.entryDao().legacyRows()
        val numbered = rows.associateBy { it.legacyId to it.legacyCreateDate }
        val written = rows.written()
        val photos = db.mediaDao().legacyPaths().groupBy({ it.entryId }, { it.path })
        val since = copiedAt ?: Long.MAX_VALUE
        return notes.associate { note ->
            val row = numbered[note.id.toInt() to note.createDate]
            val own = row?.let { photos[it.id] }.orEmpty()
            val hasPhotos = row != null && PhotoPaths.fragments(note.picture).all { it in own || mergedInto(db, row.id, it) }
            note.id.toInt() to when {
                row == null -> if (note.isIn(written)) Trace.ELSEWHERE else Trace.ABSENT
                hasPhotos && row.plainText == note.contents.orEmpty() -> Trace.SAME
                row.updatedAt <= since -> Trace.DIFFERENT
                else -> if (hasPhotos) Trace.EDITED else Trace.LACKING
            }
        }
    }

    /** 내용이 같아 한 장으로 합친 사진이 지금도 그 일기에 있는지 */
    private suspend fun mergedInto(db: DiaryDatabase, entryId: String, path: String): Boolean =
        aliases.hashOf(entryId, path)?.let { hash -> db.mediaDao().forEntry(entryId).any { it.sha256 == hash } } == true

    private fun Map<Int, Trace>.having(vararg wanted: Trace): Set<Int> = filterValues { it in wanted }.keys

    /**
     * 확인하지 못한 번호를 일기 DB와 대조. 글이 같거나 사용자가 고친 일기만 옮긴 일기
     * 글이 다르면 원본을 한 편 더 넣음. 없거나 사진이 모자라면 지운 것인지 못 옮긴 것인지 몰라 그대로 둠
     * 온전하지 않은 사본([whole]이 아님)의 글과는 견주지 않음
     */
    private fun MovedList.compared(traces: Map<Int, Trace>, whole: Boolean): MovedList {
        if (!whole) return this
        val open = traces.filterKeys { it in doubtful }
        return with(open.having(Trace.SAME, Trace.EDITED), whole = true).copy(again = open.having(Trace.DIFFERENT, Trace.ELSEWHERE))
    }

    /** 2.8.1이 넣다 꺼져 확정하지 못한 번호는 일기 DB에 있는 것만 더함 */
    private fun MovedList.withUnsettled(traces: Map<Int, Trace>, whole: Boolean): MovedList {
        val unsettled = moved.unsettled() - confirmed - doubtful
        return with(traces.having(Trace.SAME, Trace.EDITED) intersect unsettled, whole)
    }

    /** 미룬 이전에서 앞선 시도가 넣은 번호. 2.8.0까지는 넣지 못한 일기의 번호도 적었을 수 있어 일기 DB에 있는 것만 믿음 */
    suspend fun inDeferred(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?, whole: Boolean): MovedList {
        val recorded = moved.read(db.turnOf(Arrival.MIGRATION))
        val traces = traces(db, notes, copiedAt)
        return when {
            recorded.checked -> MovedList(recorded.numbers, recorded.doubtful).compared(traces, whole)
            recorded.complete -> MovedList(emptySet(), recorded.numbers).compared(traces, whole)
            else -> MovedList(emptySet(), recorded.doubtful).with(traces.having(Trace.SAME, Trace.EDITED) intersect recorded.numbers, whole)
        }.withUnsettled(traces, whole)
    }

    /** 일부만 옮긴 기기에서 다시 옮기지 않을 번호 */
    suspend fun inPartial(db: DiaryDatabase, notes: List<LegacyNote>, old: MigrationReport?, copiedAt: Long?, whole: Boolean): MovedList {
        val recorded = moved.read(db.turnOf(Arrival.MIGRATION))
        val traces = traces(db, notes, copiedAt)
        return when {
            recorded.checked -> MovedList(recorded.numbers, recorded.doubtful)

            // 번호가 지난 결과보다 적으면 빠진 번호가 있음
            recorded.complete && recorded.numbers.size >= (old?.entriesMigrated ?: 0) -> MovedList(emptySet(), recorded.numbers)

            else -> MovedList(emptySet(), guessed(db, notes, recorded.numbers, traces, old) + recorded.doubtful)
        }.compared(traces, whole).withUnsettled(traces, whole)
    }

    /**
     * 번호를 적지 못했거나, 넣지 못한 일기와 합쳐 온 일기의 번호([numbers])까지 적었을 수 있는 기기에서 대조할 번호
     * 편수로는 어느 번호를 볼지만 고르고, 옮겼는지는 [compared]가 일기마다 정함
     * 어느 편수도 지난 결과와 맞지 않으면 글이 같은 일기만 건너뜀. 고치거나 지운 일기가 한 번 더 들어올 수는 있어도 잃지는 않음
     */
    private suspend fun guessed(
        db: DiaryDatabase,
        notes: List<LegacyNote>,
        numbers: Set<Int>,
        traces: Map<Int, Trace>,
        old: MigrationReport?
    ): Set<Int> {
        val taken = db.entryDao().legacyRows().mapNotNullTo(HashSet()) { it.legacyId }
        val counted = traces.having(Trace.SAME, Trace.EDITED, Trace.LACKING) + (numbers - taken)
        val migrated = old?.entriesMigrated ?: 0
        // 이 버전이 이미 일기를 더한 기기면 번호 파일을 잃은 것이라, 편수가 맞아도 우연
        val fromOlderVersion = db.turnOf(Arrival.MIGRATION) == 0

        fun explains(moved: Set<Int>): Boolean = old != null && fromOlderVersion && moved.size == migrated &&
            notes.filter { it.id.toInt() in moved }.photos().size == old.photosFound + old.photosMissing

        val likely = when {
            numbers.isNotEmpty() && explains(numbers) -> numbers

            explains(counted) -> counted

            // 지난 결과보다 적게 남았으면 지운 일기가 있음. 번호를 몰라 없는 일기는 모두 확인하지 못함
            counted.size < migrated -> counted + traces.having(Trace.ABSENT)

            else -> traces.having(Trace.SAME)
        }
        // 글이 달라 다시 넣을 일기와 이번에 읽지 못한 일기의 번호도, 넣기 전에 끊기면 잃지 않게 함께 적음
        return likely + numbers.filter { traces[it] in setOf(null, Trace.DIFFERENT, Trace.ELSEWHERE) }
    }
}
