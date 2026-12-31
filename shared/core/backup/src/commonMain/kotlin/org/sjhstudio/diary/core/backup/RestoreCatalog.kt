package org.sjhstudio.diary.core.backup

import kotlin.coroutines.CoroutineContext
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.listAll
import org.sjhstudio.diary.core.model.BackupEntry
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.DamageReason
import org.sjhstudio.diary.core.model.PLATFORM_LEGACY

/** 복원 목록의 한 줄과 받을 때 쓸 정보 */
data class RestoreCandidate(val entry: BackupEntry, val manifest: Manifest?, val snapshots: List<DriveFile>, val legacy: DriveFile? = null)

/**
 * 목록 파일을 모아 읽고 끝까지 된 백업인지 확인(contracts/backup-format.md)
 * 목록 파일이 없는 스냅샷은 목록에서 뺌
 */
class RestoreCatalog(
    private val drive: DriveApi,
    private val fileSystem: FileSystem,
    private val workDir: Path,
    /** 목록 파일 읽기와 풀기. 화면 스레드 밖 */
    private val io: CoroutineContext = Dispatchers.IO,
    private val legacy: suspend () -> List<DriveFile> = { emptyList() }
) {
    private val manifests = ManifestCache(drive, fileSystem, workDir)

    suspend fun list(): List<RestoreCandidate> = withContext(io) {
        // 세 목록과 백업마다 받는 목록 파일을 차례로 읽으면 백업 수만큼 늦어짐
        val (files, snapshots, oldBackups) =
            coroutineScope {
                val files = async { drive.listAll(MANIFEST_FILES) }
                val snapshots = async { drive.listAll(DriveQuery(props = mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_SNAPSHOT))) }
                val old = async { legacy() }
                Triple(files.await(), snapshots.await().groupBy { it.name }, old.await())
            }
        // 올리다 끊겨 다시 보내면 같은 백업의 목록 파일이 둘 생길 수 있음. 백업 하나는 한 줄로
        val backups =
            manifests.readAll(files).map { (file, manifest) ->
                candidate(file, manifest, snapshots[manifest?.snapshot?.fileName].orEmpty())
            }
                .sortedWith(compareBy({ it.entry.state != BackupEntryState.Ready }, { it.snapshots.firstOrNull()?.sha256 == null }))
                .distinctBy { it.entry.snapshotName }
                .sortedByDescending { it.entry.createdAt }
        backups + oldBackups.map(::legacyCandidate)
    }

    /** 기기에 둔 목록 파일만으로 만든 목록. 드라이브에 묻지 않아 바로 나옴 */
    suspend fun saved(): List<BackupEntry> = withContext(io) {
        manifests.kept()
            .filter { ManifestCodec.check(it) != ManifestCheck.BROKEN && ManifestCodec.check(it) != ManifestCheck.NEEDS_NEWER_APP }
            .map { entryOf(it, it.snapshot.fileName, it.createdAt, BackupEntryState.Ready) }
            .distinctBy { it.snapshotName }
            .sortedByDescending { it.createdAt }
    }

    private fun legacyCandidate(file: DriveFile) = RestoreCandidate(
        BackupEntry(
            snapshotName = LEGACY_PREFIX + file.id,
            deviceId = PLATFORM_LEGACY,
            deviceName = "",
            platform = PLATFORM_LEGACY,
            createdAt = Instant.fromEpochMilliseconds(file.createdAt),
            entryCount = 0,
            photoCount = 0,
            photosNotInBackup = 0,
            appVersion = "",
            state = BackupEntryState.Ready
        ),
        null,
        emptyList(),
        file
    )

    private fun candidate(file: DriveFile, manifest: Manifest?, copies: List<DriveFile>): RestoreCandidate {
        // 같은 이름의 사본 중 확인값이 다른 파일만 제외. 확인값이 없는 사본은 받은 뒤 검증
        val snapshots = copies.filter { it.sha256 == null || it.sha256 == manifest?.snapshot?.sha256 }
        val state =
            when {
                ManifestCodec.check(manifest) == ManifestCheck.BROKEN -> BackupEntryState.Damaged(DamageReason.MANIFEST)
                ManifestCodec.check(manifest) == ManifestCheck.NEEDS_NEWER_APP -> BackupEntryState.NeedsNewerApp
                copies.isEmpty() -> BackupEntryState.Damaged(DamageReason.SNAPSHOT_MISSING)
                snapshots.isEmpty() -> BackupEntryState.Damaged(DamageReason.SNAPSHOT_MISMATCH)
                else -> BackupEntryState.Ready
            }
        return RestoreCandidate(
            entryOf(manifest, manifest?.snapshot?.fileName ?: file.name, manifest?.createdAt?.takeIf { it > 0 } ?: file.createdAt, state),
            manifest,
            snapshots.sortedBy { it.sha256 == null }
        )
    }

    private fun entryOf(manifest: Manifest?, name: String, createdAt: Long, state: BackupEntryState): BackupEntry {
        val media = manifest?.media.orEmpty()
        return BackupEntry(
            snapshotName = name,
            deviceId = manifest?.device?.id.orEmpty(),
            deviceName = manifest?.device?.name.orEmpty(),
            platform = manifest?.app?.platform.orEmpty(),
            createdAt = Instant.fromEpochMilliseconds(createdAt),
            entryCount = manifest?.counts?.entries ?: 0,
            photoCount = media.count { it.inBackup },
            photosNotInBackup = media.count { it.onOriginal },
            appVersion = manifest?.app?.versionName.orEmpty(),
            state = state
        )
    }
}

private const val LEGACY_PREFIX = "legacy:"
