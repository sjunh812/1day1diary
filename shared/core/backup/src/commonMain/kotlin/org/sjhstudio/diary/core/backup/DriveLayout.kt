package org.sjhstudio.diary.core.backup

import kotlin.time.Instant
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.database.BackupMediaEntity
import org.sjhstudio.diary.core.database.BackupPhotoQueries
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.drive.listAll
import org.sjhstudio.diary.core.model.BackupFailure

/**
 * 드라이브의 백업 폴더 셋
 * [created]면 이번에 없던 폴더를 새로 만들었음
 */
data class DriveFolders(val root: String, val snapshots: String, val media: String, val created: Boolean = false)

/**
 * 폴더를 이름이 아니라 `appProperties`로 찾음(contracts/backup-format.md)
 * 사용자가 이름을 바꿔도 이어짐
 */
class DriveLayout(private val drive: DriveApi, private val fileSystem: FileSystem) {
    suspend fun ensure(workDir: Path, readme: String): DriveFolders {
        var created = false
        val root =
            find(KIND_ROOT, null)
                ?: drive.createFolder(ROOT_NAME, null, mapOf(KEY_KIND to KIND_ROOT)).also {
                    created = true
                    uploadReadme(it.id, workDir, readme)
                }
        suspend fun inside(kind: String, name: String) =
            find(kind, root.id) ?: drive.createFolder(name, root.id, mapOf(KEY_KIND to kind)).also { created = true }
        val snapshots = inside(KIND_SNAPSHOTS, "snapshots")
        val media = inside(KIND_MEDIA, "media")
        return DriveFolders(root.id, snapshots.id, media.id, created)
    }

    /** 같은 종류가 여럿이면 가장 먼저 만든 것을 씀 */
    private suspend fun find(kind: String, parent: String?): DriveFile? =
        drive.listAll(DriveQuery(parentId = parent, props = mapOf(KEY_KIND to kind))).minByOrNull { it.createdAt }

    private suspend fun uploadReadme(root: String, workDir: Path, text: String) {
        fileSystem.createDirectories(workDir)
        val path = workDir / "README.txt"
        fileSystem.write(path) { writeUtf8(text) }
        try {
            drive.uploadSmall(NewFile("README.txt", root, "text/plain"), path)
        } catch (error: DriveException) {
            // 안내 파일도 못 넣을 만큼 찼으면 넘어감. 얼마나 부족한지는 백업이 셈
            if (error.kind != BackupFailure.NO_SPACE) throw error
        }
        fileSystem.delete(path)
    }

    companion object {
        const val ROOT_NAME = "1일 1일기 백업"
        const val KEY_KIND = "diary.kind"
        const val KEY_DEVICE = "diary.device"
        const val KEY_FORMAT = "diary.format"

        /** 어느 백업도 가리키지 않게 된 드라이브 시각(epoch 밀리초). 사진에만 적음 */
        const val KEY_UNREF_SINCE = "diary.unrefSince"
        const val KIND_ROOT = "root"
        const val KIND_SNAPSHOTS = "snapshots"
        const val KIND_MEDIA = "media"
        const val KIND_SNAPSHOT = "snapshot"
        const val KIND_MANIFEST = "manifest"
        const val KIND_PHOTO = "photo"
    }
}

/**
 * `<기기 현지 시각>_<기기 이름, 공백은 ->_<기기 ID 앞 4자>`
 * 드라이브에서 사람이 보고 고를 수 있는 이름
 * 이 이름이 파일 이름도 되니 기기 이름이 백업을 막지 못하게 줄임
 * 이모지처럼 두 글자로 쓰는 문자는 SQLite 드라이버가 경로로 넘기면서 바이트가 달라져 파일을 열지 못함
 * 긴 이름은 파일 시스템의 이름 한도에 걸림
 * 기기 이름 원문은 목록 파일에 그대로 적음
 */
fun snapshotBaseName(localTime: String, deviceName: String, deviceId: String): String {
    val device =
        deviceName.filterNot { it.isSurrogate() || it.isISOControl() }.trim().replace(Regex("""[\s/\\:]+"""), "-")
            .take(MAX_DEVICE_CHARS).ifEmpty { "device" }
    return "${localTime}_${device}_${deviceId.take(DEVICE_ID_PREFIX_LENGTH)}"
}

/** 한글 한 글자가 3바이트라 시각과 확장자를 더해도 255바이트 안에 듦 */
private const val MAX_DEVICE_CHARS = 40

private const val DEVICE_ID_PREFIX_LENGTH = 4

/** 드라이브 목록에서 본 사진을 [accountKey]에 백업된 사진으로 적음 */
internal suspend fun BackupPhotoQueries.confirmListed(accountKey: String, photos: Collection<DriveFile>, now: Instant) = confirm(
    photos.map { BackupMediaEntity(accountKey, it.name.substringBefore('.'), it.id, it.size ?: 0, now.toEpochMilliseconds()) }
)
