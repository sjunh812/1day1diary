package org.sjhstudio.diary.core.drive

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.utils.io.CancellationException
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private val json = Json { ignoreUnknownKeys = true }

internal suspend fun chunkResult(response: HttpResponse): ChunkResult = when (response.status) {
    HttpStatusCode.OK, HttpStatusCode.Created -> ChunkResult.Done(json.parseToJsonElement(response.bodyAsText()).jsonObject.asFile())

    HttpStatusCode.PermanentRedirect -> ChunkResult.Progress(
        response.headers[HttpHeaders.Range]?.substringAfterLast('-')?.toLongOrNull()?.plus(1) ?: 0
    )

    HttpStatusCode.NotFound, HttpStatusCode.Gone -> ChunkResult.Expired

    else -> throw failure(response)
}

internal suspend fun checkDriveResponse(response: HttpResponse) {
    if (!response.status.isSuccess()) throw failure(response)
}

internal suspend fun parseDriveResponse(response: HttpResponse): JsonObject {
    checkDriveResponse(response)
    return json.parseToJsonElement(response.bodyAsText()).jsonObject
}

private suspend fun failure(response: HttpResponse): DriveException {
    // 본문을 못 읽어도 상태 코드로 가름. 취소는 그대로 올림
    val body =
        try {
            response.bodyAsBytes().decodeToString()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    return DriveErrorMapper.map(response.status.value, body?.let(::errorReason))
}

private fun errorReason(body: String): String? = runCatching {
    json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("errors")?.jsonArray?.firstOrNull()
        ?.jsonObject?.get("reason")?.jsonPrimitive?.contentOrNull
}.getOrNull()

internal fun HttpRequestBuilder.bearer(token: String) = header(HttpHeaders.Authorization, "Bearer $token")

internal fun NewFile.toJson(): String = buildJsonObject {
    put("name", name)
    put("mimeType", mimeType)
    parentId?.let { parent -> putJsonArray("parents") { add(JsonPrimitive(parent)) } }
    if (props.isNotEmpty()) putJsonObject("appProperties") { props.forEach { (key, value) -> put(key, value) } }
}.toString()

private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

// 드라이브는 휴지통의 파일도 돌려주고 수정함. 목록처럼 없는 파일로 봄
internal fun JsonObject.asLiveFile(): DriveFile {
    if (text("trashed") == "true") throw DriveNotFound()
    return asFile()
}

internal fun JsonObject.asFile() = DriveFile(
    id = getValue("id").jsonPrimitive.content,
    name = text("name").orEmpty(),
    size = text("size")?.toLongOrNull(),
    parents = this["parents"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
    sha256 = text("sha256Checksum"),
    md5 = text("md5Checksum"),
    props = this["appProperties"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content }.orEmpty(),
    createdAt = text("createdTime")?.let { Instant.parse(it).toEpochMilliseconds() } ?: 0
)
