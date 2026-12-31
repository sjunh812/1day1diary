package org.sjhstudio.diary.feature.lock

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.data.lock.DefaultLockRepository
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.data.lock.VerifyResult
import org.sjhstudio.diary.core.datastore.LockStore
import org.sjhstudio.diary.core.model.LockSettings
import org.sjhstudio.diary.core.model.Pin
import org.sjhstudio.diary.core.testing.FakePinKeyStore
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.TestTelemetry

// 잠금 화면과 비밀번호 정하기의 입력 흐름
@OptIn(ExperimentalCoroutinesApi::class)
class LockViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val dataStore = InMemoryDataStore<Preferences>(emptyPreferences())
    private val keys = FakePinKeyStore()
    private val repository = DefaultLockRepository(LockStore(dataStore), keys, keyWork = Dispatchers.Unconfined)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** 기다림이 시험 시계와 함께 흐르게 가상 시각을 벽시계로 씀 */
    private fun TestScope.clock() = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_793_500_000_000 + testScheduler.currentTime)
    }

    private fun LockViewModel.type(pin: String) = pin.forEach(::onDigit)

    @Test
    fun right_pin_unlocks_and_wrong_pin_shows_remaining() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        vm.type("1111")
        advanceUntilIdle()
        // 틀리면 점은 바로 비고 흔들림을 한 번 알림
        assertEquals(LockUiState(message = LockMessage.Wrong(4)), vm.state.value)
        assertEquals(listOf<LockEvent>(LockEvent.Wrong), events)

        // 새로 누르면 안내만 지우고 다시 흔들지 않음
        vm.onDigit('0')
        advanceUntilIdle()
        assertEquals(LockUiState(entered = 1), vm.state.value)
        assertEquals(listOf<LockEvent>(LockEvent.Wrong), events)
        vm.type("427")
        advanceUntilIdle()
        assertEquals(listOf(LockEvent.Wrong, LockEvent.Unlocked(PinCheck.Verify)), events)
        assertEquals(LockUiState(), vm.state.value)
    }

    /** 생체 인증이 잠기면 알리고 버튼을 숨김. 틀려도 알림은 남고, 비밀번호로 열면 지움 */
    @Test
    fun a_locked_biometric_stays_noted_until_the_pin_opens() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val vm = LockViewModel(repository, clock(), TestTelemetry)

        vm.onBiometricLockedOut()
        assertTrue(vm.state.value.biometricLocked)

        vm.type("1111")
        advanceUntilIdle()
        assertTrue(vm.state.value.biometricLocked)

        vm.type("0427")
        advanceUntilIdle()
        assertEquals(LockUiState(), vm.state.value)
    }

    /** 생체 인증 잠김은 기기 상태라 입력을 새로 시작하는 다른 길(키 없음, 다시 시작, 기다림)에서도 남음 */
    @Test
    fun a_locked_biometric_survives_every_fresh_entry() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        keys.failMac = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        vm.onBiometricLockedOut()

        vm.type("0427")
        advanceUntilIdle()
        assertEquals(LockMessage.KeyUnavailable, vm.state.value.message)
        assertTrue(vm.state.value.biometricLocked)

        vm.start(PinCheck.Verify)
        assertTrue(vm.state.value.biometricLocked)

        keys.failMac = false
        repeat(5) {
            vm.type("1111")
            runCurrent()
        }
        assertTrue(vm.state.value.message is LockMessage.Waiting)
        assertTrue(vm.state.value.biometricLocked)

        // 기다림이 끝나도 남음
        advanceUntilIdle()
        assertEquals(LockMessage.None, vm.state.value.message)
        assertTrue(vm.state.value.biometricLocked)
    }

    /** 5번 틀리면 다섯 번째도 틀렸다고 흔들고, 30초 동안 숫자를 받지 않다가 남은 초를 세고 다시 받음 */
    @Test
    fun fifth_wrong_blocks_input_for_thirty_seconds() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        repeat(5) {
            vm.type("1111")
            testScheduler.runCurrent()
        }
        assertEquals(List<LockEvent>(5) { LockEvent.Wrong }, events)
        assertEquals(LockMessage.Waiting(30), vm.state.value.message)

        vm.onDigit('0')
        assertEquals(0, vm.state.value.entered)

        testScheduler.advanceTimeBy(3_000)
        testScheduler.runCurrent()
        assertEquals(LockMessage.Waiting(27), vm.state.value.message)

        advanceUntilIdle()
        assertEquals(LockUiState(), vm.state.value)
    }

    @Test
    fun setup_needs_the_same_pin_twice() = runTest(dispatcher) {
        val vm = PinSetupViewModel(repository)
        val events = mutableListOf<PinSetupEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        "1234".forEach(vm::onDigit)
        assertEquals(PinSetupUiState(again = true), vm.state.value)
        "1235".forEach(vm::onDigit)
        assertEquals(PinSetupUiState(mismatch = true), vm.state.value)
        assertEquals(listOf<PinSetupEvent>(PinSetupEvent.Mismatch), events)
        assertFalse(repository.settings.first().enabled)

        // 다시 누르면 안내만 지우고 다시 흔들지 않음
        "2580".forEach(vm::onDigit)
        assertEquals(listOf<PinSetupEvent>(PinSetupEvent.Mismatch), events)
        "2580".forEach(vm::onDigit)
        advanceUntilIdle()
        assertEquals(listOf(PinSetupEvent.Mismatch, PinSetupEvent.Saved), events)
        val lock = LockViewModel(repository, clock(), TestTelemetry)
        lock.type("2580")
        advanceUntilIdle()
        assertEquals(LockUiState(), lock.state.value)
    }

    /** 두 번째 입력에서 뒤로 가면 첫 입력부터 다시 함 */
    @Test
    fun back_on_second_entry_restarts() = runTest(dispatcher) {
        val vm = PinSetupViewModel(repository)
        "1234".forEach(vm::onDigit)
        assertEquals(true, vm.back())
        assertEquals(PinSetupUiState(), vm.state.value)
        assertEquals(false, vm.back())
    }

    /** 저장하는 중에 뒤로 가도 정하던 비밀번호를 끝까지 저장. 취소한 줄 알았는데 잠기면 안 됨 */
    @Test
    fun going_back_while_saving_waits_for_the_pin() = runTest(dispatcher) {
        val vm = PinSetupViewModel(repository)
        val events = mutableListOf<PinSetupEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        "2580".forEach(vm::onDigit)
        "2580".forEach(vm::onDigit)

        assertTrue(vm.back())
        assertTrue(vm.state.value.saving)
        advanceUntilIdle()

        assertEquals(listOf<PinSetupEvent>(PinSetupEvent.Saved), events)
    }

    /** 기기 키를 못 만들면 꺼지지 않고 안내한 뒤 처음부터 다시 받음. 잠금은 켜지지 않음 */
    @Test
    fun a_pin_that_cannot_be_saved_says_so_and_starts_over() = runTest(dispatcher) {
        val vm = PinSetupViewModel(repository)
        var done = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { if (it == PinSetupEvent.Saved) done++ } }
        keys.failMaking = true

        "2580".forEach(vm::onDigit)
        "2580".forEach(vm::onDigit)
        advanceUntilIdle()

        assertEquals(0, done, "저장하지 못했으면 열면 안 된다")
        assertEquals(PinSetupUiState(saveFailed = true), vm.state.value)

        vm.onDigit('1')
        assertEquals(false, vm.state.value.saveFailed)
    }

    /** 공간이 꽉 차 비밀번호를 못 적어도 같음 */
    @Test
    fun a_full_disk_while_saving_the_pin_does_not_open_the_app() = runTest(dispatcher) {
        val vm = PinSetupViewModel(repository)
        var done = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { if (it == PinSetupEvent.Saved) done++ } }
        dataStore.failWrites = true

        "2580".forEach(vm::onDigit)
        "2580".forEach(vm::onDigit)
        advanceUntilIdle()

        assertEquals(0, done)
        assertEquals(true, vm.state.value.saveFailed)
    }

    /** 키를 쓸 수 없으면 열지 않고 복구 길로 보냄 */
    @Test
    fun a_keystore_crash_goes_to_recovery_and_never_unlocks() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        keys.failMac = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        vm.type("0427")
        advanceUntilIdle()

        assertEquals(listOf<LockEvent>(LockEvent.KeyMissing), events)
        assertEquals(LockMessage.KeyUnavailable, vm.state.value.message)
    }

    /** 저장소 구현이 예외를 던져도 숫자판이 멈추거나 꺼지지 않음 */
    @Test
    fun a_repository_crash_keeps_the_lock_screen_alive() = runTest(dispatcher) {
        val broken =
            object : LockRepository by repository {
                override suspend fun verify(pin: Pin, now: Instant): VerifyResult = error("읽을 수 없음")
            }
        val vm = LockViewModel(broken, clock(), telemetry = TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        vm.type("0427")
        advanceUntilIdle()

        assertEquals(listOf<LockEvent>(LockEvent.KeyMissing), events)
        assertEquals(false, vm.state.value.checking)
    }

    @Test
    fun wrong_pin_on_a_full_disk_keeps_counting() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        dataStore.failWrites = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)

        vm.type("1111")
        advanceUntilIdle()

        assertEquals(LockMessage.Wrong(4), vm.state.value.message)
    }

    /** 무엇을 하려고 확인했는지 함께 알려, 화면이 그사이 바뀌어도 다른 일로 넘어가지 않음 */
    @Test
    fun the_unlock_event_says_what_it_was_for() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        for (check in listOf(PinCheck.Verify, PinCheck.Disable)) {
            vm.start(check)
            vm.type("0427")
            advanceUntilIdle()
        }

        assertEquals(PinCheck.entries.map { LockEvent.Unlocked(it) }, events.toList())
    }

    @Test
    fun turning_off_that_cannot_be_saved_says_so() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        dataStore.failWrites = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)
        val events = mutableListOf<LockEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        vm.start(PinCheck.Disable)

        vm.type("0427")
        advanceUntilIdle()

        assertEquals(emptyList<LockEvent>(), events)
        assertEquals(LockMessage.NotSaved, vm.state.value.message)
    }

    /** 끄지 못했는데 끈 것처럼 앱을 열면 안 됨. 그대로 잠근 채 알림 */
    @Test
    fun a_lock_that_cannot_be_turned_off_stays_locked_and_says_so() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        keys.failMac = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)

        assertEquals(false, vm.turnOffWithoutPin())
        assertEquals(LockMessage.KeyUnavailable, vm.state.value.message)
    }

    @Test
    fun a_full_disk_while_turning_off_does_not_crash() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        keys.lose(LockSettings.DEFAULT_KEY_ALIAS)
        dataStore.failWrites = true
        val vm = LockViewModel(repository, clock(), TestTelemetry)

        assertEquals(false, vm.turnOffWithoutPin())
        assertEquals(LockMessage.KeyUnavailable, vm.state.value.message)
    }

    @Test
    fun moving_the_clock_back_does_not_restart_a_finished_wait() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val clock = clock()
        val future = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds() + 86_400_000)
        repeat(5) { repository.verify(checkNotNull(Pin.of("1111")), future) }
        val vm = LockViewModel(repository, clock, TestTelemetry)
        testScheduler.runCurrent()
        assertEquals(LockMessage.Waiting(30), vm.state.value.message)
        testScheduler.advanceTimeBy(3_000)
        testScheduler.runCurrent()
        assertEquals(LockMessage.Waiting(27), vm.state.value.message)
        testScheduler.advanceTimeBy(27_001)
        assertEquals(LockUiState(), vm.state.value)
        assertEquals(VerifyResult.Ok, repository.verify(checkNotNull(Pin.of("0427")), clock.now()))
    }

    @Test
    fun moving_the_clock_back_on_a_full_disk_still_ends_the_wait() = runTest(dispatcher) {
        repository.setPin(checkNotNull(Pin.of("0427")))
        val clock = clock()
        val future = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds() + 86_400_000)
        repeat(5) { repository.verify(checkNotNull(Pin.of("1111")), future) }
        dataStore.failWrites = true

        val vm = LockViewModel(repository, clock, TestTelemetry)
        testScheduler.runCurrent()
        assertEquals(LockMessage.Waiting(30), vm.state.value.message)
        testScheduler.advanceTimeBy(29_000)
        testScheduler.runCurrent()
        assertEquals(LockMessage.Waiting(1), vm.state.value.message)
        testScheduler.advanceTimeBy(1_001)
        assertEquals(LockUiState(), vm.state.value)
        assertEquals(VerifyResult.Ok, repository.verify(checkNotNull(Pin.of("0427")), clock.now()))
    }
}
