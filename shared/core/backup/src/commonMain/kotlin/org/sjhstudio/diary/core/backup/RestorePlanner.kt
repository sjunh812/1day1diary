package org.sjhstudio.diary.core.backup

import androidx.room3.withWriteTransaction
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.openZip
import okio.use
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.LocalPhotoRow
import org.sjhstudio.diary.core.database.hasReadableDate
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveNotFound
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.listAll
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.RestorePreview
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.isIntact

private typealias PhotoCopy = suspend (sha256: String, name: String, target: Path, needed: Long) -> Boolean

/**
 * 받은 스냅샷이 목록 파일과 맞지 않음
 * 기기의 기록은 그대로
 */
class RestoreMismatch : Exception("backup does not match its manifest")

/** 더 새 앱이 만든 묶음 파일 */
class RestoreNeedsUpdate : Exception("backup needs a newer app")

/** 고른 파일을 끝까지 읽지 못함 */
class RestoreUnreadable : Exception("picked file could not be read")

/**
 * 복원 파일에 적힌 이름은 남이 만든 값일 수 있음
 * 경로에 붙이기 전에 여기서 확인
 */
internal object RestoreNames {
    private val PHOTO = Regex("[0-9a-f]{64}\\.[A-Za-z0-9]{1,16}")

    /**
     * 사진 파일 이름은 `<내용 SHA-256>.<확장자>`
     * 다른 사진의 이름이면 그 사진을 덮으니 해시도 맞아야 함
     */
    fun isPhoto(name: String, sha256: String?): Boolean = PHOTO.matches(name) && (sha256 == null || name.substringBefore('.') == sha256)

    /**
     * 드라이브 확인값이 이름(내용 확인값)과 다른 사진 사본
     * 올린 뒤 확인값이 달라 지우기 전에 끊기면 남음
     * 이름만 믿으면 백업됐다고 보고 복원에서 깨진 사진을 받음
     */
    fun isDamaged(file: DriveFile): Boolean = file.sha256 != null && file.sha256 != file.name.substringBefore('.')

    /**
     * 스냅샷 이름에는 기기 이름이 들어가 글자를 좁힐 수 없음
     * 폴더를 넘나들지만 못하게 함
     */
    fun isSingleName(name: String): Boolean = name.isNotEmpty() && name != "." && name != ".." && name.none { it in "/\\\u0000" }
}

/** 목록을 읽은 뒤 사라지거나 손상된 사본은 건너뜀. 최종 확인은 호출하는 쪽에서 함 */
private suspend fun DriveApi.downloadCopy(copies: List<DriveFile>, target: Path, sha256: String, fileSystem: FileSystem) {
    for ((index, file) in copies.withIndex()) {
        try {
            download(file.id, target)
        } catch (e: DriveNotFound) {
            if (index == copies.lastIndex) throw e
            continue
        }
        if (index == copies.lastIndex || fileSystem.hashes(target).sha256 == sha256) return
    }
}

/**
 * 받아서 확인까지 끝난 백업
 * 사용자가 확인하면 이 계획대로 합침
 */
data class PreparedRestore(
    val manifest: Manifest,
    val plan: MergePlan,
    val preview: RestorePreview,
    val snapshot: Path,
    /**
     * 파일에서 복원할 때의 묶음 파일
     * 사진을 여기서 꺼냄
     */
    val bundle: Path? = null,
    /** 다른 기기가 만든 백업이면 기준값 없는 일기를 둘 다 남김(contracts/merge-rules.md 경우 6) */
    val fromOtherDevice: Boolean = false
)

