package org.sjhstudio.diary.core.testing

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.drive.ChunkResult
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveErrorMapper
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveNotFound
import org.sjhstudio.diary.core.drive.DrivePage
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.DriveUnauthorized
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.drive.StorageQuota
import org.sjhstudio.diary.core.drive.UPLOAD_CHUNK
import org.sjhstudio.diary.core.drive.UploadSession
import org.sjhstudio.diary.core.model.BackupFailure

private const val FORBIDDEN = 403
private const val SERVICE_UNAVAILABLE = 503

/** 다음 드라이브 호출에 끼워 넣는 실패 */
enum class DriveFault { OFFLINE, UNAUTHORIZED, RATE_LIMIT, SERVER_ERROR, NO_SPACE }

/**
 * 메모리 드라이브(contracts/drive-gateway.md FakeDrive)
 * 실제 드라이브처럼 SHA-256·MD5를 계산하고 `appProperties` 질의와 쪽 넘김을 흉내 냄
 * 백업·복원이 여러 장을 동시에 주고받아 호출 하나씩 차례로 처리
 * [time]은 드라이브 시계(epoch 밀리초). 만든 차례를 더해 같은 시각에 만든 파일도 순서가 갈림
 */
class FakeDrive(private val fileSystem: FileSystem, limit: Long? = null, private val pageSize: Int = 1000, time: () -> Long = { 0L }) :
    FakeDriveStorage(limit, time),
    DriveApi {
    private class Session(val meta: NewFile, val size: Long, var bytes: ByteArray = ByteArray(0))

    private val lock = Mutex()
    private val sessions = HashMap<String, Session>()

    /** 이어 올리기 조각을 이만큼 받은 뒤 끊음 */
    var dropAfterChunks: Int? = null

    /**
     * 파일을 받을 때마다 부름
     * 백업 도중에 일어나는 일을 흉내 냄
     */
    var onUpload: (suspend (NewFile) -> Unit)? = null

    override suspend fun about(): StorageQuota = lock.withLock {
        gate()
        StorageQuota(limit, usage())
    }

    /**
     * 목록을 읽을 때마다 부름
     * 스냅샷을 뜬 뒤 드라이브를 읽는 사이에 일어나는 일을 흉내 냄
     */
    var onList: (suspend (DriveQuery) -> Unit)? = null

    override suspend fun list(query: DriveQuery, pageToken: String?): DrivePage {
        onList?.invoke(query)
        return lock.withLock {
            gate()
            val matched =
                files.values.filter { !it.trashed }.map { it.meta }.filter { file ->
                    (query.name == null || file.name == query.name) &&
                        (query.parentId == null || query.parentId in file.parents) &&
                        query.props.all { (key, value) -> file.props[key] == value }
                }
            val from = pageToken?.toInt() ?: 0
            val to = minOf(from + pageSize, matched.size)
            DrivePage(matched.subList(from, to), to.takeIf { it < matched.size }?.toString())
        }
    }

    override suspend fun createFolder(name: String, parentId: String?, props: Map<String, String>): DriveFile = lock.withLock {
        gate()
        store(NewFile(name, parentId, "folder", props), ByteArray(0))
    }

    override suspend fun uploadSmall(meta: NewFile, body: Path): DriveFile {
        lock.withLock { gate() }
        // 시험이 여기서 드라이브를 다시 부를 수 있어 잠금 밖에서
        onUpload?.invoke(meta)
        val bytes = fileSystem.read(body) { readByteArray() }
        return lock.withLock { store(meta, bytes) }
    }

    override suspend fun startResumable(meta: NewFile, size: Long): UploadSession = lock.withLock {
        gate()
        val uri = "session-${nextId++}"
        sessions[uri] = Session(meta, size)
        UploadSession(uri, size)
    }

    override suspend fun uploadChunk(session: UploadSession, from: Long, body: Path): ChunkResult = lock.withLock {
        gate()
        val state = sessions.getValue(session.uri)
        dropAfterChunks?.let {
            if (it <= 0) {
                dropAfterChunks = null
                throw DriveException(BackupFailure.OFFLINE)
            }
            dropAfterChunks = it - 1
        }
        val all = fileSystem.read(body) { readByteArray() }
        val end = minOf(from + UPLOAD_CHUNK, session.size).toInt()
        state.bytes = state.bytes.copyOf(from.toInt()) + all.copyOfRange(from.toInt(), end)
        if (end.toLong() < session.size) return@withLock ChunkResult.Progress(end.toLong())
        sessions.remove(session.uri)
        ChunkResult.Done(store(state.meta, state.bytes))
    }

    override suspend fun get(fileId: String): DriveFile = lock.withLock {
        gate()
        val file = files[fileId]?.takeUnless { it.trashed } ?: throw DriveNotFound()
        file.meta
    }

    override suspend fun download(fileId: String, to: Path): Long {
        val file =
            lock.withLock {
                gate()
                files[fileId]?.takeUnless { it.trashed } ?: throw DriveNotFound()
            }
        fileSystem.write(to) { write(file.bytes) }
        return file.bytes.size.toLong()
    }

    override suspend fun setProperties(fileId: String, props: Map<String, String?>): DriveFile = lock.withLock {
        gate()
        val file = files[fileId]?.takeUnless { it.trashed } ?: throw DriveNotFound()
        val merged = file.meta.props.toMutableMap()
        props.forEach { (key, value) -> if (value == null) merged.remove(key) else merged[key] = value }
        file.meta = file.meta.copy(props = merged)
        file.meta
    }

    override suspend fun trash(fileId: String) = lock.withLock {
        gate()
        (files[fileId] ?: throw DriveNotFound()).trashed = true
    }
}

