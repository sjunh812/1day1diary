package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.jetbrains.compose.resources.getString
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository
import org.sjhstudio.diary.core.testing.TestTelemetry
import org.sjhstudio.diary.core.ui.ResultNotice
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.file_failed_notice
import org.sjhstudio.diary.feature.backup.resources.file_made
import org.sjhstudio.diary.feature.backup.resources.file_saved_notice
import org.sjhstudio.diary.feature.backup.resources.file_stopped_left_notice
import org.sjhstudio.diary.feature.backup.resources.file_stopped_notice
import org.sjhstudio.diary.feature.backup.resources.file_stopped_placing_notice

/** 파일을 만드는 동안 다른 화면으로 가도 끝난 결과를 앎 */
@OptIn(ExperimentalTestApi::class)
class FileBackupNoticeUiTest {
    private val scope = MainScope()
    private val restore = FakeRestoreRepository()
    private val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, scope)

    @BeforeTest
    fun setUp() {
        startKoin {
            modules(
                module {
                    single { writer }
                    viewModel { BundleNoticeViewModel(restore) }
                }
            )
        }
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        scope.cancel()
    }

    @Test
    fun a_file_finished_after_leaving_is_told() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { FileBackupNotice(toast, onResultScreen = false, quiet = false) {} }

        writer.write({ "a.zip" }, SaveTarget({ Buffer() }, { true }, {}))
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.file_saved_notice) }, toast.current?.message)
    }

    /** 아직 저장하지 않았으니 저장했다고 하지 않음 */
    @Test
    fun a_file_made_after_leaving_is_told_as_made() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { FileBackupNotice(toast, onResultScreen = false, quiet = false) {} }

        writer.make("a.zip")
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.file_made) }, toast.current?.message)
    }

    @Test
    fun a_failure_after_leaving_is_told() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { FileBackupNotice(toast, onResultScreen = false, quiet = false) {} }

        writer.saveFailed()
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.file_failed_notice) }, toast.current?.message)
    }

    @Test
    fun a_result_seen_on_its_screen_is_not_told() = runComposeUiTest {
        val toast = DiaryToastState()
        var onScreen by mutableStateOf(true)
        setContent { FileBackupNotice(toast, onResultScreen = onScreen, quiet = false) {} }

        writer.saveFailed()
        waitForIdle()
        onScreen = false
        waitForIdle()

        assertNull(toast.current)
    }

    /** 쓰다 만 파일이 남았을 때만 지우라고 하고, 저장 창이 뜬 채 꺼졌으면 저장했는지 보라고 함 */
    @Test
    fun only_a_file_cut_while_writing_is_told_to_be_deleted() {
        val messages = mapOf(
            BundleStep.PREPARING to Res.string.file_stopped_notice,
            BundleStep.WRITING to Res.string.file_stopped_left_notice,
            BundleStep.PLACING to Res.string.file_stopped_placing_notice
        )
        for ((step, message) in messages) {
            restore.bundle.stoppedBundle = step
            runComposeUiTest {
                val toast = DiaryToastState()
                setContent { BundleStoppedNotice(toast, quiet = false) {} }

                waitUntil(timeoutMillis = 5_000) { toast.current != null }

                assertEquals(runBlocking { getString(message) }, toast.current?.message)
            }
        }
    }

    /** 같은 결과로 다시 끝나도 새 결과 */
    @Test
    fun every_result_is_told() = runComposeUiTest {
        var told = 0
        setContent { ResultNotice(writer.news, onResultScreen = false, quiet = false) { told++ } }

        writer.saveFailed()
        waitUntil(timeoutMillis = 5_000) { told == 1 }
        writer.saveFailed()
        waitUntil(timeoutMillis = 5_000) { told == 2 }
        writer.write({ "a.zip" }, SaveTarget({ Buffer() }, { true }, {}))
        waitUntil(timeoutMillis = 5_000) { told == 3 }
        writer.write({ "a.zip" }, SaveTarget({ Buffer() }, { true }, {}))
        waitUntil(timeoutMillis = 5_000) { told == 4 }
    }
}
