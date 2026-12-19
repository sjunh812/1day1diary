package org.sjhstudio.diary.core.drive

import io.ktor.http.HttpStatusCode
import okio.IOException
import org.sjhstudio.diary.core.model.BackupFailure

/**
 * 드라이브 호출 실패
 * 메시지에 드라이브 응답 본문, 파일 이름, 경로를 넣지 않음
 * [retryable]이면 잠시 뒤 다시 해 볼 만함
 */
open class DriveException(val kind: BackupFailure, val retryable: Boolean = false, val status: Int = 0) :
    Exception("drive failure $kind $status")

/** 파일이나 폴더가 없어짐 */
class DriveNotFound : DriveException(BackupFailure.DRIVE_ERROR, status = HttpStatusCode.NotFound.value)

/**
 * 토큰이 거절됨
 * 새 토큰으로 한 번 다시 시도
 */
class DriveUnauthorized : DriveException(BackupFailure.AUTH, status = HttpStatusCode.Unauthorized.value)

/**
 * 이 기기의 파일을 읽거나 쓰지 못함
 * 네트워크 탓이 아니라 다시 해도 소용없고 오프라인이라고 하지 않음
 * 메시지에 경로를 넣지 않음
 */
class DriveLocalFileFailure : IOException("local file failure")

/** 응답 코드와 드라이브 오류 까닭을 실패 종류로 나눔(contracts/drive-gateway.md "오류 나누기") */
object DriveErrorMapper {
    fun map(status: Int, reason: String?): DriveException = when {
        status == HttpStatusCode.Unauthorized.value -> DriveUnauthorized()

        status == HttpStatusCode.NotFound.value -> DriveNotFound()

        status == HttpStatusCode.Forbidden.value && reason == "storageQuotaExceeded" -> DriveException(
            BackupFailure.NO_SPACE,
            status = status
        )

        status == HttpStatusCode.Forbidden.value && reason in RATE_LIMITS -> DriveException(
            BackupFailure.DRIVE_ERROR,
            retryable = true,
            status = status
        )

        status == HttpStatusCode.Forbidden.value -> DriveException(BackupFailure.AUTH, status = status)

        status == HttpStatusCode.TooManyRequests.value || status >= HttpStatusCode.InternalServerError.value -> DriveException(
            BackupFailure.DRIVE_ERROR,
            retryable = true,
            status = status
        )

        else -> DriveException(BackupFailure.DRIVE_ERROR, status = status)
    }

    private val RATE_LIMITS = setOf("userRateLimitExceeded", "rateLimitExceeded")
}
