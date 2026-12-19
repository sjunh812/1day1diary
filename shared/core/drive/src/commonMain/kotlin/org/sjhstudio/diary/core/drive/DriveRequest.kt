package org.sjhstudio.diary.core.drive

import io.ktor.http.HttpStatusCode
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.io.IOException as KotlinxIOException
import okio.IOException
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.platform.DriveAuthorizer
import org.sjhstudio.diary.core.platform.TokenResult

private const val RETRIES = 5
private const val SECOND_MILLIS = 1_000L

internal suspend fun driveBackoff(attempt: Int) {
    delay((1L shl attempt) * SECOND_MILLIS + Random.nextLong(SECOND_MILLIS))
}

internal class DriveRequest(private val authorizer: DriveAuthorizer, private val backoff: suspend (Int) -> Unit) {
    /**
     * 토큰을 받아 호출
     * 401은 토큰을 새로 받아 한 번 더, 잠깐 거절은 1·2·4·8·16초쯤 쉬며 다섯 번까지 다시 시도
     */
    suspend operator fun <T> invoke(block: suspend (token: String) -> T): T {
        var attempt = 0
        var refreshed = false
        while (true) {
            try {
                return block(token())
            } catch (_: DriveUnauthorized) {
                if (refreshed) throw DriveException(BackupFailure.AUTH, status = HttpStatusCode.Unauthorized.value)
                refreshed = true
                authorizer.invalidateToken()
            } catch (error: DriveException) {
                retry(attempt++, error)
            } catch (error: IOException) {
                if (error is DriveLocalFileFailure) throw error
                retry(attempt++)
            } catch (_: KotlinxIOException) {
                retry(attempt++)
            }
        }
    }

    private suspend fun retry(attempt: Int, failure: DriveException? = null) {
        if (failure?.retryable == false || attempt >= RETRIES) throw failure ?: DriveException(BackupFailure.OFFLINE)
        backoff(attempt)
    }

    private suspend fun token(): String = when (val result = authorizer.accessToken()) {
        is TokenResult.Token -> result.value

        TokenResult.NeedsUser -> throw DriveException(BackupFailure.AUTH)

        // 일시 실패(UNKNOWN)도 다시 시도. 받던 사진이 받을 수 없는 사진으로 셈해지지 않게
        is TokenResult.Failed ->
            throw DriveException(result.kind, retryable = result.kind == BackupFailure.DRIVE_ERROR || result.kind == BackupFailure.UNKNOWN)
    }
}
