package org.sjhstudio.diary.core.backup

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import org.sjhstudio.diary.core.datastore.BackupPrefs
import org.sjhstudio.diary.core.datastore.BackupStore
import org.sjhstudio.diary.core.model.BackupFailure

/**
 * 드라이브 일이 실패한 까닭과 7일 알림을 한 자리에서 다룸
 * 백업 실행, 복원 목록, 복원 사진 받기가 함께 써서 백업 화면과 7일 알림이 같은 사실을 말함
 * 자동 백업을 켜고 연결한 사람에게만 거는 규칙은 [AutoBackupNotifier]가 맡음
 */
class BackupFailureLog(private val store: BackupStore, private val clock: Clock = Clock.System, private val alerts: BackupAlerts? = null) {
    /**
     * [onWifi]에서도 실패했으면 남은 사진은 Wi-Fi를 기다리는 것이 아님. 다음은 실패 뒤 다시 시도하는 간격을 따름
     * [bytesShort]는 공간 부족일 때 일기 글을 올리는 데 더 필요한 양
     * [accountKey]는 일을 시작할 때 연결돼 있던 계정
     */
    suspend fun record(accountKey: String?, kind: BackupFailure, onWifi: Boolean = false, bytesShort: Long = 0) {
        try {
            val now = clock.now()
            store.updateIfConnected(accountKey) {
                it.copy(
                    lastFailure = kind,
                    failingSince = it.failingSince ?: now,
                    photosWaitingForWifi = it.photosWaitingForWifi && !onWifi,
                    bytesShort = if (kind == BackupFailure.NO_SPACE) bytesShort else it.bytesShort,
                    // 글도 못 올렸으면 사진이 들어갈 자리도 없음
                    photoRoom = if (kind == BackupFailure.NO_SPACE) 0 else it.photoRoom
                )
            }
            val prefs = store.current()
            if (accountKey == null || prefs.accountKey != accountKey) return
            val at = prefs.alertAt ?: ((prefs.lastSuccessAt ?: prefs.failingSince ?: now) + ALERT_AFTER)
            // 걸어 둔 시각은 두고 까닭만 바꿈. 때가 지났으면 이미 한 번 알렸음
            if (at > now) remind(at, kind)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 공간이 차면 실패 기록도 못 쓸 수 있음. 실패는 부른 쪽이 그대로 알림
        }
    }

    /**
     * 드라이브를 찾는 데 성공함. 찾기가 남겼을 수 있는 연결·드라이브·기기 실패를 지움
     * 다시 연결과 공간 부족은 찾기로 풀리지 않아 남김
     */
    suspend fun searched(at: Instant) {
        val left =
            try {
                store.update { if (it.lastFailure in SEARCH_FAILURES) it.copy(lastFailure = null, failingSince = null) else it }
                store.current().lastFailure
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 못 지우면 다음 백업 성공이 지움. 알림은 그대로 둠
                return
            }
        // 다시 연결·공간 부족이 남았으면 백업은 여전히 멈춘 것이라 7일 알림을 미루지 않음
        if (left == null) stillFine(at)
    }

    /** 백업이 끝났거나 바뀐 것이 없거나 다시 연결해 [from]부터 7일 뒤로 알림을 미룸 */
    suspend fun stillFine(from: Instant) {
        try {
            remind(from + ALERT_AFTER, null)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 시각을 못 적어도 알림은 걸어 둔 그대로
        }
    }

    /**
     * 바뀐 것이 없어 올리지 않음. 마지막 백업이 드라이브에 있어 지난 실패는 끝난 일이고 7일 알림을 미룸
     * 드라이브가 차 사진을 못 올렸으면 공간 부족은 남김. [bytesShort]가 null이면 이번에 사진을 보지 않아 지난 값 그대로
     * 연결이 끊긴 것은 사용자가 풀어야 해서 기록도 알림도 그대로 둠
     */
    suspend fun unchanged(accountKey: String?, bytesShort: Long? = null) {
        try {
            store.updateIfConnected(accountKey) { prefs ->
                if (prefs.lastFailure == BackupFailure.AUTH) {
                    prefs
                } else {
                    val short = bytesShort ?: prefs.bytesShort
                    prefs.copy(lastFailure = BackupFailure.NO_SPACE.takeIf { short > 0 }, failingSince = null, bytesShort = short)
                }
            }
            val prefs = store.current()
            if (prefs.accountKey == accountKey && prefs.lastFailure != BackupFailure.AUTH) remind(clock.now() + ALERT_AFTER, null)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // 공간이 차서 적지 못해도 다음 자동 백업이 다시 함
        }
    }

    private suspend fun remind(at: Instant, kind: BackupFailure?) {
        store.update { it.copy(alertAt = at) }
        alerts?.schedule(at, kind)
    }

    companion object {
        val ALERT_AFTER = 7.days
    }
}

/** 드라이브를 기다리는 사이 [accountKey]와 연결을 끊거나 바꿨으면 적지 않음. 남기면 다음에 연결한 계정의 일처럼 보임 */
internal suspend fun BackupStore.updateIfConnected(accountKey: String?, change: (BackupPrefs) -> BackupPrefs) =
    update { if (accountKey == null || it.accountKey != accountKey) it else change(it) }

private val SEARCH_FAILURES = setOf(BackupFailure.OFFLINE, BackupFailure.DRIVE_ERROR, BackupFailure.LOCAL_IO)
