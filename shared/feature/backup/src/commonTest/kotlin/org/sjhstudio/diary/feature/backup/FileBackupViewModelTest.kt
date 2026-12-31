package org.sjhstudio.diary.feature.backup

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okio.Buffer
import okio.IOException
import okio.Sink
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository
import org.sjhstudio.diary.core.testing.TestTelemetry

@OptIn(ExperimentalCoroutinesApi::class)
class FileBackupViewModelTest {
    private val restore = FakeRestoreRepository()
    private val store = ViewModelStore()
    private val work = SupervisorJob()

    @BeforeTest
    fun useTestMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetTestMain() {
        store.clear()
        work.cancel()
        Dispatchers.resetMain()
    }

    private fun viewModel(repository: RestoreRepository = restore): FileBackupViewModel {
        val writer = FileBackupWriter(repository, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        return viewModel(repository, writer, store)
    }

    private fun viewModel(repository: RestoreRepository, writer: FileBackupWriter, store: ViewModelStore): FileBackupViewModel {
        val factory = viewModelFactory { initializer { FileBackupViewModel(repository, writer) } }
        return ViewModelProvider.create(store, factory)[FileBackupViewModel::class]
    }

    /** 화면 모델이 입출력 스레드를 거쳐 시험 시계가 아니라 실제 시간으로 기다림 */
    private suspend fun waitUntil(check: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (!check()) delay(5)
        }
    }

    /** 지운 뒤 상태를 바꾸는 일까지 기다림 */
    private suspend fun waitForWork() = waitUntil { work.children.none() }

    private var removed = false

    /** 저장 창에서 고른 자리. [empty]가 거짓이면 덮어쓰려고 고른 옛 파일 */
    private fun place(empty: Boolean = true, delete: () -> Unit = { removed = true }, open: () -> Sink = { Buffer() }) =
        SaveTarget(open, { empty }, { delete() })

    /** `Dispatchers.Main.immediate`처럼, 화면 스레드에서 시작한 일은 바로 돌고 다른 스레드에서 돌아온 일은 차례를 기다림 */
    private class ScreenThread : CoroutineDispatcher() {
        private val waiting = Channel<Runnable>(Channel.UNLIMITED)
        private var here = false

        override fun isDispatchNeeded(context: CoroutineContext) = !here

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            waiting.trySend(block)
        }

        /** 차례를 기다리는 일이 있음 */
        val hasWaiting get() = !waiting.isEmpty

