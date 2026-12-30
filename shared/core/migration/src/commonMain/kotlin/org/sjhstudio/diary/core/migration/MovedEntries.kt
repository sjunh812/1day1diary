package org.sjhstudio.diary.core.migration

import okio.IOException
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LegacyEntryRow
import org.sjhstudio.diary.core.model.MigrationReport

/** 옛 일기 가운데 이 기기에서 이미 옮긴 것을 가림. 적어 둔 번호([moved])를 믿을 수 없으면 일기 DB와 대조 */
internal class MovedEntries(private val moved: MovedNumbers) {
    /**
     * [notes] 가운데 이 기기에서 이미 옮겨 [db]에 든 일기 번호
     * 같은 옛 기록의 백업을 합치면 번호와 작성 시각까지 같은 일기가 들어옴
     * 원본을 사본으로 뜬([copiedAt]) 뒤 고쳤거나 글과 사진이 모두 있어야 옮긴 일기. 아니면 이 기기에만 있는 글이나 사진이 빠짐
     */
    suspend fun here(db: DiaryDatabase, notes: List<LegacyNote>, copiedAt: Long?): Set<Int> {
        val rows = db.entryDao().legacyRows().associateBy { it.legacyId to it.legacyCreateDate }
        val photos = db.mediaDao().legacyPaths().toSet()
        val since = copiedAt ?: Long.MAX_VALUE
        return notes.filter { note ->
            val row = rows[note.id.toInt() to note.createDate] ?: return@filter false
            row.updatedAt > since || (row.plainText == note.contents.orEmpty() && photos.containsAll(PhotoPaths.fragments(note.picture)))
        }.mapTo(HashSet()) { it.id.toInt() }
    }

    /**
     * 일부만 옮긴 기기에서 이미 옮긴 번호. 적어 둔 번호가 [db]에 없으면 옮긴 뒤 삭제한 일기
     * 2.8.0까지는 번호를 적지 못했거나, 백업에서 합쳐 온 일기의 번호까지 적었을 수 있어 [here]로 가름
     */
    suspend fun inPartial(db: DiaryDatabase, notes: List<LegacyNote>, old: MigrationReport, copiedAt: Long?): Set<Int> {
        if (moved.reliable) return moved.read()
        val rows = db.entryDao().legacyRows()
        val inferred = moved.read() - rows.mapNotNullTo(HashSet()) { it.legacyId } + here(db, notes, copiedAt)
        // 합친 글을 나중에 고치면 지운 글 대신 한 편으로 셀 수 있어 지난 결과의 사진 수도 대조
        if (inferred.size == old.entriesMigrated) {
            val arrived = notes.filter { it.id.toInt() in inferred }
            val extra = old.photosFound + old.photosMissing - arrived.photos().size
            if (extra !in 0..overcounted(db, rows, arrived, old)) throw IOException("옮긴 사진 수가 지난 결과와 다름")
        }
        return inferred
    }

    /**
     * 2.8.0까지 지난 결과에 더 세었을 수 있는 사진 수
     * 못 찾은 사진이 0인 뒤에 합쳐 온 일기의 사진을 찾으면 찾은 수만 늘었음
     */
    private suspend fun overcounted(db: DiaryDatabase, rows: List<LegacyEntryRow>, arrived: List<LegacyNote>, old: MigrationReport): Int {
        if (old.photosMissing > 0) return 0
        val originals = arrived.mapTo(HashSet()) { it.id.toInt() to it.createDate }
        val own = rows.filter { (it.legacyId to it.legacyCreateDate) in originals }.mapTo(HashSet()) { it.id }
        return db.mediaDao().foundLegacyPhotoEntries().count { it !in own }
    }
}
