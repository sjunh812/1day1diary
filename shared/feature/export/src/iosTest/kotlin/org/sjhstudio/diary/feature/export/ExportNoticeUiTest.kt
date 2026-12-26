package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_done_pdf
import org.sjhstudio.diary.feature.export.resources.export_no_space
import org.sjhstudio.diary.feature.export.resources.export_see

/** 파일을 만드는 동안 다른 화면으로 가도 끝난 결과를 앎 */
@OptIn(ExperimentalTestApi::class)
class ExportNoticeUiTest {
    private val scope = MainScope()
    private val repository = FakeExportRepository()

    /** 저장하는 도중에 화면을 떠날 틈을 둠 */
    private val saving = CompletableDeferred<Unit>()
    private val slowSave = object : ExportRepository by repository {
        override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult {
            saving.await()
            return repository.save(file, folder)
        }
    }
    private val work = ExportWork(slowSave, FakeBadgeRepository(), scope)

    @BeforeTest
    fun setUp() {
        startKoin { modules(module { single { work } }) }
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        scope.cancel()
    }

    private fun make(end: ExportProgress) {
        repository.progress = steps(10, end)
        work.export(ExportFormat.PDF, LocalDate(2026, 12, 24), FakeText) {
            ExportRequest(ExportRange.All, ExportFormat.PDF, PageSize.A4)
        }
    }

    @Test
    fun a_file_made_after_leaving_can_be_opened() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { ExportNotice(toast, onResultScreen = false, quiet = false) {} }

        make(PDF)
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.export_done_pdf) }, toast.current?.message)
        assertEquals(runBlocking { getString(Res.string.export_see) }, toast.current?.actionLabel)
        assertEquals(ExportStage.Done(PDF), work.stage.value)
    }

    @Test
    fun a_failure_after_leaving_says_why() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { ExportNotice(toast, onResultScreen = false, quiet = false) {} }

        make(ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.export_no_space) }, toast.current?.message)
    }

    /** 일기를 쓰는 동안에는 알리지 않고, 다 쓴 뒤에 알림 */
    @Test
    fun the_notice_waits_until_the_full_screen_closes() = runComposeUiTest {
        val toast = DiaryToastState()
        var writing by mutableStateOf(true)
        setContent { ExportNotice(toast, onResultScreen = false, quiet = writing) {} }

        make(PDF)
        waitUntil(timeoutMillis = 5_000) { work.news.arrival.value?.result != null }
        waitForIdle()
        assertNull(toast.current)

        writing = false
        waitUntil(timeoutMillis = 5_000) { toast.current != null }
        assertEquals(runBlocking { getString(Res.string.export_done_pdf) }, toast.current?.message)
    }

    @Test
    fun a_file_seen_on_its_screen_is_not_told() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { ExportNotice(toast, onResultScreen = true, quiet = false) {} }

        make(PDF)
        waitUntil(timeoutMillis = 5_000) { work.news.seen && work.stage.value is ExportStage.Done }

        assertNull(toast.current)
    }

    @Test
    fun a_file_saved_after_leaving_is_told_and_closed() = runComposeUiTest {
        val toast = DiaryToastState()
        var onScreen by mutableStateOf(true)
        setContent { ExportNotice(toast, onResultScreen = onScreen, quiet = false) {} }
        make(PDF)
        waitUntil(timeoutMillis = 5_000) { work.news.seen && work.stage.value is ExportStage.Done }

        work.save("1일1일기")
        onScreen = false
        work.left()
        waitForIdle()
        assertNull(toast.current)
        saving.complete(Unit)

        waitUntil(timeoutMillis = 5_000) { toast.current != null }
        assertEquals(listOf(PDF), repository.discarded)
        assertEquals(ExportStage.Choosing, work.stage.value)
    }

    /** 토스트가 스스로 사라지는 데까지 그림 */
    @Composable
    private fun Told(toast: DiaryToastState, onScreen: Boolean) = DiaryTheme(darkTheme = false) {
        ExportNotice(toast, onResultScreen = onScreen, quiet = false) {}
        DiaryToastHost(toast)
    }

    /** 앱 틀에서 알린 실패를 화면으로 돌아왔을 때 또 알리지 않음 */
    @Test
    fun a_failure_told_after_leaving_is_not_told_again_on_its_screen() = runComposeUiTest {
        val toast = DiaryToastState()
        var onScreen by mutableStateOf(false)
        setContent { Told(toast, onScreen) }
        make(ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        waitUntil(timeoutMillis = 20_000) { toast.current == null }
        onScreen = true
        waitUntil(timeoutMillis = 5_000) { work.news.seen }

        assertNull(toast.current)
    }

    @Test
    fun a_failure_on_its_screen_says_why_once() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { Told(toast, onScreen = true) }

        make(ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        waitUntil(timeoutMillis = 5_000) { toast.current != null }
        assertEquals(runBlocking { getString(Res.string.export_no_space) }, toast.current?.message)
        assertNull(toast.current?.actionLabel)

        waitUntil(timeoutMillis = 20_000) { toast.current == null }
        waitForIdle()
        assertNull(toast.current)
    }

    /** 한 편 내보내기는 앱 틀이 모르는 만들기 */
    @Test
    fun the_screen_that_owns_its_work_tells_the_failure() = runComposeUiTest {
        val toast = DiaryToastState()
        setContent { ExportFailureNotice(work.news, toast) }

        make(ExportProgress.Failed(ExportProgress.Reason.NoSpace))
        waitUntil(timeoutMillis = 5_000) { toast.current != null }

        assertEquals(runBlocking { getString(Res.string.export_no_space) }, toast.current?.message)
    }
}
