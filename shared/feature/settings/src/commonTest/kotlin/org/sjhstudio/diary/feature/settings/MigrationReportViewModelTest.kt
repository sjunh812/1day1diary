package org.sjhstudio.diary.feature.settings

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.migration.DeferredRetries
import org.sjhstudio.diary.core.migration.LegacyMigration
import org.sjhstudio.diary.core.migration.MigrationResult
import org.sjhstudio.diary.core.migration.NoLegacyMigration
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.core.model.MigrationState
import org.sjhstudio.diary.core.model.MigrationStep

@OptIn(ExperimentalCoroutinesApi::class)
class MigrationReportViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    // 2026-10-31 15:30 UTC는 서울로 2026-11-01 00:30
    private val report =
        MigrationReport(
            entriesTotal = 1_296, entriesMigrated = 1_284, entriesUnreadable = 12, photosFound = 1_998, photosMissing = 33,
            dateDiffers = 2, dateUnparsed = 0, thumbnailsFailed = 0, settingsMigrated = emptyList(),
            finishedAt = Instant.parse("2026-10-31T15:30:00Z"), outcome = MigrationOutcome.PARTIAL
        )

    private fun migration(step: MigrationStep, result: MigrationReport?) = object : LegacyMigration by NoLegacyMigration {
        override suspend fun state(): MigrationState = MigrationState(step = step)

        override suspend fun report(): MigrationReport? = result
    }

    /** 다시 시도 하나로 미룬 이전이 끝나는 기기 */
    private inner class DeferredPhone {
        var step = MigrationStep.DEFERRED
        val retries = MutableStateFlow(DeferredRetries())
        var presses = 0
        val migration =
            object : LegacyMigration by NoLegacyMigration {
                override suspend fun state(): MigrationState = MigrationState(step = step)

                override suspend fun report(): MigrationReport? = report.takeIf { step != MigrationStep.DEFERRED }
            }

        fun screen() = MigrationReportViewModel(migration, TimeZone.UTC, dispatcher, { presses++ }, retries)

        fun start() = retries.update { it.copy(running = true) }

        fun end(failure: MigrationResult.Failed? = null) {
            if (failure == null) step = MigrationStep.PARTIAL
            retries.update { DeferredRetries(finished = it.finished + 1, failure = failure) }
        }
    }

    private fun TestScope.show(vm: MigrationReportViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
    }

    /** 옮긴 날은 기기 시간대의 날짜 */
    @Test
    fun report_and_local_day_are_shown() = runTest(dispatcher) {
        val vm = MigrationReportViewModel(migration(MigrationStep.PARTIAL, report), TimeZone.of("Asia/Seoul"), dispatcher)
        show(vm)
        assertEquals(report, vm.state.value.report)
        assertEquals(LocalDate(2026, 11, 1), vm.state.value.migratedOn)
    }

    /** 결과 파일을 잃었거나 못 옮긴 일기가 있는지 모르면, 빈 화면 대신 확인하지 못했다고 알림 */
    @Test
    fun an_unconfirmed_migration_says_so() = runTest(dispatcher) {
        fun screen(result: MigrationReport?) = MigrationReportViewModel(migration(MigrationStep.PARTIAL, result), TimeZone.UTC, dispatcher)
        val lost = screen(null)
        show(lost)
        assertNull(lost.state.value.report)
        assertTrue(lost.state.value.unsure)

        val unknown = screen(report.copy(entriesUnreadable = 0))
        show(unknown)
        assertTrue(unknown.state.value.unsure)

        // 지난 결과에 못 옮긴 편수가 남아 있어도 이번에 확인하지 못했으면 마찬가지
        val stale = screen(report.copy(unsure = true))
        show(stale)
        assertTrue(stale.state.value.unsure)

        val known = screen(report)
        show(known)
        assertFalse(known.state.value.unsure)
    }

    /**
     * 미룬 기기는 다시 시도를 보이고, 실패하면 알림
     * 앱은 그대로 씀
     */
    @Test
    fun deferred_retry_shows_failure_then_result() = runTest(dispatcher) {
        val phone = DeferredPhone()
        val vm = phone.screen()
        show(vm)
        assertTrue(vm.state.value.deferred)
        assertEquals(MigrationRetry.Idle, vm.state.value.retry)

        vm.retry()
        phone.start()
        advanceUntilIdle()
        assertEquals(1, phone.presses)
        assertEquals(MigrationRetry.Running, vm.state.value.retry)

        phone.end(MigrationResult.Failed(MigrationStep.COPYING, MigrationFailureKind.WRITE_ERROR))
        advanceUntilIdle()
        assertEquals(MigrationRetry.Failed, vm.state.value.retry)

        phone.end()
        advanceUntilIdle()
        assertEquals(MigrationRetry.Idle, vm.state.value.retry)
        assertFalse(vm.state.value.deferred)
        assertEquals(report, vm.state.value.report)
    }

    /** 공간이 부족하면 업데이트를 기다리라고 하지 않고 얼마를 비울지 알림 */
    @Test
    fun a_retry_without_space_tells_how_much_to_free() = runTest(dispatcher) {
        val phone = DeferredPhone()
        val vm = phone.screen()
        show(vm)

        phone.end(MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, neededBytes = 1_200))
        advanceUntilIdle()

        assertEquals(MigrationRetry.NoSpace(1_200), vm.state.value.retry)
    }

    /** 화면을 다시 열거나 앱으로 돌아와 시작된 다시 시도는 보여 주기만 함. 화면이 또 시작하면 누르지 않은 이전이 되풀이됨 */
    @Test
    fun a_retry_started_elsewhere_is_shown_without_starting_another() = runTest(dispatcher) {
        val phone = DeferredPhone()
        phone.start()
        val vm = phone.screen()
        show(vm)
        assertEquals(MigrationRetry.Running, vm.state.value.retry)

        phone.end(MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, neededBytes = 1_200))
        phone.start()
        phone.end(MigrationResult.Failed(MigrationStep.SNAPSHOTTING, MigrationFailureKind.NO_SPACE, neededBytes = 900))
        advanceUntilIdle()

        assertEquals(MigrationRetry.NoSpace(900), vm.state.value.retry)
        assertEquals(0, phone.presses)
    }

    /** 설정 줄은 일부만 옮겨졌거나 미룬 기기에서만 둠 */
    @Test
    fun settings_row_only_for_partial_or_deferred() = runTest {
        assertTrue(showsMigrationReport(migration(MigrationStep.PARTIAL, report)))
        assertTrue(showsMigrationReport(migration(MigrationStep.DEFERRED, null)))
        assertFalse(showsMigrationReport(migration(MigrationStep.DONE, report)))
        assertFalse(showsMigrationReport(NoLegacyMigration))
    }
}