        /** 화면 스레드에서 [action]을 하고 기다리던 일을 이어 함 */
        fun run(action: () -> Unit) {
            here = true
            action()
            // 이어 하는 사이 다른 스레드에서 돌아온 일도 차례를 기다리게 함
            here = false
            while (true) (waiting.tryReceive().getOrNull() ?: break).run()
        }
    }

    /** 파일은 다 썼지만 결과를 받을 차례가 아직 오지 않은 때까지 감 */
    private suspend fun writeToLastByte(screen: ScreenThread, start: () -> Unit) {
        restore.bundle.holdWrite = true
        screen.run(start)
        waitUntil { restore.bundle.writing }
        restore.bundle.finishWrite()
        waitUntil { screen.hasWaiting }
    }

    @Test
    fun a_finished_file_is_kept() = runTest {
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place())
        waitUntil { viewModel.state.value is FileBackupUi.Saved }

        assertFalse(removed)
    }

    @Test
    fun a_failed_write_resumes_an_interrupted_estimate() = runTest {
        val expected = BundleEstimate(2, 3, 400)
        val repository = object : RestoreRepository by restore {
            var attempts = 0

            override suspend fun bundleEstimate(): BundleEstimate {
                if (++attempts == 1) awaitCancellation()
                return expected
            }
        }
        restore.bundle.writeFailure = IOException("공간이 없다")
        val viewModel = viewModel(repository)

        viewModel.write({ "a.zip" }, place())
        waitUntil { viewModel.estimate.value != null }

        assertTrue(viewModel.state.value is FileBackupUi.WriteFailed)
        assertEquals(expected, viewModel.estimate.value)
    }

    @Test
    fun a_failed_file_is_removed_from_where_it_was_saved() = runTest {
        restore.bundle.writeFailure = IOException("공간이 없다")
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place())
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertTrue(removed)
        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.REMOVED), viewModel.state.value)
    }

    @Test
    fun no_room_where_the_file_goes_is_told_without_opening_it() = runTest {
        var opened = false
        val viewModel = viewModel()
        val target = SaveTarget({ Buffer().also { opened = true } }, { true }, { removed = true }, { 0 })

        viewModel.write({ "a.zip" }, target)
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.NO_ROOM), viewModel.state.value)
        assertFalse(opened)
        // 저장 창이 만들어 둔 빈 파일
        assertTrue(removed)
    }

    @Test
    fun a_failed_file_that_cannot_be_removed_asks_the_user_to_delete_it() = runTest {
        restore.bundle.writeFailure = IOException("공간이 없다")
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place(delete = { throw IOException("지울 수 없다") }))
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.LEFT), viewModel.state.value)
    }

    @Test
    fun stopping_removes_the_file() = runTest {
        restore.bundle.holdWrite = true
        val viewModel = viewModel()
        viewModel.write({ "a.zip" }, place())
        waitUntil { restore.bundle.writing }

        viewModel.stop()

        waitUntil { removed }
        waitForWork()
        assertEquals(FileBackupUi.Idle, viewModel.state.value)
    }

    /** 넓은 화면에서 탭이나 다른 설정 줄을 누르면 묻지 않고 화면이 사라짐 */
    @Test
    fun leaving_by_another_way_keeps_writing() = runTest {
        restore.bundle.holdWrite = true
        restore.bundle.bundleBytes = 5
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        val first = ViewModelStore()
        viewModel(restore, writer, first).write({ "a.zip" }, place())
        waitUntil { restore.bundle.writing }

        first.clear()
        val again = viewModel(restore, writer, store)
        assertTrue(again.state.value is FileBackupUi.Writing)
        restore.bundle.finishWrite()
        waitUntil { again.state.value == FileBackupUi.Saved("a.zip", 5) }
        waitForWork()

        assertFalse(removed)
        writer.news.see()
        store.clear()
        assertEquals(FileBackupUi.Idle, writer.state.value)
    }

    /** 만드는 동안에는 다시 세지 않으므로 처음 센 크기를 이어 보임 */
    @Test
    fun coming_back_while_writing_shows_the_same_estimate() = runTest {
        val expected = BundleEstimate(2, 3, 400)
        val repository = object : RestoreRepository by restore {
            override suspend fun bundleEstimate() = expected
        }
        restore.bundle.holdWrite = true
        val writer = FileBackupWriter(repository, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        val first = ViewModelStore()
        val before = viewModel(repository, writer, first)
        waitUntil { before.estimate.value != null }
        before.write({ "a.zip" }, place())
        waitUntil { restore.bundle.writing }

        first.clear()

        assertEquals(expected, viewModel(repository, writer, store).estimate.value)
    }

    /** 화면이 사라지는 사이 끝난 결과는 토스트의 보기로 다시 열 수 있어야 함 */
    @Test
    fun a_result_that_was_not_seen_stays_after_leaving() = runTest {
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        viewModel(restore, writer, store).write({ "a.zip" }, place())
        waitUntil { writer.state.value is FileBackupUi.Saved }

        store.clear()

        assertTrue(writer.state.value is FileBackupUi.Saved)
    }

    /** 멈춘 뒤 지우지 못한 파일은 사용자가 지워야 함 */
    @Test
    fun a_stopped_file_that_cannot_be_removed_is_told() = runTest {
        restore.bundle.holdWrite = true
        val viewModel = viewModel()
        viewModel.write({ "a.zip" }, place(delete = { throw IOException("지울 수 없다") }))
        waitUntil { restore.bundle.writing }

        viewModel.stop()
        waitUntil { viewModel.state.value !is FileBackupUi.Writing }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.LEFT), viewModel.state.value)
    }

    /** 이미 다 쓴 파일을 지우면 온전한 백업을 잃음 */
    @Test
    fun stopping_right_after_the_last_byte_keeps_the_file_and_tells() = runTest {
        restore.bundle.bundleBytes = 5
        val screen = ScreenThread()
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + screen))
        val viewModel = viewModel(restore, writer, store)
        writeToLastByte(screen) { viewModel.write({ "a.zip" }, place()) }
        assertTrue(viewModel.state.value is FileBackupUi.Writing)

        screen.run { viewModel.stop() }
        waitUntil {
            screen.run {}
            viewModel.state.value == FileBackupUi.Saved("a.zip", 5)
        }

        assertFalse(removed)
        assertNotNull(writer.news.arrival.value)
    }

    /** 합치기 기준값을 적는 사이에 멈춘 때 */
    @Test
    fun stopping_after_the_file_is_saved_keeps_it() = runTest {
        restore.bundle.bundleBytes = 5
        restore.bundle.holdAfterSaved = true
        val viewModel = viewModel()
        viewModel.write({ "a.zip" }, place())
        waitUntil { restore.bundle.writing }

        viewModel.stop()
        waitUntil { viewModel.state.value == FileBackupUi.Saved("a.zip", 5) }

        assertFalse(removed)
    }

    /** 새 파일을 쓰기도 전에 실패했는데 덮어쓰려던 옛 백업까지 지우면 백업이 하나도 남지 않음 */
    @Test
    fun an_old_backup_picked_to_replace_stays_when_writing_never_starts() = runTest {
        restore.bundle.prepareFailure = IOException("공간이 없다")
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place(empty = false))
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertFalse(removed)
        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.NOT_STARTED), viewModel.state.value)
    }

    /** 저장 창이 만들어 둔 빈 파일은 남기지 않음 */
    @Test
    fun the_empty_file_made_by_the_picker_is_removed_when_writing_never_starts() = runTest {
        restore.bundle.prepareFailure = IOException("공간이 없다")
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place())
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertTrue(removed)
    }

    /** 저장 앱이 파일 이름을 주지 않아도 멈춤은 바로 끝나야 함 */
    @Test
    fun stopping_does_not_wait_for_a_slow_name() = runTest {
        restore.bundle.holdWrite = true
        val viewModel = viewModel()
        val answer = CompletableDeferred<String>()
        viewModel.write({ runBlocking { answer.await() } }, place())
        waitUntil { restore.bundle.writing }

        viewModel.stop()
        waitUntil { viewModel.state.value == FileBackupUi.Idle }

        answer.complete("a.zip")
    }

    /** 멈추기를 누르는 사이 다 만든 파일은 지워지지 않으니 결과도 남아야 함 */
    @Test
    fun a_file_finished_just_before_stopping_is_still_told() = runTest {
        restore.bundle.bundleBytes = 5
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        val viewModel = viewModel(restore, writer, store)
        viewModel.write({ "a.zip" }, place())
        waitUntil { viewModel.state.value == FileBackupUi.Saved("a.zip", 5) }

        viewModel.stop()
        waitForWork()

        assertEquals(FileBackupUi.Saved("a.zip", 5), viewModel.state.value)
        assertNotNull(writer.news.arrival.value)
    }

    @Test
    fun the_backup_is_done_even_if_the_provider_cannot_return_a_name() = runTest {
        restore.bundle.bundleBytes = 5
        val viewModel = viewModel()
        viewModel.write({ throw IOException("이름을 읽을 수 없음") }, place())
        waitUntil { viewModel.state.value is FileBackupUi.Saved }
        assertEquals(FileBackupUi.Saved("", 5), viewModel.state.value)
    }

    @Test
    fun a_slow_name_does_not_hold_back_the_finished_screen() = runTest {
        restore.bundle.bundleBytes = 5
        val viewModel = viewModel()
        val answer = CompletableDeferred<String>()

        viewModel.write({ runBlocking { answer.await() } }, place())
        waitUntil { viewModel.state.value == FileBackupUi.Saved("", 5) }
        answer.complete("a.zip")

        waitUntil { viewModel.state.value == FileBackupUi.Saved("a.zip", 5) }
    }

    /** 이름이 뒤늦게 붙으면 완료 상자가 한 줄에서 두 줄로 커짐 */
    @Test
    fun the_finished_screen_has_the_name_from_the_start() = runTest {
        val viewModel = viewModel()
        val shown = mutableListOf<FileBackupUi.Saved>()
        val watching = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect { if (it is FileBackupUi.Saved) shown += it }
        }
        val named = CompletableDeferred<Unit>()

        viewModel.write(
            { "a.zip".also { named.complete(Unit) } },
            place {
                // 큰 파일을 쓰는 동안 이름 읽기가 끝난 때
                runBlocking { withTimeoutOrNull(1_000) { named.await() } }
                runBlocking { delay(100) }
                Buffer()
            }
        )
        waitUntil { viewModel.state.value is FileBackupUi.Saved && work.children.none() }
        watching.cancel()

        assertEquals(listOf("a.zip"), shown.map { it.name })
    }

    /** 끝난 화면은 어림값이 아니라 실제로 쓴 크기를 보임 */
    @Test
    fun the_saved_size_is_what_was_written() = runTest {
        restore.bundle.bundleBytes = 4_321
        val viewModel = viewModel()
        val target = Buffer()

        viewModel.write({ "a.zip" }, place { target })
        waitUntil { viewModel.state.value == FileBackupUi.Saved("a.zip", 4_321) }

        assertEquals(FileBackupUi.Saved("a.zip", 4_321), viewModel.state.value)
        assertEquals(4_321, target.size)
    }

    /** 저장 자리를 열지 못해도 꺼지지 않고, 지울 파일이 없으니 지우라고 하지 않음 */
    @Test
    fun a_place_that_cannot_be_opened_fails_without_a_file_left() = runTest {
        val viewModel = viewModel()

        viewModel.write({ "a.zip" }, place { throw IOException("열 수 없다") })
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.NOT_STARTED), viewModel.state.value)
    }

    /** 저장할 곳을 나중에 고르는 iPhone */
    private suspend fun FileBackupViewModel.makeFile() {
        make("a.zip")
        waitUntil { state.value is FileBackupUi.Made }
    }

    @Test
    fun a_file_made_first_is_saved_once_a_place_is_chosen() = runTest {
        restore.bundle.bundleBytes = 5
        val viewModel = viewModel()

        viewModel.makeFile()
        assertEquals("a.zip", (viewModel.state.value as FileBackupUi.Made).path)
        // 저장 창에서 이름을 바꿀 수 있음
        viewModel.place { "b.zip" }
        waitUntil { restore.bundle.stagedPlaced }

        assertEquals(FileBackupUi.Saved("b.zip", 5), viewModel.state.value)
        assertFalse(restore.bundle.stagedRemoved)
    }

    /** 닫은 저장 창이 화면을 다시 그릴 때마다 저절로 뜨면 안 됨 */
    @Test
    fun a_closed_picker_stays_closed_until_asked() = runTest {
        val viewModel = viewModel()
        viewModel.makeFile()
        assertTrue((viewModel.state.value as FileBackupUi.Made).choosing)

        viewModel.place { null }
        assertFalse((viewModel.state.value as FileBackupUi.Made).choosing)

        viewModel.choosePlace()
        assertTrue((viewModel.state.value as FileBackupUi.Made).choosing)
    }

    /** 멈출지 묻는 사이 다 만들었어도 멈추면 지움. 저장하지 않은 파일을 알리지도 않음 */
    @Test
    fun stopping_just_after_the_file_is_made_removes_it() = runTest {
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        val viewModel = viewModel(restore, writer, store)
        viewModel.makeFile()

        viewModel.stop()
        waitUntil { restore.bundle.stagedRemoved }

        assertEquals(FileBackupUi.Idle, viewModel.state.value)
        assertEquals(null, writer.news.arrival.value)
    }

    /** 앱 안의 파일을 지우지 않으면 다음 파일을 만들지 못함 */
    @Test
    fun stopping_right_after_the_last_byte_removes_a_file_made_first() = runTest {
        val screen = ScreenThread()
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + screen))
        val viewModel = viewModel(restore, writer, store)
        writeToLastByte(screen) { viewModel.make("a.zip") }
        assertTrue(viewModel.state.value is FileBackupUi.Writing)

        screen.run { viewModel.stop() }
        waitUntil {
            screen.run {}
            restore.bundle.stagedRemoved
        }

        assertEquals(FileBackupUi.Idle, viewModel.state.value)
        assertEquals(null, writer.news.arrival.value)
    }

    /** 예상 크기를 세기 전에 눌러도 다 만든 화면에 일기 수가 나옴 */
    @Test
    fun the_estimate_is_counted_after_the_file_is_made() = runTest {
        val expected = BundleEstimate(2, 3, 400)
        val counted = CompletableDeferred<Unit>()
        val repository = object : RestoreRepository by restore {
            override suspend fun bundleEstimate(): BundleEstimate {
                counted.await()
                return expected
            }
        }
        val viewModel = viewModel(repository)
        viewModel.makeFile()

        counted.complete(Unit)

        waitUntil { viewModel.estimate.value == expected }
    }

    @Test
    fun a_file_made_first_is_told_after_leaving() = runTest {
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        restore.bundle.holdWrite = true
        val first = ViewModelStore()
        viewModel(restore, writer, first).make("a.zip")
        waitUntil { restore.bundle.writing }

        first.clear()
        restore.bundle.finishWrite()
        waitUntil { writer.news.arrival.value?.result is FileBackupUi.Made }

        assertTrue(viewModel(restore, writer, store).state.value is FileBackupUi.Made)
    }

    /** 돌아온 화면도 일기 수와 크기를 그대로 보임 */
    @Test
    fun coming_back_to_a_file_made_first_shows_the_same_estimate() = runTest {
        val expected = BundleEstimate(2, 3, 400)
        val repository = object : RestoreRepository by restore {
            override suspend fun bundleEstimate() = expected
        }
        val writer = FileBackupWriter(repository, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        val first = ViewModelStore()
        val before = viewModel(repository, writer, first)
        waitUntil { before.estimate.value != null }
        before.makeFile()

        first.clear()

        assertEquals(expected, viewModel(repository, writer, store).estimate.value)
    }

    /** 고르지 않고 화면을 떠나면 앱 안에 큰 파일을 남기지 않음 */
    @Test
    fun leaving_without_choosing_a_place_removes_the_file() = runTest {
        val writer = FileBackupWriter(restore, FakeBadgeRepository(), TestTelemetry, CoroutineScope(work + Dispatchers.Default))
        viewModel(restore, writer, store).makeFile()
        waitUntil { writer.news.arrival.value != null }
        writer.news.see()

        store.clear()
        waitUntil { writer.state.value == FileBackupUi.Idle }
        waitForWork()

        assertTrue(restore.bundle.stagedRemoved)
    }

    /** 만들던 파일은 앱 안에 있어 사용자가 지울 것이 없음 */
    @Test
    fun a_file_that_fails_while_made_first_leaves_nothing_to_delete() = runTest {
        restore.bundle.writeFailure = IOException("공간이 없다")
        val viewModel = viewModel()

        viewModel.make("a.zip")
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.REMOVED), viewModel.state.value)
        assertTrue(restore.bundle.stagedRemoved)
    }

    @Test
    fun no_space_on_this_device_is_told_apart_from_the_chosen_place() = runTest {
        restore.bundle.stagedRoom = 0
        val viewModel = viewModel()

        viewModel.make("a.zip")
        waitUntil { viewModel.state.value is FileBackupUi.WriteFailed }

        assertEquals(FileBackupUi.WriteFailed(UnfinishedFile.NO_SPACE), viewModel.state.value)
    }

    @Test
    fun tapping_twice_makes_one_file() = runTest {
        var made = 0
        val repository = object : RestoreRepository by restore {
            override fun stagedTarget(name: String) = restore.stagedTarget(name).also { made++ }
        }
        restore.bundle.holdWrite = true
        val viewModel = viewModel(repository)

        viewModel.make("a.zip")
        viewModel.make("a.zip")

        assertEquals(1, made)
    }
}