/** 스냅샷 받기 → 확인값·일기 수 확인 → 쓰기 없이 합치기를 돌려 숫자를 냄(contracts/merge-rules.md) */
class RestorePlanner(
    private val drive: DriveApi,
    private val applier: MergeApplier,
    private val freeSpace: FreeSpace,
    private val fileSystem: FileSystem,
    private val workDir: Path,
    private val thisDevice: (suspend () -> String)? = null
) {
    /** [incoming]에 받아서 확인 */
    suspend fun prepare(candidate: RestoreCandidate, incoming: Path = workDir / INCOMING): PreparedRestore {
        val manifest = readable(candidate.manifest)
        if (candidate.snapshots.isEmpty()) throw RestoreMismatch()
        if (!RestoreNames.isSingleName(manifest.snapshot.fileName)) throw RestoreMismatch()
        fileSystem.createDirectories(incoming)
        // 다른 기기가 지은 이름에는 SQLite가 열지 못하는 글자가 있을 수 있어 받을 때는 이름을 정해 둠
        val path = incoming / BundleExporter.SNAPSHOT
        val received = if (isPacked(manifest)) incoming / PACKED else path
        // 백업을 권할지 보려고 막 받아 둔 같은 스냅샷이면 다시 받지 않음
        // 확인값이 같아야만 쓰고, 합치기 계획은 지금 기기의 일기로 새로 짬
        if (!fileSystem.isIntact(received, manifest.snapshot.sha256)) {
            drive.downloadCopy(candidate.snapshots, received, manifest.snapshot.sha256, fileSystem)
            verify(received, manifest.snapshot.sha256)
        }
        return opened(manifest, received, path)
    }

    /** 받지 않을 백업이면 받은 파일도 남기지 않음 */
    private suspend fun opened(manifest: Manifest, received: Path, path: Path): PreparedRestore = try {
        if (received != path) unpack(received, path)
        checked(manifest, path)
    } catch (e: RestoreMismatch) {
        fileSystem.delete(received, mustExist = false)
        throw e
    }

    /**
     * 형식 3은 줄인 파일을 받아 확인값을 본 뒤 풂. 형식 2는 받은 파일을 그대로 엶
     * 모르는 방식은 [readable]이 먼저 막음
     */
    private fun isPacked(manifest: Manifest): Boolean = manifest.snapshot.encoding == ManifestSnapshot.GZIP

    /** 확인값이 다르면 받은 파일을 지우고 멈춤 */
    private fun verify(path: Path, sha256: String) {
        if (fileSystem.hashes(path).sha256 == sha256) return
        fileSystem.delete(path, mustExist = false)
        throw RestoreMismatch()
    }

    /**
     * 확인값은 맞는데 풀리지 않으면 깨진 백업으로 봄
     * 쓰다 난 오류는 그대로 올려 부르는 쪽이 공간 부족을 가림
     */
    private fun unpack(packed: Path, to: Path) {
        try {
            fileSystem.gunzip(packed, to)
        } catch (_: CorruptPack) {
            throw RestoreMismatch()
        }
    }

    /** 묶음 파일의 `manifest.json`을 먼저 읽고 스냅샷을 꺼내 드라이브와 같은 확인을 거침 */
    suspend fun prepareBundle(zip: Path): PreparedRestore {
        val archive = fileSystem.openZip(zip)
        val root = "/".toPath()
        val text = archive.read(root / BundleExporter.MANIFEST) { readUtf8() }
        val manifest = readable(ManifestCodec.decode(text))
        // 묶음 파일은 스냅샷을 그대로 담음
        if (manifest.snapshot.encoding != null) throw RestoreMismatch()
        val incoming = workDir / INCOMING
        fileSystem.createDirectories(incoming)
        val path = incoming / BundleExporter.SNAPSHOT
        fileSystem.delete(path, mustExist = false)
        archive.source(root / BundleExporter.SNAPSHOT).use { source -> fileSystem.write(path) { writeAll(source) } }
        verify(path, manifest.snapshot.sha256)
        return checked(manifest, path).copy(bundle = zip)
    }

    /**
     * 목록 화면이 막아도 이름으로 바로 들어올 수 있어 여기서도 확인
     * 더 새 앱이 만든 스냅샷은 열지 않음
     */
    private fun readable(manifest: Manifest?): Manifest = when (ManifestCodec.check(manifest)) {
        ManifestCheck.OK -> requireNotNull(manifest)
        ManifestCheck.NEEDS_NEWER_APP -> throw RestoreNeedsUpdate()
        ManifestCheck.BROKEN -> throw RestoreMismatch()
    }

    /** 확인값을 본 뒤 연 스냅샷의 일기 수와 줄을 확인 */
    private suspend fun checked(manifest: Manifest, path: Path): PreparedRestore {
        val entries = SnapshotReader.read(path)
        val namesOk = entries.all { entry -> entry.media.all { row -> row.fileName?.let { RestoreNames.isPhoto(it, row.sha256) } ?: true } }
        // 날짜나 시각을 읽을 수 없는 줄이 있으면 통째로 받지 않음. 넣고 나면 목록을 읽지 못함
        val datesOk = entries.all { it.entry.hasReadableDate() }
        if (!namesOk || !datesOk || entries.count { it.entry.deletedAt == null } != manifest.counts.entries) {
            fileSystem.delete(path, mustExist = false)
            throw RestoreMismatch()
        }
        val fromOtherDevice = thisDevice?.let { manifest.device.id != it() } ?: false
        val plan = applier.plan(entries, fromOtherDevice)
        val needed = neededPhotos(plan, manifest)
        val preview =
            RestorePreview(
                entriesAdded = plan.count(MergeAction.ADD),
                entriesUpdated = plan.count(MergeAction.REPLACE),
                entriesKeptBoth = plan.count(MergeAction.KEEP_BOTH),
                entriesUnchanged = plan.count(MergeAction.KEEP),
                entriesToTrash = plan.toTrash(),
                photosToDownload = needed.size,
                bytesToDownload = needed.sumOf { it.byteSize },
                photosNotInBackup = manifest.media.count { it.onOriginal },
                settingsChange = true,
                deviceBytesFree = freeSpace.bytes(),
                entriesHere = plan.local.values.count { it.entry.deletedAt == null }
            )
        return PreparedRestore(manifest, plan, preview, path, fromOtherDevice = fromOtherDevice)
    }

    private fun neededPhotos(plan: MergePlan, manifest: Manifest): List<ManifestMedia> {
        val local = plan.local.values.flatMap { it.media }
        val included = manifest.media.filter { it.inBackup }.mapTo(HashSet()) { it.sha256 }
        val here = local.asSequence().filter { it.sha256 in included && it.status == MediaStatus.NORMAL.id }
            .distinctBy { it.fileName }.filter(applier::available).mapNotNull { it.sha256 }.toSet()
        // 일기가 그대로여도 전에 못 받은 사진은 이번 백업에서 채움
        // 찾을 수 없는 사진도 확인값이 있으면 다시 받음
        val waiting = local.filter { it.fileName != null }.mapNotNullTo(HashSet()) { it.sha256 }
        val incoming = plan.items.flatMap { (item, action) -> if (action == MergeAction.KEEP) plan.lostHere(item) else item.media }
            .mapNotNullTo(HashSet()) { it.sha256 }
        return manifest.media.filter { it.inBackup && it.sha256 !in here && (it.sha256 in incoming || it.sha256 in waiting) }
    }

    private companion object {
        const val INCOMING = "incoming"
        const val PACKED = "snapshot.db.gz"
    }
}

