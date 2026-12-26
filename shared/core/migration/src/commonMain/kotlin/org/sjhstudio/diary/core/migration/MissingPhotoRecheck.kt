package org.sjhstudio.diary.core.migration

import androidx.room3.withWriteTransaction
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DraftMediaEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.passed
import org.sjhstudio.diary.core.model.quietly

/**
 * 찾을 수 없는 사진 중 원래 경로를 아는 것을 하루 한 번 다시 찾음. 원본이 없으면 옮겨 둔 사본을 봄
 * 있으면 이전과 같은 방법으로 옮기고 `normal`로 바꿈
 */
internal class MissingPhotoRecheck(
    private val store: MigrationStateStore,
    private val importer: MediaImporter,
    private val records: PhotoRecordFile,
    private val clock: Clock,
    private val mediaDir: Path,
    private val makeThumbnails: suspend (List<Path>) -> Int
) {
    /** 찾은 장 수. 이전이 끝나지 않았거나 하루가 안 지났으면 null */
    suspend fun run(db: DiaryDatabase): Int? {
        val state = store.readState()
        val now = clock.now()
        val settled = state.step == MigrationStep.DONE || state.step == MigrationStep.PARTIAL
        if (!settled || !state.photoRecheckAt.passed(INTERVAL, now)) return null
        store.writeState(state.copy(photoRecheckAt = now, updatedAt = now))
        val before = runCatching { records.read() }.getOrDefault(emptyList())
        val known = before.associateBy { it.path }
        val looked = HashMap<String, PhotoRecord>()
        // 한 장씩 끝냄. 도중에 앱이 꺼져도 앞서 찾은 사진은 남음
        val found =
            db.mediaDao().missingWithLegacyPath().count { row ->
                val path = row.legacyPath ?: return@count false
                val photo = importer.importOne(row.entryId, row.sortOrder, path, known[path]?.copySha256)
                looked[path] = photo.record
                bringBack(db, row, photo.media)
            }
        // 다 옮겼는데 찾는 사진에 없으면 일기에서 지운 사본. 일부만 옮긴 기기에서는 아직 못 옮긴 일기의 사본일 수 있어 둠
        val allMoved = state.step == MigrationStep.DONE
        // 찾았거나 깨진 것이 드러난 사본도 더 기다리지 않음. 적지 못하면 다음에 다시 봄
        val after = before.map { looked[it.path] ?: if (allMoved) it.copy(rejectedSha256 = null) else it }
        if (after != before) quietly { records.write(after) }
        return found
    }

    private suspend fun bringBack(db: DiaryDatabase, row: MediaEntity, photo: Media): Boolean {
        val fileName = photo.fileName
        val sha256 = photo.sha256
        if (fileName == null || sha256 == null) return false
        val thumbnailsFailed = makeThumbnails(listOf(mediaDir / fileName))
        val filled =
            db.withWriteTransaction {
                val rows = db.mediaDao().found(row.id, fileName, sha256, photo.width, photo.height, photo.byteSize)
                // 수정 중인 일기의 저장본에도 넣어 저장할 때 빠지지 않게
                if (rows > 0 && db.draftDao().get(row.entryId)?.entryChanged == false) {
                    db.draftDao().appendMedia(DraftMediaEntity(row.entryId, fileName, sha256, photo.width, photo.height, photo.byteSize, 0))
                }
                rows > 0
            }
        if (filled) recordFound(thumbnailsFailed)
        return filled
    }

    private fun recordFound(thumbnailsFailed: Int) {
        val report = store.readReport() ?: return
        store.writeReport(
            report.copy(
                photosFound = report.photosFound + 1,
                thumbnailsFailed = report.thumbnailsFailed + thumbnailsFailed,
                photosMissing = (report.photosMissing - 1).coerceAtLeast(0)
            )
        )
    }

    private companion object {
        val INTERVAL = 24.hours
    }
}
