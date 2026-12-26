package org.sjhstudio.diary.app.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.testing.FakeBackupRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository

@OptIn(ExperimentalCoroutinesApi::class)
class DriveCatchUpTest {
    private val done = mutableListOf<String>()
    private val backup =
        object : BackupRepository by FakeBackupRepository() {
            override suspend fun backUpIfDue() {
                done += "백업"
            }
        }

    private fun restore(photos: suspend () -> Unit) = object : RestoreRepository by FakeRestoreRepository() {
        override suspend fun resumePhotos(): Boolean {
            photos()
            done += "사진 받기"
            return false
        }
    }

    /** 백업이 먼저 잠금을 쥐면 iOS의 사진 받기는 다음에 돌아올 때까지 밀림 */
    @Test
    fun the_backup_waits_for_the_photos() = runTest {
        val received = CompletableDeferred<Unit>()
        launch { catchUpWithDrive(restore { received.await() }, backup) }
        runCurrent()
        assertEquals(emptyList(), done)

        received.complete(Unit)
        runCurrent()

        assertEquals(listOf("사진 받기", "백업"), done)
    }

    @Test
    fun photos_that_fail_do_not_stop_the_backup() = runTest {
        catchUpWithDrive(restore { error("실패") }, backup)

        assertEquals(listOf("백업"), done)
    }
}
