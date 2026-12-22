package org.sjhstudio.diary.core.migration

import androidx.room3.withWriteTransaction
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.model.MigrationStep

/**
 * 찾을 수 없는 사진 중 원래 경로를 아는 것을 하루 한 번 다시 찾음
 * 있으면 이전과 같은 방법으로 옮기고 `normal`로 바꿈
 */
internal class MissingPhotoRecheck(
    private val store: MigrationStateStore,
    private val importer: MediaImporter,
    private val clock: Clock,
    private val mediaDir: Path,
    private val makeThumbnails: suspend (List<Path>) -> Int
) {
    /** 찾은 장 수. 이전이 끝나지 않았거나 하루가 안 지났으면 null */
    suspend fun run(db: DiaryDatabase): Int? {
        val state = store.readState()
        val now = clock.now()
        val settled = state.step == MigrationStep.DONE || state.step == MigrationStep.PARTIAL
        val due = state.photoRecheckAt?.let { now - it >= INTERVAL } ?: true
        if (!settled || !due) return null
        store.writeState(state.copy(photoRecheckAt = now, updatedAt = now))
        // 한 장씩 끝냄. 도중에 앱이 꺼져도 앞서 찾은 사진은 남음
        return db.mediaDao().missingWithLegacyPath().count { bringBack(db, it) }
    }

    private suspend fun bringBack(db: DiaryDatabase, row: MediaEntity): Boolean {
        val photo = row.legacyPath?.let { importer.importOne(row.entryId, row.sortOrder, it).media }
        val fileName = photo?.fileName
        val sha256 = photo?.sha256
        if (photo == null || fileName == null || sha256 == null) return false
        makeThumbnails(listOf(mediaDir / fileName))
        val filled =
            db.withWriteTransaction {
                val rows = db.mediaDao().found(row.id, fileName, sha256, photo.width, photo.height, photo.byteSize)
                // 수정 중인 일기의 저장본에도 넣어 저장할 때 빠지지 않게
                if (rows > 0 && db.draftDao().get(row.entryId)?.entryChanged == false) {
                    db.draftDao().appendMedia(DraftMediaEntity(row.entryId, fileName, sha256, photo.width, photo.height, photo.byteSize, 0))
                }
                rows > 0
            }
        if (filled) recordFound()
        return filled
    }

    private fun recordFound() {
        val report = store.readReport() ?: return
        store.writeReport(
            report.copy(
                photosFound = report.photosFound + 1,
                photosMissing = (report.photosMissing - 1).coerceAtLeast(0)
            )
        )
    }

    private companion object {
        val INTERVAL = 24.hours
    }
}
