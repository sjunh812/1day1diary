package org.sjhstudio.diary.feature.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Buffer
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository
import org.sjhstudio.diary.core.testing.RecordingTelemetrySink

/** 백업 파일을 둘 곳을 고르는 동안과 고른 뒤 */
class FileBackupPlaceTest {
    private val restore = FakeRestoreRepository()
    private val sent = RecordingTelemetrySink()

    private fun check(body: suspend (FileBackupWriter) -> Unit) = runTest {
        val work = SupervisorJob()
        try {
            body(
                FileBackupWriter(restore, FakeBadgeRepository(), Telemetry(sent, strict = true), CoroutineScope(work + Dispatchers.Default))
            )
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
        assertReported("result" to "failed")
    }

    /** 고른 곳에 둔 때 한 번만 셈. 닫았다 다시 고른 것은 취소가 아님 */
    @Test
    fun a_saved_file_is_reported_once_with_a_photo_range() = check { writer ->
        writer.make("a.zip", BundleEstimate(entries = 40, photos = 12, bytes = 1))
        writer.reach<FileBackupUi.Made>()
        writer.place { null }
        writer.choosePlace()
        writer.place { "b.zip" }

        assertReported("photos" to "10-99", "result" to "ok")
    }

    @Test
    fun stopping_while_writing_is_reported_as_cancelled() = check { writer ->
        restore.bundle.holdWrite = true
        writer.make("a.zip")
        eventually { restore.bundle.writing }

        writer.stop()

        writer.reach<FileBackupUi.Idle>()
        assertReported("result" to "cancel")
    }

    private suspend fun eventually(check: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { while (!check()) delay(5) }
    }

    /** 상태가 바뀐 바로 뒤에 보내 잠깐 기다림 */
    private suspend fun assertReported(vararg values: Pair<String, String>) {
        eventually { sent.events.isNotEmpty() }
        assertEquals(listOf("backup_export" to mapOf(*values)), sent.events)
    }

    /** 고르지 않고 닫으면 다 만든 파일로 다시 고를 수 있음 */
    @Test
    fun a_closed_picker_keeps_the_file_for_another_try() = check { writer ->
        writer.made()
        writer.place { null }
        assertFalse(assertIs<FileBackupUi.Made>(writer.state.value).choosing)

        writer.choosePlace()
        writer.place { "b.zip" }

        assertEquals("b.zip", writer.reach<FileBackupUi.Saved>().name)
    }

    /** 창이 닫히는 사이 화면을 떠나면 앱 안의 파일을 이미 지움. 한 번 더 끝내면 다음 백업과 겹침 */
    @Test
    fun a_file_dropped_while_the_picker_closes_is_not_finished_twice() = check { writer ->
        writer.made()

        writer.place {
            writer.news.see()
            writer.left()
            "b.zip"
        }

        assertEquals(FileBackupUi.Idle, writer.state.value)
        assertFalse(restore.bundle.stagedPlaced)
        assertReported("result" to "cancel")
    }
}
