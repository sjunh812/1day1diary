package org.sjhstudio.diary.core.drive

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.encodeURLParameter
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.platform.DriveAuthorizer

/**
 * 드라이브 REST v3를 공통 코드에서 직접 호출
 * 본문은 파일에서 스트리밍으로 주고받음
 */
class KtorDriveApi(
    private val client: HttpClient,
    authorizer: DriveAuthorizer,
    private val fileSystem: FileSystem,
    backoff: suspend (attempt: Int) -> Unit = ::driveBackoff
) : DriveApi {
    private val call = DriveRequest(authorizer, backoff)

    override suspend fun about(): StorageQuota = call { token ->
        val quota = parseDriveResponse(client.get("$API/about?fields=storageQuota") { bearer(token) }).getValue("storageQuota").jsonObject
        StorageQuota(
            limit = quota["limit"]?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
            usage =
                quota["usage"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0
        )
    }

    override suspend fun list(query: DriveQuery, pageToken: String?): DrivePage = call { token ->
        val page = pageToken?.let { "&pageToken=${it.encodeURLParameter()}" }.orEmpty()
        val fields = "nextPageToken,files($FIELDS)".encodeURLParameter()
        val url = "$API/files?pageSize=1000&spaces=drive&fields=$fields&q=${query.toQ().encodeURLParameter()}$page"
        val body = parseDriveResponse(client.get(url) { bearer(token) })
        DrivePage(body["files"]?.jsonArray.orEmpty().map { it.jsonObject.asFile() }, body["nextPageToken"]?.jsonPrimitive?.contentOrNull)
    }

    override suspend fun createFolder(name: String, parentId: String?, props: Map<String, String>): DriveFile = call { token ->
        val meta = NewFile(name, parentId, FOLDER_MIME, props)
        parseDriveResponse(
            client.post("$API/files?fields=${FIELDS.encodeURLParameter()}") {
                bearer(token)
                setBody(TextContent(meta.toJson(), ContentType.Application.Json))
            }
        ).asFile()
    }

    override suspend fun uploadSmall(meta: NewFile, body: Path): DriveFile {
        val boundary = "diary-backup-boundary"
        val head =
            buildString {
                append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${meta.toJson()}\r\n")
                append("--$boundary\r\nContent-Type: ${meta.mimeType}\r\n\r\n")
            }.encodeToByteArray()
        val tail = "\r\n--$boundary--".encodeToByteArray()
        // 파일 읽기 실패는 재시도할 일이 아니라 크기는 재시도 밖에서 읽음
        val size = onDevice { fileSystem.metadata(body).size } ?: throw DriveLocalFileFailure()
        val contentType = ContentType("multipart", "related").withParameter("boundary", boundary)
        return call { token ->
            parseDriveResponse(
                sendingFile(contentType, head.size + size + tail.size, {
                    writeFully(head)
                    writeFile(fileSystem, body, 0, size)
                    writeFully(tail)
                }) { content ->
                    client.post("$UPLOAD/files?uploadType=multipart&fields=${FIELDS.encodeURLParameter()}") {
                        bearer(token)
                        setBody(content)
                    }
                }
            ).asFile()
        }
    }

    override suspend fun startResumable(meta: NewFile, size: Long): UploadSession = call { token ->
        val response =
            client.post("$UPLOAD/files?uploadType=resumable&fields=${FIELDS.encodeURLParameter()}") {
                bearer(token)
                header("X-Upload-Content-Type", meta.mimeType)
                header("X-Upload-Content-Length", size.toString())
                setBody(TextContent(meta.toJson(), ContentType.Application.Json))
            }
        checkDriveResponse(response)
        UploadSession(response.headers[HttpHeaders.Location] ?: throw DriveException(BackupFailure.DRIVE_ERROR, retryable = true), size)
    }

    override suspend fun uploadChunk(session: UploadSession, from: Long, body: Path): ChunkResult = call { token ->
        val end = minOf(from + UPLOAD_CHUNK, session.size)
        val length = end - from
        val response =
            sendingFile(ContentType.Application.OctetStream, length, { writeFile(fileSystem, body, from, length) }) { content ->
                client.put(session.uri) {
                    bearer(token)
                    header(HttpHeaders.ContentRange, "bytes $from-${end - 1}/${session.size}")
                    setBody(content)
                }
            }
        chunkResult(response)
    }

    override suspend fun get(fileId: String): DriveFile = call { token ->
        parseDriveResponse(
            client.get("$API/files/${fileId.encodeURLParameter()}?fields=${LIVE_FIELDS.encodeURLParameter()}") {
                bearer(token)
            }
        )
            .asLiveFile()
    }

    override suspend fun download(fileId: String, to: Path): Long = call { token ->
        var total = 0L
        client.prepareGet("$API/files/${fileId.encodeURLParameter()}?alt=media") { bearer(token) }.execute { response ->
            checkDriveResponse(response)
            val channel = response.bodyAsChannel()
            val sink = onDevice { fileSystem.sink(to) }
            sink.buffer().use { out ->
                val buffer = ByteArray(TRANSFER_BUFFER)
                while (true) {
                    val read = channel.readAvailable(buffer)
                    if (read < 0) break
                    onDevice { out.write(buffer, 0, read) }
                    total += read
                }
                onDevice { out.flush() }
            }
        }
        total
    }

    // 드라이브는 PATCH로 보낸 키만 바꾸고 값이 null인 키는 지움(guides/properties)
    override suspend fun setProperties(fileId: String, props: Map<String, String?>): DriveFile = call { token ->
        val body = buildJsonObject { putJsonObject("appProperties") { props.forEach { (key, value) -> put(key, value) } } }
        parseDriveResponse(
            client.patch("$API/files/${fileId.encodeURLParameter()}?fields=${LIVE_FIELDS.encodeURLParameter()}") {
                bearer(token)
                setBody(TextContent(body.toString(), ContentType.Application.Json))
            }
        ).asLiveFile()
    }

    override suspend fun trash(fileId: String) {
        call { token ->
            checkDriveResponse(
                client.patch("$API/files/${fileId.encodeURLParameter()}?fields=id") {
                    bearer(token)
                    setBody(TextContent("""{"trashed":true}""", ContentType.Application.Json))
                }
            )
        }
    }

    companion object {
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
        private const val FIELDS = "id,name,size,parents,sha256Checksum,md5Checksum,appProperties,createdTime"
        private const val LIVE_FIELDS = "$FIELDS,trashed"
    }
}
