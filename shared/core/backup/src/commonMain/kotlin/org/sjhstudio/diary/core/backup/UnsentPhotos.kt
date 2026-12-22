package org.sjhstudio.diary.core.backup

import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.datastore.BackupPrefs
import org.sjhstudio.diary.core.model.BackupFailure

/**
 * 아직 올리지 못한 사진을 드라이브의 남은 공간에 대어 본 결과. 제한이 없거나 공간을 모르면([room]이 null) 모두 들어감
 * 한 장이라도 들어가면 다음 백업이 올리고, 하나도 안 들어가면 공간 부족
 */
internal class UnsentPhotos(private val photos: List<LocalPhotoRow>, room: Long?) {
    /** 앞(최근 일기)에서부터 들어가는 만큼 */
    val fitting: List<LocalPhotoRow> =
        if (room == null) {
            photos
        } else {
            var left: Long = room
            photos.filter { photo ->
                val size = photo.byteSize ?: 0L
                (size <= left).also { if (it) left -= size }
            }
        }

    val count: Int get() = photos.size

    /** 들어가는 사진과 함께 남은, 들어가지 않는 사진 */
    val withoutRoom: Int get() = if (fitting.isEmpty()) 0 else photos.size - fitting.size

    /** 하나도 안 들어갈 때 사진을 모두 올리는 데 필요한 양 */
    val bytesShort: Long get() = if (fitting.isEmpty()) photos.sumOf { it.byteSize ?: 0 } else 0
}

/** 백업 화면이 보이는 남은 사진 */
internal class PhotosLeft(
    val left: Int,
    val unusable: Int,
    val heldForWifi: Boolean,
    /** [left] 가운데 다음 백업에도 들어가지 않는 사진 */
    val withoutRoom: Int,
    val bytesShort: Long
)

/**
 * 지금 남은 사진([notBackedUp])을 마지막 백업의 판단에 대어 봄
 * 그때의 장수를 쓰면 그 뒤 사진을 삭제하거나 넣었을 때 안내가 어긋남
 */
internal fun BackupPrefs.photosLeft(notBackedUp: List<LocalPhotoRow>): PhotosLeft {
    val (unusable, sendable) = notBackedUp.partition { it.sha256 in unusablePhotos }
    // 공간을 적기 전 버전이 공간 부족으로 끝냈으면 더 들어가지 않는 것으로 봄
    val room = photoRoom ?: 0L.takeIf { lastFailure == BackupFailure.NO_SPACE && failingSince == null }
    val unsent = UnsentPhotos(sendable, room)
    return PhotosLeft(
        left = unsent.count,
        unusable = unusable.size,
        heldForWifi = photosHeldForWifi() && unsent.fitting.isNotEmpty(),
        withoutRoom = unsent.withoutRoom,
        bytesShort = unsent.bytesShort
    )
}