/** 가짜 드라이브에 저장한 파일과 시험에서 지정한 실패 조건을 관리한다. */
abstract class FakeDriveStorage internal constructor(var limit: Long?, private val time: () -> Long) {
    protected class Stored(var meta: DriveFile, val bytes: ByteArray, var trashed: Boolean = false)

    protected val files = LinkedHashMap<String, Stored>()
    protected var nextId = 1
    private var clock = 1L

    /** 호출마다 앞에서 하나씩 꺼내 실패시킴 */
    val faults = ArrayDeque<DriveFault>()

    /** 이름이 맞는 파일은 드라이브가 다른 확인값을 돌려줌 */
    val corruptNames = HashSet<String>()

    /** 드라이브가 `sha256Checksum`을 주지 않는 경우 */
    var omitSha256 = false

    var calls = 0
        private set

    val visible: List<DriveFile> get() = files.values.filter { !it.trashed }.map { it.meta }
    val trashedNames: List<String> get() = files.values.filter { it.trashed }.map { it.meta.name }

    fun bytes(fileId: String): ByteArray = files.getValue(fileId).bytes

    fun usage(): Long = files.values.sumOf { it.bytes.size.toLong() }

    /** 사용자가 드라이브에서 지운 경우 */
    fun deleteByUser(fileId: String) {
        files.getValue(fileId).trashed = true
    }

    protected fun gate() {
        calls++
        val fault = faults.removeFirstOrNull() ?: return
        throw when (fault) {
            DriveFault.OFFLINE -> DriveException(BackupFailure.OFFLINE)
            DriveFault.UNAUTHORIZED -> DriveUnauthorized()
            DriveFault.RATE_LIMIT -> DriveErrorMapper.map(FORBIDDEN, "userRateLimitExceeded")
            DriveFault.SERVER_ERROR -> DriveErrorMapper.map(SERVICE_UNAVAILABLE, null)
            DriveFault.NO_SPACE -> DriveErrorMapper.map(FORBIDDEN, "storageQuotaExceeded")
        }
    }

    protected fun store(meta: NewFile, bytes: ByteArray): DriveFile {
        limit?.let { if (usage() + bytes.size > it) throw DriveErrorMapper.map(FORBIDDEN, "storageQuotaExceeded") }
        val id = "file-${nextId++}"
        val content = bytes.toByteString()
        val corrupt = meta.name in corruptNames
        val file =
            DriveFile(
                id = id,
                name = meta.name,
                size = bytes.size.toLong(),
                parents = listOfNotNull(meta.parentId),
                sha256 = if (omitSha256) {
                    null
                } else if (corrupt) {
                    "0".repeat(64)
                } else {
                    content.sha256().hex()
                },
                md5 = if (corrupt) "0".repeat(32) else content.md5().hex(),
                props = meta.props,
                createdAt = time() + clock++
            )
        files[id] = Stored(file, bytes)
        return file
    }
}
