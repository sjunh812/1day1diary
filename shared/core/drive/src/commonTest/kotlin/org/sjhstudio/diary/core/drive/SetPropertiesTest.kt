package org.sjhstudio.diary.core.drive

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.testing.FakeDriveAuthorizer

/** 드라이브는 PATCH에 적은 `appProperties` 키만 바꾸고 null인 키는 지움(guides/properties) */
class SetPropertiesTest {
    // 드라이브처럼 `fields`에 적은 칸만 돌려줌
    private fun fileJson(fields: List<String>, trashed: Boolean): String {
        val trash = if ("trashed" in fields) ""","trashed":$trashed""" else ""
        return """{"id":"f1","name":"a.jpg","size":"10","parents":["p"],"appProperties":{"diary.kind":"photo"}$trash,""" +
            """"createdTime":"2026-11-01T00:00:00Z"}"""
    }

    private class Sent(val method: HttpMethod, val url: String, val body: String)

    private fun api(status: HttpStatusCode = HttpStatusCode.OK, sent: MutableList<Sent>, trashed: Boolean = false): KtorDriveApi {
        val client =
            HttpClient(MockEngine) {
                expectSuccess = false
                engine {
                    addHandler { request ->
                        sent += Sent(request.method, request.url.toString(), request.body.toByteArray().decodeToString())
                        val fields = request.url.parameters["fields"].orEmpty().split(',')
                        respond(if (status.value in 200..299) fileJson(fields, trashed) else "{}", status)
                    }
                }
            }
        return KtorDriveApi(client, FakeDriveAuthorizer(), FakeFileSystem(), backoff = {})
    }

    @Test
    fun a_value_is_written_and_null_clears_the_key() = runTest {
        val sent = mutableListOf<Sent>()

        val file = api(sent = sent).setProperties("f1", mapOf(DATE to "1798720200000", OLD to null))

        val request = sent.single()
        assertEquals(HttpMethod.Patch, request.method)
        assertTrue(request.url.startsWith("https://www.googleapis.com/drive/v3/files/f1?fields="), request.url)
        assertEquals(
            Json.parseToJsonElement("""{"appProperties":{"$DATE":"1798720200000","$OLD":null}}"""),
            Json.parseToJsonElement(request.body)
        )
        assertEquals("photo", file.props["diary.kind"])
    }

    @Test
    fun a_file_that_is_gone_is_not_found() = runTest {
        assertFailsWith<DriveNotFound> { api(HttpStatusCode.NotFound, mutableListOf()).setProperties("f1", mapOf(DATE to null)) }
    }

    /** 휴지통의 파일도 PATCH가 통하지만 앱은 목록처럼 없는 파일로 봄 */
    @Test
    fun a_file_in_the_trash_is_not_found() = runTest {
        assertFailsWith<DriveNotFound> { api(sent = mutableListOf(), trashed = true).setProperties("f1", mapOf(DATE to null)) }
    }

    private companion object {
        const val DATE = "diary.unrefSince"
        const val OLD = "diary.old"
    }
}
