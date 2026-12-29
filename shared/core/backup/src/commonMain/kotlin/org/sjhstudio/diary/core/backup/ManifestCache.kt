package org.sjhstudio.diary.core.backup

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveNotFound
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly

/** 목록 파일을 한꺼번에 받는 수. 드라이브 요청 한도를 넘지 않게 묶음 */
private const val MAX_DOWNLOADS = 8

/** 드라이브의 모든 목록 파일. 기기와 폴더를 가리지 않음 */
internal val MANIFEST_FILES = DriveQuery(props = mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_MANIFEST))

/**
 * 받은 목록 파일을 기기(`workDir/manifests`)에 둠
 * 목록 파일은 한 번 올리면 바뀌지 않아 한 번 받은 것은 다시 받지 않음
 */
internal class ManifestCache(
    private val drive: DriveApi,
    private val fileSystem: FileSystem,
    workDir: Path,
    /** 받는 중인 파일을 두는 곳. 동시에 도는 백업과 복원 목록이 서로의 파일을 건드리지 않게 가름 */
    private val receiving: Path = workDir
) {
    /** 받은 목록 파일. 파일 번호가 같으면 내용도 같음 */
    private val seen = mutableMapOf<String, Manifest>()
    private val seenLock = Mutex()
    private val dir = workDir / "manifests"

    /** 백업 찾기와 복원 목록이 겹치면 뒤의 것은 앞에서 받은 파일을 씀 */
    private val reading = Mutex()

    /**
     * [files]를 모두 읽음. 읽지 못한 파일은 null
     * [files]에 없는 파일은 드라이브에서 정리된 백업이라 기기에서도 지움
     */
    suspend fun readAll(files: List<DriveFile>): List<Pair<DriveFile, Manifest?>> = reading.withLock {
        fileSystem.createDirectories(dir)
        val slots = Semaphore(MAX_DOWNLOADS)
        val read = coroutineScope { files.map { file -> async { file to slots.withPermit { manifestOf(file) } } }.awaitAll() }
        forgetExcept(files)
        read
    }

    /** 방금 올린 목록 파일은 받지 않고 기기 사본을 둠 */
    fun keep(file: DriveFile, manifest: Path) {
        val temp = receiving / "manifest-${file.id}.keep.tmp"
        fileSystem.createDirectories(dir)
        fileSystem.copy(manifest, temp)
        fileSystem.atomicMove(temp, dir / "${file.id}.json")
    }

    /** 기기에 둔 목록 파일. 드라이브에 묻지 않음 */
    fun kept(): List<Manifest> = fileSystem.listOrNull(dir).orEmpty().mapNotNull { fromDisk(it) }

    private suspend fun manifestOf(file: DriveFile): Manifest? {
        val known = seenLock.withLock { seen[file.id] }
        return known ?: read(file)?.also { manifest -> seenLock.withLock { seen[file.id] = manifest } }
    }

    /** 목록을 읽는 사이에 없어진 파일 하나가 다른 백업까지 가리지 않게 깨진 파일로 봄 */
    private suspend fun read(file: DriveFile): Manifest? {
        val kept = dir / "${file.id}.json"
        return fromDisk(kept) ?: downloaded(file, kept)
    }

    private suspend fun downloaded(file: DriveFile, kept: Path): Manifest? {
        val temp = receiving / "manifest-${file.id}.tmp"
        return try {
            drive.download(file.id, temp)
            // 깨진 파일은 두지 않고 다음에 다시 받아 봄
            ManifestCodec.decode(fileSystem.read(temp) { readUtf8() })?.also { quietly { fileSystem.atomicMove(temp, kept) } }
        } catch (_: DriveNotFound) {
            null
        } finally {
            // 받다가 끊겨도 받던 파일을 남기지 않음
            quietly { fileSystem.delete(temp, mustExist = false) }
        }
    }

    /** 기기에 둔 목록 파일이 깨졌으면 없는 셈 치고 다시 받음 */
    private fun fromDisk(path: Path): Manifest? = orElseOnFailure(null) {
        if (!fileSystem.exists(path)) return@orElseOnFailure null
        ManifestCodec.decode(fileSystem.read(path) { readUtf8() }) ?: run {
            fileSystem.delete(path, mustExist = false)
            null
        }
    }

    private suspend fun forgetExcept(manifests: List<DriveFile>) {
        val ids = manifests.mapTo(HashSet()) { it.id }
        seenLock.withLock { seen.keys.retainAll(ids) }
        fileSystem.listOrNull(dir).orEmpty().filter { it.name.removeSuffix(".json") !in ids }.forEach { old ->
            quietly { fileSystem.delete(old, mustExist = false) }
        }
    }
}
