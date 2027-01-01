package org.sjhstudio.diary.core.migration

import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.fillLostPhoto
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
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
                // 번호가 비었으면 백업에서 합쳐 온 일기라 결과에 없음
                val counted = known[path]?.let { it.sha256 == null } == true && db.entryDao().get(row.entryId)?.legacyId != null
                bringBack(db, row, photo.media, counted)
            }
        bringWaiting(db)
        // 다 옮겼는데 찾는 사진에 없으면 일기에서 지운 사본. 일부만 옮긴 기기에서는 아직 못 옮긴 일기의 사본일 수 있어 둠
        val allMoved = state.step == MigrationStep.DONE
        // 찾았거나 깨진 것이 드러난 사본도 더 기다리지 않음. 적지 못하면 다음에 다시 봄
        val after = before.map { looked[it.path] ?: if (allMoved) it.copy(rejectedSha256 = null) else it }
        if (after != before) quietly { records.write(after) }
        return found
    }

    /**
     * 백업에서 온 대기 사진의 원본이 이 기기에 있으면 제자리에 옮겨 둠. 드라이브에 올리지 못한 사진이면 이것이 마지막 원본
     * 내용이 맞는지 보고 일기에 잇는 것은 사진 이어 받기가 함
     */
    private suspend fun bringWaiting(db: DiaryDatabase) {
        val waiting = db.mediaDao().pendingWithLegacyPath().mapNotNull { row -> row.fileName?.let { row.legacyPath?.to(it) } }
        for ((path, fileName) in waiting) quietly { importer.bringExact(path, fileName) }
    }

    private suspend fun bringBack(db: DiaryDatabase, row: MediaEntity, photo: Media, counted: Boolean): Boolean {
        val fileName = photo.fileName
        val sha256 = photo.sha256
        if (fileName == null || sha256 == null) return false
        val thumbnailsFailed = makeThumbnails(listOf(mediaDir / fileName))
        val filled =
            db.fillLostPhoto(
                row.copy(
                    status = MediaStatus.NORMAL.id,
                    fileName = fileName,
                    sha256 = sha256,
                    width = photo.width,
                    height = photo.height,
                    byteSize = photo.byteSize
                )
            )
        if (filled && counted) recordFound(thumbnailsFailed)
        return filled
    }

    /** 못 찾은 수를 찾은 수로 옮김. 합계를 늘리지 않음. 이 기기에서 못 찾은 사진([bringBack]의 `counted`)이 아니면 결과에 없어 세지 않음 */
    private fun recordFound(thumbnailsFailed: Int) {
        val report = store.readReport() ?: return
        val counted = minOf(1, report.photosMissing)
        store.writeReport(
            report.copy(
                photosFound = report.photosFound + counted,
                thumbnailsFailed = report.thumbnailsFailed + thumbnailsFailed,
                photosMissing = report.photosMissing - counted
            )
        )
    }

    private companion object {
        val INTERVAL = 24.hours
    }
}
