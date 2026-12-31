package org.sjhstudio.diary.core.backup

import kotlin.time.Duration.Companion.days
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveNotFound
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.listAll

/**
 * 어느 백업도 가리키지 않는 드라이브 사진 정리(contracts/backup-format.md "보관과 정리")
 * 가리키지 않게 된 시각을 사진의 `diary.unrefSince`에 적고, 30일 뒤에도 그대로면 드라이브 휴지통에 넣음
 * 시각을 드라이브에 두어 어느 기기가 정리해도 이어짐
 */
internal class MediaJanitor(private val drive: DriveApi, private val cache: ManifestCache) {
    /**
     * [written]은 방금 올린 목록 파일. 드라이브 목록에 늦게 보여도 가리키는 사진에 넣음
     * [now]는 그 파일의 드라이브 생성 시각. 시계가 틀린 기기 때문에 다른 기기가 30일을 덜 기다리지 않게 함
     */
    suspend fun sweep(media: String, written: Manifest, now: Long) {
        // 깨진 사본은 백업이 따로 휴지통에 넣음
        val photos =
            drive.listAll(DriveQuery(parentId = media, props = mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_PHOTO)))
                .filterNot(RestoreNames::isDamaged)
        if (photos.isEmpty()) return
        val manifests = cache.readAll(drive.listAll(MANIFEST_FILES))
        // 백업에 없다고 적힌 사진도 넣음. 복원한 기기는 받을 사진을 해시로 드라이브 어디서든 찾음
        val referenced = written.media.mapTo(HashSet()) { it.sha256 }
        for ((_, manifest) in manifests) manifest?.media?.mapTo(referenced) { it.sha256 }
        val (pointed, loose) = photos.partition { it.hash in referenced }
        // 다시 가리키면 시각을 지움. 목록 파일을 다 읽지 못했어도 지우면 사진이 남기만 함
        pointed.filter { DriveLayout.KEY_UNREF_SINCE in it.props }.forEach { mark(it, null) }
        // 읽지 못하거나 모르는 꼴의 목록 파일이 가리킬 수 있어 적지도 휴지통에 넣지도 않음
        if (loose.isNotEmpty() && now > 0 && manifests.all { (file, list) -> list?.canIdentifyPhotos(file) == true }) {
            val unknownUntil = manifests.filter { (_, list) -> list?.hidesLostPhotos() == true }.maxOfOrNull { (file, _) -> file.createdAt }
            sweepLoose(loose.filter { unknownUntil == null || it.createdAt > unknownUntil }, now)
        }
    }

    private suspend fun sweepLoose(loose: List<DriveFile>, now: Long) {
        for (photo in loose) {
            val since = photo.props[DriveLayout.KEY_UNREF_SINCE]?.toLongOrNull()
            when {
                since == null -> mark(photo, now)
                now - since >= WAIT.inWholeMilliseconds -> skipIfGone { if (stillLoose(photo)) drive.trash(photo.id) }
            }
        }
    }

    /**
     * 2.8.1까지의 목록은 그 기기가 파일을 잃은 사진을 가리키지 않음. 드라이브의 사본이 마지막 하나일 수 있음
     * 그 목록보다 뒤에 오른 사진은 가리킬 수 없으니 정리해도 됨
     */
    private fun Manifest.hidesLostPhotos(): Boolean = counts.mediaMissing > 0 && counts.mediaLost == null

    /** 복원할 때 기본값으로 읽는 불완전한 목록은 사진 삭제의 근거로 쓰지 않음 */
    private fun Manifest.canIdentifyPhotos(file: DriveFile): Boolean = ManifestCodec.check(this) == ManifestCheck.OK &&
        snapshot.fileName.isNotBlank() && snapshot.sha256.isNotBlank() &&
        counts.mediaMissing in 0..counts.mediaRows && counts.mediaPending in 0..(counts.mediaRows - counts.mediaMissing) &&
        // 같은 사진을 여러 일기에서 쓸 수 있어 목록은 사진 행 수보다 짧을 수 있음
        media.size <= counts.mediaRows &&
        (media.isNotEmpty() || cache.explicitlyEmpty(file)) &&
        media.mapTo(HashSet()) { it.sha256 }.size == media.size &&
        media.all { RestoreNames.isPhoto("${it.sha256}.${it.ext}", it.sha256) }

    /** 목록을 읽은 사이 다른 기기의 백업이 다시 쓰며 시각을 지웠으면 남김 */
    private suspend fun stillLoose(photo: DriveFile): Boolean =
        drive.get(photo.id).props[DriveLayout.KEY_UNREF_SINCE] == photo.props[DriveLayout.KEY_UNREF_SINCE]

    private suspend fun mark(photo: DriveFile, since: Long?) = skipIfGone {
        drive.setProperties(photo.id, mapOf(DriveLayout.KEY_UNREF_SINCE to since?.toString()))
    }

    /** 다른 기기가 먼저 정리한 사진 하나로 나머지를 멈추지 않음 */
    private inline fun skipIfGone(block: () -> Unit) {
        try {
            block()
        } catch (_: DriveNotFound) {
            return
        }
    }

    private val DriveFile.hash get() = name.substringBefore('.')

    private companion object {
        /** 드라이브 휴지통에서 30일 더 복원할 수 있음 */
        val WAIT = 30.days
    }
}

/**
 * 목록 파일이 가리킬 사진의 시각을 목록 파일을 올리기 전에 지움
 * 그 사이 다른 기기의 정리가 시각만 보고 휴지통에 넣지 않게 함. 그새 없어진 파일은 빼고 돌려줌
 */
internal suspend fun DriveApi.reclaim(photos: List<DriveFile>): List<DriveFile> = photos.filter { photo ->
    try {
        if (DriveLayout.KEY_UNREF_SINCE in photo.props) setProperties(photo.id, mapOf(DriveLayout.KEY_UNREF_SINCE to null))
        true
    } catch (_: DriveNotFound) {
        false
    }
}