/** 휴대폰에 사진을 쓸 공간이 없음. 끊겨도 받은 사진은 그대로 */
class NoRoomForPhotos : Exception("no room for photos")

/**
 * 사진 받기 한 번의 숫자
 * 중간에 멈춰도 그때까지의 값이 남음
 * [notThere]는 백업에 없어 다시 시도해도 받을 수 없는 장수
 * 고치지 못한 손상 사진은 원래 파일 그대로라 이 셋에 세지 않고 [unrepaired]로 따로 집계
 */
data class PhotoTally(var fetched: Int = 0, var broken: Int = 0, var notThere: Int = 0) {
    private val arrived = HashSet<String>()
    private val missing = HashSet<String>()

    internal fun broken(photo: LocalPhotoRow) {
        broken++
        photo.fileName?.let(missing::add)
    }

    /** 마지막 조회에 실패하면 대기 중이었던 사진에서 실제로 처리가 끝난 파일만 뺌 */
    internal fun remaining(before: List<LocalPhotoRow>) = before.filterNot { it.fileName in arrived || it.fileName in missing }

    internal fun fetched(photo: LocalPhotoRow) {
        fetched++
        photo.fileName?.let(arrived::add)
    }

    /** [repairs] 가운데 새 파일로 바꾸지 못한 장수 */
    fun unrepaired(repairs: List<LocalPhotoRow>): Int = repairs.count { it.fileName !in arrived }
}

