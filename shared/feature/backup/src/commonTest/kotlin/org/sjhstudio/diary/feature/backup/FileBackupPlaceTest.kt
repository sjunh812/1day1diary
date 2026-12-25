package org.sjhstudio.diary.feature.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Buffer
import okio.IOException
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository

/** 백업 파일을 둘 곳을 고르는 동안과 고른 뒤 */
class FileBackupPlaceTest {
    private val restore = FakeRestoreRepository()
    private val marked get() = restore.bundle.marked

    private fun check(repository: RestoreRepository = restore, body: suspend (FileBackupWriter) -> Unit) = runTest {
        val work = SupervisorJob()
        try {
            body(FileBackupWriter(repository, FakeBadgeRepository(), CoroutineScope(work + Dispatchers.Default)))
        } finally {
            work.cancel()
        }
    }

    /** 다른 스레드에서 도는 일이라 시험 시계가 아니라 실제 시간으로 기다림 */
    private suspend inline fun <reified T : FileBackupUi> FileBackupWriter.reach(): T = withContext(Dispatchers.Default) {
        withTimeout(5_000) { state.first { it is T } as T }
    }

    private suspend fun FileBackupWriter.made(): FileBackupWriter = apply {
        make("a.zip")
        reach<FileBackupUi.Made>()
    }

    /** 예전 백업에는 이 기기에서 지운 일기가 남아 있을 수 있음 */
    @Test
    fun a_file_that_already_exists_is_not_written_over() = check { writer ->
        var touched = false
        writer.write({ "a.zip" }, SaveTarget({ Buffer().also { touched = true } }, { false }, { touched = true }))

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.OCCUPIED), writer.reach<FileBackupUi.WriteFailed>())
        assertFalse(touched)
    }

    /** 저장 창이 뜬 채 앱이 꺼지면 저장했는지 알 수 없고, 고르지 않고 닫았으면 저장하지 않은 것 */
    @Test
    fun only_an_open_picker_leaves_the_result_unknown() = check { writer ->
        writer.made()

        var opened: BundleStep? = null
        writer.place {
            opened = marked
            null
        }

        assertEquals(BundleStep.PLACING, opened)
        assertEquals(BundleStep.PREPARING, marked)
        assertFalse(assertIs<FileBackupUi.Made>(writer.state.value).choosing)
    }

    /** 저장했다고 본 뒤 앱을 꺼도 다음에 저장했는지 되묻지 않음 */
    @Test
    fun saved_is_shown_only_after_it_is_written_down() {
        val writing = CompletableDeferred<Unit>()
        val written = CompletableDeferred<Unit>()
        val slow = object : RestoreRepository by restore {
            override suspend fun markBundle(step: BundleStep?) {
                if (step == null) {
                    writing.complete(Unit)
                    written.await()
                }
                restore.markBundle(step)
            }
        }
        check(slow) { writer ->
            writer.made()
            writer.place { "b.zip" }
            writing.await()
            assertIs<FileBackupUi.Made>(writer.state.value)
            written.complete(Unit)

            assertEquals("b.zip", writer.reach<FileBackupUi.Saved>().name)
            assertEquals(null, marked)
        }
    }

    /** 표시를 적지 못해도 저장은 된 것 */
    @Test
    fun a_saved_file_is_told_even_when_it_cannot_be_written_down() {
        val full = object : RestoreRepository by restore {
            override suspend fun markBundle(step: BundleStep?) = throw IOException("ENOSPC")
        }
        check(full) { writer ->
            writer.made()
            writer.place { "b.zip" }

            assertEquals("b.zip", writer.reach<FileBackupUi.Saved>().name)
        }
    }
}
