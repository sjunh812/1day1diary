package org.sjhstudio.diary.app.backup

import androidx.work.ListenableWorker.Result
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.backup.BackupOutcome
import org.sjhstudio.diary.core.model.BackupFailure

class BackupWorkResultTest {
    /** Wi-Fi에 연결되면 복원과 백업이 함께 깨어남. 겹쳐 돌지 못한 백업은 예약을 지킴 */
    @Test
    fun aBackupThatCouldNotStartIsTriedAgain() {
        assertEquals(Result.retry(), BackupOutcome.Busy.asWorkResult())
    }

    @Test
    fun aPassingFailureIsTriedAgain() {
        assertEquals(Result.retry(), BackupOutcome.Failed(BackupFailure.OFFLINE).asWorkResult())
        assertEquals(Result.retry(), BackupOutcome.Failed(BackupFailure.DRIVE_ERROR).asWorkResult())
    }

    /** 사용자가 풀어야 하는 실패는 되풀이하지 않음 */
    @Test
    fun aFailureOnlyTheUserCanSolveEnds() {
        assertEquals(Result.success(), BackupOutcome.Failed(BackupFailure.AUTH).asWorkResult())
        assertEquals(Result.success(), BackupOutcome.Failed(BackupFailure.NO_SPACE).asWorkResult())
    }

    @Test
    fun aFinishedBackupEnds() {
        assertEquals(Result.success(), BackupOutcome.Unchanged.asWorkResult())
        assertEquals(Result.success(), BackupOutcome.Done(3, 0).asWorkResult())
    }
}