/**
 * 드라이브에서 찾아본 대기 사진과 고칠 사진
 * 드라이브에 없는 대기 사진은 받을 길이 없어 [notThere]로 따로 집계
 */
class DrivePhotos(val files: Map<String, List<DriveFile>>, val reachable: Int, val notThere: Int)

/**
 * 합친 뒤 대기 중인 사진과 손상된 사진([MergeApplier.damaged])을 받음
 * 끊겨도 다음에 대기 줄만 다시 받음. 손상 사진은 같은 백업을 다시 합칠 때 다시 고침
 */
class PhotoFetcher(
    private val db: DiaryDatabase,
    private val drive: DriveApi,
    private val fileSystem: FileSystem,
    private val mediaDir: Path,
    private val workDir: Path,
    private val thumbnails: ThumbnailRepository,
    private val freeSpace: FreeSpace = FreeSpace { Long.MAX_VALUE },
    // 사진 받기 작업자의 디스패처
    // 시험은 비워 두어 부르는 쪽 가상 시간에서 돎
    private val io: CoroutineContext = Dispatchers.IO
) {
    /** 파일을 옮긴 뒤 DB에 반영하기 전에 끊긴 사진을 마무리. 그사이 드라이브에서 사라졌어도 기기의 사진은 보임 */
    suspend fun finishArrived() {
        for (photo in db.backupDao().pendingFiles()) {
            val target = mediaDir / (photo.fileName ?: continue)
            if (fileSystem.isIntact(target, photo.sha256)) finishPhoto(photo, target)
        }
    }

    /** 대기 사진과 [repairs]가 드라이브에 있는지 찾아봄 */
    suspend fun look(repairs: List<LocalPhotoRow> = emptyList()): DrivePhotos {
        val pending = db.backupDao().pendingFiles()
        if (pending.isEmpty() && repairs.isEmpty()) return DrivePhotos(emptyMap(), 0, 0)
        val onDrive =
            drive.listAll(DriveQuery(props = mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_PHOTO)))
                .filterNot(RestoreNames::isDamaged)
                .groupBy { it.name.substringBefore('.') }
        val waiting = pending.count { it.sha256 in onDrive }
        return DrivePhotos(onDrive, waiting + repairs.count { it.sha256 in onDrive }, pending.size - waiting)
    }

    /** [look]에서 찾은 사진을 받고, 받은 수와 깨져서 쓸 수 없던 수를 [tally]에 적음 */
    suspend fun fetch(
        found: DrivePhotos,
        tally: PhotoTally,
        repairs: List<LocalPhotoRow>,
        onProgress: (done: Int, total: Int) -> Unit
    ): PhotoTally {
        // 드라이브에 없는 사진은 진행과 이어 받기의 숫자에 넣지 않음
        tally.notThere += found.notThere
        if (found.reachable == 0) return tally
        val wanted = wanted(repairs).filter { it.row.sha256 in found.files }
        return settle(tally, onProgress, wanted, PARALLEL_DOWNLOADS) { sha256, _, target, needed ->
            checkRoom(needed)
            val copies = found.files.getValue(sha256)
            drive.downloadCopy(copies.sortedBy { it.sha256 == null }, target, sha256, fileSystem)
            true
        }
    }

    /**
     * 묶음 파일에서 꺼냄
     * 맞지 않는 사진만 찾을 수 없는 사진이 되고 나머지는 합침
     * 대기 사진이 이 파일에서 왔는지 모르면 [certain]을 끔. 맞지 않는 사진도 그대로 기다림
     */
    suspend fun fetchFrom(
        zip: Path,
        tally: PhotoTally = PhotoTally(),
        repairs: List<LocalPhotoRow> = emptyList(),
        certain: Boolean = true,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): PhotoTally {
        val archive = fileSystem.openZip(zip)
        val media = "/".toPath() / BundleExporter.MEDIA
        // 예전 묶음은 같은 사진을 확장자 하나로만 담음. 목록에 있는 사진만 다른 이름으로도 복원
        val aliases by lazy {
            val included = listedPhotos(archive)
            archive.listOrNull(media).orEmpty()
                .filter { RestoreNames.isPhoto(it.name, null) && it.name.substringBefore('.') in included }
                .associateBy { it.name.substringBefore('.') }
        }
        return settle(tally, onProgress, wanted(repairs, certain)) { sha256, name, target, needed ->
            val photo =
                try {
                    val entry = (media / name).takeIf { archive.exists(it) } ?: aliases[sha256] ?: return@settle false
                    archive.source(entry)
                } catch (_: IOException) {
                    // 이 항목의 머리가 깨짐
                    // 다른 사진까지 멈추지 않음
                    throw BrokenPhoto()
                }
            photo.use { source ->
                // 묶음에서 빠진 사진 때문에 다른 사진까지 공간 부족으로 멈추지 않게 함
                checkRoom(needed)
                fileSystem.write(target) { writeAll(source) }
            }
            true
        }
    }

    /** 묶음 파일에 든 사진의 확인값 */
    fun photosIn(zip: Path): Set<String> = listedPhotos(fileSystem.openZip(zip))

    /**
     * 받을 사진
     * 같은 이름이 두 줄이면 같은 `.part`를 함께 쓰게 되니 파일 이름으로 묶음
     * 대기 줄이 있는 파일은 대기로 다룸
     */
    private suspend fun wanted(repairs: List<LocalPhotoRow>, certain: Boolean = true): List<Wanted> =
        (db.backupDao().pendingFiles().map { Wanted(it, keep = !certain) } + repairs.map { Wanted(it, keep = true) })
            .distinctBy { it.row.fileName ?: it.row.sha256 }

    private suspend fun settle(
        tally: PhotoTally,
        onProgress: (done: Int, total: Int) -> Unit,
        waiting: List<Wanted>,
        parallel: Int = 1,
        copy: PhotoCopy
    ): PhotoTally {
        fileSystem.createDirectories(workDir)
        fileSystem.createDirectories(mediaDir)
        // 작업마다 자기 칸에 결과를 먼저 둠. 다른 사진에서 끊겨도 DB에 반영한 결과를 빠뜨리지 않음
        val results = arrayOfNulls<Settled>(waiting.size)
        val progress = Channel<Unit>(Channel.UNLIMITED)
        val gate = Semaphore(parallel)
        try {
            coroutineScope {
                // 개별 요청이 취소되면 진행 신호를 기다리는 쪽도 함께 종료
                launch {
                    repeat(waiting.size) { index ->
                        progress.receive()
                        onProgress(index + 1, waiting.size)
                    }
                }
                waiting.mapIndexed { index, photo ->
                    async(io) {
                        results[index] = gate.withPermit { settleOne(photo, copy) }
                        progress.send(Unit)
                    }
                }.awaitAll()
            }
        } finally {
            // 모든 작업이 끝난 뒤 한 곳에서 집계
            results.forEachIndexed { index, settled ->
                when (settled) {
                    Settled.FETCHED -> tally.fetched(waiting[index].row)
                    Settled.BROKEN -> tally.broken(waiting[index].row)
                    Settled.STILL_WAITING -> tally.notThere++
                    Settled.KEPT, null -> Unit
                }
            }
        }
        return tally
    }

    private suspend fun settleOne(photo: Wanted, copy: PhotoCopy): Settled {
        val row = photo.row
        // 백업에 없는 사진은 대기로 두어 "원래 기기에 있는 사진"으로 보이게 함
        val name = row.fileName ?: return Settled.STILL_WAITING
        // 전에 받아 둔 줄일 수 있어 여기서도 확인
        // 이 이름으로는 파일을 쓰지 않음
        val settled = if (RestoreNames.isPhoto(name, row.sha256)) receivePhoto(row, name, copy) else Settled.BROKEN
        return when {
            // 줄과 파일이 그대로라 받지 못한 사진으로 세지 않음
            photo.keep && settled != Settled.FETCHED -> Settled.KEPT

            else -> {
                if (settled == Settled.BROKEN) db.backupDao().settlePending(row.sha256, name, MediaStatus.MISSING.id)
                settled
            }
        }
    }

    private suspend fun receivePhoto(photo: LocalPhotoRow, name: String, copy: PhotoCopy): Settled {
        val target = mediaDir / name
        val partial = workDir / "$name.part"
        val needed = (photo.byteSize ?: 0) + ROOM_MARGIN
        return try {
            when {
                // 파일을 옮긴 뒤 DB에 반영하기 전에 끊겼다면 내용이 맞을 때만 이어서 마무리
                fileSystem.isIntact(target, photo.sha256) -> finishPhoto(photo, target)

                !copy(photo.sha256, name, partial, needed) -> Settled.STILL_WAITING

                fileSystem.hashes(partial).sha256 != photo.sha256 -> Settled.BROKEN

                else -> {
                    fileSystem.atomicMove(partial, target)
                    finishPhoto(photo, target)
                }
            }
        } catch (_: BrokenPhoto) {
            Settled.BROKEN
        } catch (error: DriveException) {
            // 이 사진만의 일이면 대기로 두고 다음 장으로
            // 어차피 다 실패할 일이면 여기서 멈춤
            if (error.stopsAllPhotos) throw error
            Settled.STILL_WAITING
        } catch (error: IOException) {
            // 쓰다가 공간이 참
            // 파일이 깨졌다고 말하지 않게 까닭을 바꿔 알림
            checkRoom(needed)
            throw error
        } finally {
            fileSystem.delete(partial, mustExist = false)
        }
    }

    // 파일을 옮겼으면 다른 사진에서 연결이 끊겨도 이 사진의 DB 반영까지 마침
    private suspend fun finishPhoto(photo: LocalPhotoRow, target: Path): Settled = withContext(NonCancellable) {
        // 같은 이름의 손상 파일에서 만든 썸네일은 새 파일에서 다시 만듦
        thumbnails.discard(target)
        db.withWriteTransaction {
            db.draftDao().adoptArriving(photo.sha256, target.name, MediaStatus.PENDING.id)
            db.backupDao().settlePending(photo.sha256, target.name, MediaStatus.NORMAL.id)
        }
        Settled.FETCHED
    }

    private fun checkRoom(needed: Long) {
        if (freeSpace.bytes() < needed) throw NoRoomForPhotos()
    }

    /** 잠깐 끊겼거나 로그인이 풀리면 다음 장도 똑같이 실패 */
    private val DriveException.stopsAllPhotos: Boolean
        get() = retryable || kind == BackupFailure.AUTH || kind == BackupFailure.OFFLINE

    /** 받을 사진 하나. [keep]이면 받지 못해도 줄을 그대로 둠 */
    private class Wanted(val row: LocalPhotoRow, val keep: Boolean)

    /** [KEPT]는 받지 못했지만 줄과 파일을 그대로 둠 */
    private enum class Settled { FETCHED, BROKEN, STILL_WAITING, KEPT }

    private class BrokenPhoto : Exception("photo entry is damaged")

    private companion object {
        /**
         * 드라이브에서 동시에 받는 사진 수
         * 사진 한 장은 작아서 기다리는 시간이 대부분
         */
        const val PARALLEL_DOWNLOADS = 6

        /** 사진을 쓰고 남겨 둘 공간 */
        const val ROOM_MARGIN = 1024L * 1024
    }
}

/** 묶음의 목록에 적힌, 묶음에 든 사진 */
private fun listedPhotos(archive: FileSystem): Set<String> {
    val manifest = "/".toPath() / BundleExporter.MANIFEST
    if (!archive.exists(manifest)) return emptySet()
    return ManifestCodec.decode(archive.read(manifest) { readUtf8() })?.media.orEmpty()
        .filter { it.inBackup }.mapTo(HashSet()) { it.sha256 }
}
