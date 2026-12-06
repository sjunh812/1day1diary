package org.sjhstudio.diary.core.drive

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.testing.FakeDriveAuthorizer

/** 드라이브는 휴지통에 든 파일도 돌려줌. 앱은 목록(`trashed = false`)처럼 없는 파일로 봄 */
class GetFileTest {
    private fun api(trashed: Boolean): KtorDriveApi {
        val client =
            HttpClient(MockEngine) {
                expectSuccess = false
                engine {
                    addHandler {
                        respond(
                            """{"id":"f1","name":"a.jpg","appProperties":{"diary.kind":"photo"},"trashed":$trashed,""" +
                                """"createdTime":"2026-11-01T00:00:00Z"}""",
                            HttpStatusCode.OK
                        )
                    }
                }
            }
        return KtorDriveApi(client, FakeDriveAuthorizer(), FakeFileSystem(), backoff = {})
    }

    @Test
    fun a_file_in_the_trash_is_not_found() = runTest {
        assertFailsWith<DriveNotFound> { api(trashed = true).get("f1") }
    }

    @Test
    fun a_file_outside_the_trash_is_returned() = runTest {
        assertEquals("photo", api(trashed = false).get("f1").props["diary.kind"])
    }
}
